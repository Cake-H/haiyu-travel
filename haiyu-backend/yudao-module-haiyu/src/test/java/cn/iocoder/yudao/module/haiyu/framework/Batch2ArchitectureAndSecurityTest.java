package cn.iocoder.yudao.module.haiyu.framework;

import cn.iocoder.yudao.framework.common.biz.system.permission.PermissionCommonApi;
import cn.iocoder.yudao.framework.common.biz.system.permission.dto.DeptDataPermissionRespDTO;
import cn.iocoder.yudao.framework.common.enums.UserTypeEnum;
import cn.iocoder.yudao.framework.common.exception.ServiceException;
import cn.iocoder.yudao.framework.security.core.LoginUser;
import cn.iocoder.yudao.framework.tenant.config.TenantProperties;
import cn.iocoder.yudao.framework.tenant.core.context.TenantContextHolder;
import cn.iocoder.yudao.framework.tenant.core.db.TenantDatabaseInterceptor;
import cn.iocoder.yudao.framework.tenant.core.service.TenantFrameworkService;
import cn.iocoder.yudao.module.haiyu.controller.admin.store.StoreController;
import cn.iocoder.yudao.module.haiyu.dal.mysql.integration.ProviderAccountMapper;
import cn.iocoder.yudao.module.haiyu.dal.mysql.rental.RentalExpiryMapper;
import cn.iocoder.yudao.module.haiyu.framework.datapermission.StoreDataPermissionRule;
import cn.iocoder.yudao.module.haiyu.mq.integration.ReceiptEventHandler;
import cn.iocoder.yudao.module.haiyu.mq.integration.RocketReceiptEventConsumer;
import cn.iocoder.yudao.module.haiyu.service.provider.ProviderAccountService.Provider;
import cn.iocoder.yudao.module.haiyu.service.provider.ProviderAccountServiceImpl;
import cn.iocoder.yudao.module.haiyu.service.provider.ProviderConnectionCheck;
import cn.iocoder.yudao.module.haiyu.service.provider.ProviderVault;
import cn.iocoder.yudao.module.haiyu.service.provider.TenantSmsClientFactory;
import cn.iocoder.yudao.module.haiyu.service.rental.RentalExpiry;
import cn.iocoder.yudao.module.haiyu.service.rental.RentalExpiryService;
import cn.iocoder.yudao.module.pay.api.channel.TenantPayChannelApi;
import cn.iocoder.yudao.module.system.api.permission.PermissionApi;
import net.sf.jsqlparser.expression.Alias;
import net.sf.jsqlparser.expression.Expression;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.Test;
import org.springframework.mock.web.MockHttpServletRequest;
import org.springframework.mock.web.MockHttpServletResponse;
import org.springframework.security.authentication.UsernamePasswordAuthenticationToken;
import org.springframework.security.core.context.SecurityContextHolder;
import org.springframework.test.util.ReflectionTestUtils;
import org.springframework.web.method.HandlerMethod;
import org.springframework.web.servlet.HandlerMapping;

import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.concurrent.atomic.AtomicLong;

import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.ArgumentMatchers.*;
import static org.mockito.Mockito.*;

class Batch2ArchitectureAndSecurityTest {

    @AfterEach
    void tearDown() {
        TenantContextHolder.clear();
        SecurityContextHolder.clearContext();
        TenantSmsClientFactory.clear();
    }

    @Test
    void tenantDatabaseInterceptorEnforcesFailClosedOnConfiguredHaiyuTablePrefixes() {
        TenantProperties props = new TenantProperties();
        props.setTenantTablePrefixes(Set.of("rent_", "fin_", "fleet_", "sys_provider_"));
        var interceptor = new TenantDatabaseInterceptor(props);

        // 即使尚未建立 MP TableInfo，命中海域业务前缀的表绝不能忽略多租户过滤
        assertFalse(interceptor.ignoreTable("rent_order_change"));
        assertFalse(interceptor.ignoreTable("FIN_FUND_LEDGER"));
        assertFalse(interceptor.ignoreTable("fleet_transfer"));
        assertFalse(interceptor.ignoreTable("sys_provider_grant"));
        // 非海域前缀且无 TableInfo 的系统/报表表仍遵循原生忽略行为
        assertTrue(interceptor.ignoreTable("QRTZ_TRIGGERS"));
        assertTrue(interceptor.ignoreTable("jimu_report_db"));
    }

    @Test
    void storeDataPermissionRuleIsolatesAdminByOrgStoreAndFailsClosedOnEmptyScope() {
        PermissionCommonApi permissionApi = mock(PermissionCommonApi.class);
        var rule = new StoreDataPermissionRule(permissionApi);

        // 场景 A：会员端不受管理员门店数据权限影响
        login(UserTypeEnum.MEMBER, 8L, 100L);
        assertNull(rule.getExpression("rent_rental_order", new Alias("o")));

        // 场景 B：限部门管理员生成 store_id IN (SELECT id FROM org_store ...) 条件
        login(UserTypeEnum.ADMIN, 8L, 200L);
        var scoped = new DeptDataPermissionRespDTO().setAll(false).setDeptIds(Set.of(11L, 12L));
        when(permissionApi.getDeptDataPermission(200L)).thenReturn(scoped);
        Expression expr = rule.getExpression("rent_rental_order", new Alias("o"));
        assertNotNull(expr);
        String sql = expr.toString();
        assertTrue(sql.contains("o.store_id IN (SELECT id FROM org_store WHERE tenant_id = 8"));
        assertTrue(sql.contains("org_id IN ("));

        // 场景 C：空部门范围必须 Fail-Closed 返回 null = null
        login(UserTypeEnum.ADMIN, 8L, 201L);
        when(permissionApi.getDeptDataPermission(201L))
                .thenReturn(new DeptDataPermissionRespDTO().setAll(false).setDeptIds(Set.of()));
        assertEquals("NULL = NULL", rule.getExpression("fin_payment", null).toString().toUpperCase());

        // 场景 D：全量管理员不额外加条件
        login(UserTypeEnum.ADMIN, 8L, 202L);
        when(permissionApi.getDeptDataPermission(202L))
                .thenReturn(new DeptDataPermissionRespDTO().setAll(true));
        assertNull(rule.getExpression("fin_payment", null));
    }

    @Test
    void haiyuTenantPackageInterceptorClosesSuperAdminBypassOnBusinessTenants() throws Exception {
        PermissionApi permissionApi = mock(PermissionApi.class);
        var interceptor = new HaiyuTenantPackageConfiguration(permissionApi);
        ReflectionTestUtils.setField(interceptor, "platformTenantId", 1L);

        HandlerMethod getStore = new HandlerMethod(mock(StoreController.class),
                StoreController.class.getMethod("getStore", Long.class));
        MockHttpServletRequest request = new MockHttpServletRequest("GET", "/admin-api/haiyu/store/get");
        request.setAttribute(HandlerMapping.BEST_MATCHING_PATTERN_ATTRIBUTE, "/admin-api/haiyu/store/get");

        login(UserTypeEnum.ADMIN, 10L, 50L);
        when(permissionApi.areTenantPermissionsEnabled(Set.of("haiyu:store:query"))).thenReturn(false);
        assertThrows(ServiceException.class, () -> interceptor.preHandle(request, new MockHttpServletResponse(), getStore));

        when(permissionApi.areTenantPermissionsEnabled(Set.of("haiyu:store:query"))).thenReturn(true);
        assertTrue(interceptor.preHandle(request, new MockHttpServletResponse(), getStore));
    }

    @Test
    void providerAccountServiceBlocksDepartmentScopedAdminFromManagingTenantSecrets() {
        var service = new ProviderAccountServiceImpl(
                mock(ProviderAccountMapper.class),
                mock(TenantPayChannelApi.class),
                mock(ProviderConnectionCheck.class),
                mock(ProviderVault.class));
        PermissionApi permissionApi = mock(PermissionApi.class);
        ReflectionTestUtils.setField(service, "permissionApi", permissionApi);

        login(UserTypeEnum.ADMIN, 10L, 88L);
        when(permissionApi.getDeptDataPermission(88L))
                .thenReturn(new DeptDataPermissionRespDTO().setAll(false).setDeptIds(Set.of(11L)));
        assertThrows(ServiceException.class, () -> service.page(1, 10));
    }

    @Test
    void platformAccessSupportsConfiguredOperatorRolesAndReportAdminSpi() {
        var guard = new PlatformAccessConfiguration(1L, 1L, true, true);
        PermissionApi permissionApi = mock(PermissionApi.class);
        ReflectionTestUtils.setField(guard, "permissionApi", permissionApi);
        ReflectionTestUtils.setField(guard, "operatorRoles", Set.of("platform_ops"));

        LoginUser ops = login(UserTypeEnum.ADMIN, 1L, 22L);
        when(permissionApi.hasAnyRoles(22L, "platform_ops")).thenReturn(true);
        assertTrue(guard.haiyuReportPlatformAdminVerifier().isPlatformAdmin(ops));

        LoginUser tenantAdmin = login(UserTypeEnum.ADMIN, 10L, 22L);
        assertFalse(guard.haiyuReportPlatformAdminVerifier().isPlatformAdmin(tenantAdmin));
    }

    @Test
    void tenantSmsClientFactoryCachesAndRotatesOnCredentialChange() {
        var c1 = TenantSmsClientFactory.getOrCreate(Provider.ALIYUN, 10L, "ak-1", "sk-1", "海域出行");
        var c2 = TenantSmsClientFactory.getOrCreate(Provider.ALIYUN, 10L, "ak-1", "sk-1", "海域出行");
        var c3 = TenantSmsClientFactory.getOrCreate(Provider.ALIYUN, 10L, "ak-1", "sk-2", "海域出行");
        assertSame(c1, c2, "相同租户凭据应复用底层 SmsClient");
        assertNotSame(c1, c3, "凭据轮换后必须创建新 SmsClient");
    }

    @Test
    void rocketReceiptEventConsumerBindsTenantContextAndInvokesHandlers() {
        AtomicLong seenTenant = new AtomicLong(-1);
        ReceiptEventHandler handler = (uid, tenantId, type, receiptId, payload) -> {
            assertEquals(tenantId, TenantContextHolder.getRequiredTenantId());
            seenTenant.set(tenantId);
        };
        var consumer = new RocketReceiptEventConsumer(List.of(handler));

        // 非法消息安全忽略
        consumer.onMessage(Map.of("eventUid", "", "tenantId", 8, "receiptId", 1));
        assertEquals(-1, seenTenant.get());

        // 合法消息在租户隔离上下文中投递，退出后自动还原上下文
        consumer.onMessage(Map.of("eventUid", "evt-1", "tenantId", 88L, "eventType", "SIGN", "receiptId", 99L));
        assertEquals(88L, seenTenant.get());
        assertNull(TenantContextHolder.getTenantId());
    }

    @Test
    void quartzJobHandlerExecutesCurrentTenantAndRespectsProdLocalFallbackSwitch() {
        TenantFrameworkService tenants = mock(TenantFrameworkService.class);
        RentalExpiryMapper mapper = mock(RentalExpiryMapper.class);
        RentalExpiryService expiry = mock(RentalExpiryService.class);
        var job = new RentalExpiry(tenants, mapper, expiry);

        // 生产关闭单机 @Scheduled 兜底时不扫描租户列表
        ReflectionTestUtils.setField(job, "localFallbackEnabled", false);
        job.releaseExpiredBookings();
        verifyNoInteractions(tenants, mapper);

        // Quartz @TenantJob 入口只处理当前上下文租户
        TenantContextHolder.setTenantId(15L);
        when(mapper.selectExpired(15L)).thenReturn(List.of());
        assertEquals("tenant=15", job.execute(""));
        verify(mapper).selectExpired(15L);
    }

    private static LoginUser login(UserTypeEnum type, long tenantId, long userId) {
        TenantContextHolder.setTenantId(tenantId);
        var user = new LoginUser();
        user.setId(userId);
        user.setTenantId(tenantId);
        user.setUserType(type.getValue());
        SecurityContextHolder.getContext().setAuthentication(
                new UsernamePasswordAuthenticationToken(user, null, List.of()));
        return user;
    }
}
