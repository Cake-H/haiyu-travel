package cn.iocoder.yudao.module.haiyu.service.mini.integration;

import cn.iocoder.yudao.module.haiyu.dal.dataobject.integration.ChannelReceiptDO;
import cn.iocoder.yudao.module.haiyu.dal.mysql.integration.ChannelReceiptMapper;
import cn.iocoder.yudao.framework.common.enums.UserTypeEnum;
import cn.iocoder.yudao.framework.common.exception.ServiceException;
import cn.iocoder.yudao.framework.security.core.LoginUser;
import cn.iocoder.yudao.framework.tenant.core.context.TenantContextHolder;
import cn.iocoder.yudao.module.haiyu.service.provider.*;
import cn.iocoder.yudao.module.haiyu.service.provider.ProviderAccountService.Provider;
import cn.iocoder.yudao.module.haiyu.support.MiniMapperFixture;
import cn.iocoder.yudao.module.haiyu.dal.mysql.integration.ProviderAccountMapper;
import cn.iocoder.yudao.module.haiyu.dal.mysql.integration.ProviderCredentialMapper;
import cn.iocoder.yudao.module.haiyu.dal.mysql.integration.MiniWechatBindingMapper;
import cn.iocoder.yudao.module.pay.api.channel.TenantPayChannelApiImpl;
import cn.iocoder.yudao.module.pay.dal.mysql.channel.TenantChannelProvisionMapper;
import cn.iocoder.yudao.module.pay.dal.dataobject.channel.PayChannelDO;
import cn.iocoder.yudao.module.pay.framework.pay.core.client.impl.weixin.WxPayClientConfig;
import com.fasterxml.jackson.databind.ObjectMapper;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.condition.EnabledIfEnvironmentVariable;
import org.junit.jupiter.api.io.TempDir;
import org.springframework.jdbc.datasource.DataSourceTransactionManager;
import org.springframework.jdbc.datasource.DriverManagerDataSource;
import org.springframework.security.authentication.UsernamePasswordAuthenticationToken;
import org.springframework.security.core.context.SecurityContextHolder;
import org.springframework.test.util.ReflectionTestUtils;
import org.springframework.transaction.support.TransactionTemplate;

import java.nio.file.Files;
import java.nio.file.Path;
import java.util.Base64;
import java.util.List;
import java.util.Map;

import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.Mockito.*;

@EnabledIfEnvironmentVariable(named = "MINI_MYSQL_TEST_PORT", matches = "[0-9]+")
class MiniProviderMysqlTest {
    private final DriverManagerDataSource db = new DriverManagerDataSource("jdbc:mysql://127.0.0.1:"
            + System.getenv("MINI_MYSQL_TEST_PORT") + "/haiyu_provider_test?useSSL=false&allowPublicKeyRetrieval=true",
            "root",System.getenv("MYSQL_PWD"));
    private MiniProviderScenarioMapper scenario;
    private final TransactionTemplate tx = new TransactionTemplate(new DataSourceTransactionManager(db));
    private final ObjectMapper mapper = new ObjectMapper();
    private ProviderAccountService admin;
    private ProviderRuntime runtime;

    private void login(long tenant) {
        TenantContextHolder.setTenantId(tenant);
        var user = new LoginUser();
        user.setId(88L);
        user.setTenantId(tenant);
        user.setUserType(UserTypeEnum.ADMIN.getValue());
        SecurityContextHolder.getContext().setAuthentication(
                new UsernamePasswordAuthenticationToken(user,null,List.of()));
    }

    @AfterEach
    void clear() {
        TenantContextHolder.clear();
        SecurityContextHolder.clearContext();
    }

    private long create(String type, Provider provider, String code, ProviderCredentials credentials) {
        return tx.execute(s -> {
            admin.create(provider,code,type);
            long id = admin.page(1,10).getList().get(0).id();
            admin.rotate(id,credentials,0);
            admin.setEnabled(id,true);
            return id;
        });
    }

    @Test
    void isolationRotationGrantsQuotaAndPay(@TempDir Path directory) throws Exception {
        byte[] key = new byte[32];
        new java.security.SecureRandom().nextBytes(key);
        var session = MiniMapperFixture.session(db);
        session.getConfiguration().addMapper(MiniProviderScenarioMapper.class);
        scenario = session.getMapper(MiniProviderScenarioMapper.class);
        var accounts = session.getMapper(ProviderAccountMapper.class);
        var channels = new TenantPayChannelApiImpl(session.getMapper(TenantChannelProvisionMapper.class));
        var vault = new ProviderVault(session.getMapper(ProviderCredentialMapper.class), mapper,Files.write(directory.resolve("master"),key).toString());
        admin = new ProviderAccountServiceImpl(accounts, channels, mock(ProviderConnectionCheck.class),vault);
        ReflectionTestUtils.setField(admin,"notifyBase","https://notify.example.org");
        runtime = new ProviderRuntime(accounts, session.getMapper(MiniWechatBindingMapper.class), vault);
        login(601);
        scenario.seedGrants();
        scenario.seedMembers();
        login(601);
        String app = "wx1234567890abcdef";
        long id = create("MINI",Provider.WECHAT,"mini",new ProviderCredentials(app,"first-test-value",null));
        assertEquals("first-test-value",runtime.current().secret());
        assertFalse(mapper.writeValueAsString(admin.page(1,10)).contains("test-value"));
        assertFalse(admin.audit(id).toString().contains("test-value"));
        assertEquals(3,admin.audit(id).size());
        assertFalse(scenario.containsPlaintext(id));
        runtime.bind(601,"same-identifier");
        assertThrows(ServiceException.class,()->runtime.bind(602,"unrelated"));
        login(602);
        assertThrows(ServiceException.class,()->runtime.current());
        assertThrows(ServiceException.class,()->admin.setEnabled(id,false));
        assertTrue(admin.audit(id).isEmpty());
        assertThrows(ServiceException.class,()->admin.create(Provider.TENCENT,"a","OCR"));
        create("MINI",Provider.WECHAT,"mini",new ProviderCredentials(app,"second-test-value",null));
        assertEquals("second-test-value",runtime.current().secret());
        assertNull(runtime.member("same-identifier"));
        runtime.bind(602,"same-identifier");
        assertEquals(602L,runtime.member("same-identifier"));
        TenantContextHolder.setTenantId(601L);
        assertThrows(ServiceException.class,()->runtime.current());
        login(601);
        assertEquals(601L,runtime.member("same-identifier"));
        TenantContextHolder.setIgnore(true);
        assertThrows(ServiceException.class,()->runtime.current());
        TenantContextHolder.setIgnore(false);
        tx.executeWithoutResult(s -> admin.rotate(id,new ProviderCredentials(app,"rotated",null),1));
        assertEquals("rotated",runtime.current().secret());
        tx.executeWithoutResult(s -> admin.setEnabled(id,true));
        assertEquals("rotated",runtime.current().secret());
        assertThrows(ServiceException.class,()->tx.executeWithoutResult(s ->
                admin.rotate(id,new ProviderCredentials(app,"stale",null),1)));
        assertThrows(ServiceException.class,()->admin.rotate(id,new ProviderCredentials("wx0000000000000000","x",null),2));
        var pair = java.security.KeyPairGenerator.getInstance("RSA").generateKeyPair();
        String privateKey = Base64.getEncoder().encodeToString(pair.getPrivate().getEncoded());
        String publicKey = Base64.getEncoder().encodeToString(pair.getPublic().getEncoded());
        var pay = new ProviderCredentials("1234567890","a".repeat(32),null,Map.of("appId",app,
                "publicKeyId","PUB_KEY_ID_10001","serial","AAAA","privateKey",privateKey,"publicKey",publicKey));
        long payAccount = create("PAY",Provider.WECHAT,"haiyu-rental",pay);
        assertEquals(0, accounts.external(601L, payAccount, "1234567891"));
        assertEquals(pay.apiKey(), runtime.requireMerchant(601L));
        assertThrows(ServiceException.class, () -> runtime.requireMerchant(602L));
        assertThrows(ServiceException.class, () -> tx.executeWithoutResult(s -> admin.rotate(payAccount,
                new ProviderCredentials("1234567891", pay.apiSecret(), null, pay.options()), 1)));
        String stored = scenario.paymentConfig();
        assertFalse(stored.contains(privateKey));
        assertInstanceOf(cn.iocoder.yudao.module.pay.framework.pay.core.client.impl.NonePayClientConfig.class,
                new PayChannelDO.PayClientConfigTypeHandler(Object.class).parse(stored));
        var channel = PayChannelDO.builder().code("wx_lite").appId(scenario.applicationId()).build();
        channel.setTenantId(601L);
        var config = new ProviderPayConfig(runtime, accounts);
        assertEquals(app,((WxPayClientConfig)config.resolve(channel,false)).getAppId());
        assertTrue(((WxPayClientConfig)config.resolve(channel,false)).isRequireCallback());
        assertThrows(ServiceException.class,()->admin.rotate(id,new ProviderCredentials(app,"missing",null),null));
        tx.executeWithoutResult(s -> {
            admin.rotate(payAccount,new ProviderCredentials(pay.apiKey(),"b".repeat(32),null,pay.options()),1);
            admin.setEnabled(payAccount,true);
        });
        assertNull(config.previousForNotification(channel));
        ReflectionTestUtils.setField(config,"graceMinutes",60);
        assertEquals("a".repeat(32),((WxPayClientConfig)config.previousForNotification(channel)).getApiV3Key());
        assertEquals("b".repeat(32),((WxPayClientConfig)config.resolve(channel,false)).getApiV3Key());
        login(602);
        assertThrows(ServiceException.class,()->config.resolve(channel,false));
        login(601);
        long notice = verifyReceiptRotation(app, session.getMapper(ChannelReceiptMapper.class));
        var creds = new ProviderCredentials("ocr-id","ocr-secret",null);
        create("OCR",Provider.TENCENT,"a",creds);
        assertThrows(ServiceException.class,()->create("OCR",Provider.TENCENT,"b",creds));
        assertThrows(ServiceException.class,()->create("PAY",Provider.TENCENT,"wrong",creds));
        scenario.exhaustQuota();
        assertThrows(ServiceException.class,()->runtime.current());
        assertNotNull(config.resolve(channel,true));
        scenario.revokeGrant();
        assertThrows(ServiceException.class,()->config.resolve(channel,true));
        assertThrows(ServiceException.class, () -> runtime.receipt(notice, "NOTICE", "local:v1"));
        assertTrue(runtime.find("MINI").isEmpty());
    }

    private long verifyReceiptRotation(String app, ChannelReceiptMapper receipts) {
        var first = new ProviderCredentials(app, null, "template",
                Map.of("receiptSecret", "a".repeat(32), "orderField", "number1"));
        long account = create("NOTICE", Provider.WECHAT, "notice", first);
        assertThrows(ServiceException.class, () -> runtime.receipt(account, "NOTICE", "local:v1"));
        ChannelReceiptDO row = new ChannelReceiptDO();
        row.setTenantId(601L);
        row.setAccountId(account);
        row.setServiceType("NOTICE");
        row.setActionCode("MESSAGE");
        row.setState("WAIT");
        row.setVersionRef("local:v1");
        row.setJobKey("NOTICE:rotation");
        assertEquals(1, receipts.insert(row));
        var second = new ProviderCredentials(app, null, "template",
                Map.of("receiptSecret", "b".repeat(32), "orderField", "number1"));
        tx.executeWithoutResult(status -> {
            admin.rotate(account, second, 1);
            admin.setEnabled(account, true);
        });
        assertEquals("b".repeat(32), runtime.inspect("NOTICE").data().field("receiptSecret"));
        assertEquals("a".repeat(32), runtime.receipt(account, "NOTICE", "local:v1").field("receiptSecret"));
        assertThrows(ServiceException.class, () -> runtime.receipt(account, "NOTICE", "local:v2"));
        assertThrows(ServiceException.class, () -> runtime.receipt(account, "SMS", "local:v1"));
        login(602);
        try {
            assertThrows(ServiceException.class, () -> runtime.receipt(account, "NOTICE", "local:v1"));
        } finally {
            login(601);
        }
        return account;
    }

}
