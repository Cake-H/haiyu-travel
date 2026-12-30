package cn.iocoder.yudao.module.haiyu.service.mini.rental;

import cn.iocoder.yudao.framework.common.enums.UserTypeEnum;
import cn.iocoder.yudao.framework.security.core.LoginUser;
import cn.iocoder.yudao.framework.tenant.core.context.TenantContextHolder;
import cn.iocoder.yudao.module.haiyu.api.finance.RefundIntentApi;
import cn.iocoder.yudao.module.haiyu.dal.dataobject.store.StoreDO;
import cn.iocoder.yudao.module.haiyu.dal.mysql.finance.RentalRefundMapper;
import cn.iocoder.yudao.module.haiyu.service.finance.FinanceReviewer;
import cn.iocoder.yudao.module.haiyu.service.finance.RefundIntentServiceImpl;
import cn.iocoder.yudao.module.haiyu.service.finance.RentalRefundServiceImpl;
import cn.iocoder.yudao.module.haiyu.service.store.StoreService;
import cn.iocoder.yudao.module.haiyu.support.MiniMapperFixture;
import cn.iocoder.yudao.module.pay.api.refund.PayRefundApi;
import cn.iocoder.yudao.module.pay.api.refund.dto.PayRefundCreateReqDTO;
import cn.iocoder.yudao.module.pay.framework.pay.config.PayProperties;
import org.springframework.jdbc.datasource.DataSourceTransactionManager;
import org.springframework.jdbc.datasource.DriverManagerDataSource;
import org.springframework.security.authentication.UsernamePasswordAuthenticationToken;
import org.springframework.security.core.context.SecurityContextHolder;
import org.springframework.transaction.support.TransactionSynchronizationManager;

import java.nio.file.Files;
import java.nio.file.Path;
import java.util.List;
import java.util.concurrent.TimeUnit;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.mockito.Mockito.any;
import static org.mockito.Mockito.anyBoolean;
import static org.mockito.Mockito.anyLong;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.when;

/** 只在隔离测试的子 JVM 执行。父 JVM 在进程退出后按商户号找回，不共享事务或缓存。 */
public final class RefundCrashWorker {

    private RefundCrashWorker() {
    }

    static void run(long refundId) throws Exception {
        Path args = Files.createTempFile("haiyu-refund-", ".args");
        try {
            String classpath = System.getProperty("surefire.test.class.path", System.getProperty("java.class.path"));
            Files.writeString(args, "-classpath\n\"" + classpath.replace('\\', '/') + "\"\n");
            String java = ProcessHandle.current().info().command().orElseThrow();
            ProcessBuilder builder = new ProcessBuilder(java, "@" + args, RefundCrashWorker.class.getName(),
                    Long.toString(refundId));
            builder.environment().put("HAIYU_TEST_REFUND_CHILD", "isolated");
            Process child = builder.inheritIO().start();
            try {
                assertTrue(child.waitFor(60, TimeUnit.SECONDS));
                assertEquals(73, child.exitValue());
            } finally {
                if (child.isAlive()) {
                    child.destroyForcibly().waitFor(5, TimeUnit.SECONDS);
                }
            }
        } finally {
            Files.deleteIfExists(args);
        }
    }

    public static void main(String[] args) throws Exception {
        assertEquals("isolated", System.getenv("HAIYU_TEST_REFUND_CHILD"));
        int port = Integer.parseInt(System.getenv("MINI_MYSQL_TEST_PORT"));
        assertTrue(port > 1024 && port != 3306 && port <= 65535);
        var db = new DriverManagerDataSource("jdbc:mysql://127.0.0.1:" + port
                + "/haiyu_dev?useSSL=false&allowPublicKeyRetrieval=true", "root", System.getenv("MYSQL_PWD"));
        var session = MiniMapperFixture.session(db);
        session.getConfiguration().addMapper(RefundFixture.class);
        var fixture = session.getMapper(RefundFixture.class);
        var tx = new DataSourceTransactionManager(db);
        var user = new LoginUser().setTenantId(8L).setUserType(UserTypeEnum.ADMIN.getValue()).setId(72L);
        TenantContextHolder.setTenantId(8L);
        SecurityContextHolder.getContext().setAuthentication(new UsernamePasswordAuthenticationToken(user, null, List.of()));
        StoreService stores = mock(StoreService.class);
        StoreDO store = new StoreDO();
        store.setTenantId(8L);
        when(stores.lockStore(1L)).thenReturn(store);
        var reviewers = mock(FinanceReviewer.class);
        when(reviewers.authorized(anyLong(), any(), any(), anyBoolean())).thenReturn(true);
        var intent = MiniMapperFixture.transactional(
                new RefundIntentServiceImpl(session.getMapper(RentalRefundMapper.class), stores, reviewers),
                RefundIntentApi.class, tx);
        var properties = new PayProperties();
        properties.setTransactionsEnabled(true);
        var pay = mock(PayRefundApi.class);
        when(pay.createRefund(any())).thenAnswer(invocation -> {
            PayRefundCreateReqDTO request = invocation.getArgument(0);
            assertFalse(TransactionSynchronizationManager.isActualTransactionActive());
            assertEquals(1, fixture.pending());
            assertEquals(20000, request.getPrice());
            assertEquals(fixture.paymentNumber(), request.getMerchantOrderId());
            assertEquals(1, fixture.createRefund(request.getMerchantRefundId()));
            // 仅停止本测试子进程，模拟支付侧持久化后、海域同步回填前退出。
            System.exit(73);
            return null;
        });
        var service = MiniMapperFixture.transactional(new RentalRefundServiceImpl(properties, intent, pay, null),
                RentalRefundServiceImpl.class, tx);
        service.submitApproved(1L, Long.parseLong(args[0]), "重启测试", "127.0.0.1");
    }

}
