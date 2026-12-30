package cn.iocoder.yudao.module.haiyu.service.report;

import cn.iocoder.yudao.framework.common.biz.system.permission.dto.DeptDataPermissionRespDTO;
import cn.iocoder.yudao.framework.common.enums.UserTypeEnum;
import cn.iocoder.yudao.framework.common.exception.ServiceException;
import cn.iocoder.yudao.framework.security.core.LoginUser;
import cn.iocoder.yudao.framework.security.core.service.SecurityFrameworkService;
import cn.iocoder.yudao.framework.tenant.core.context.TenantContextHolder;
import cn.iocoder.yudao.module.haiyu.dal.mysql.report.BusinessReportMapper;
import cn.iocoder.yudao.module.haiyu.service.store.StoreService;
import cn.iocoder.yudao.module.haiyu.support.MapperFixture;
import cn.iocoder.yudao.module.system.api.permission.PermissionApi;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.Test;
import org.springframework.jdbc.datasource.embedded.EmbeddedDatabase;
import org.springframework.jdbc.datasource.embedded.EmbeddedDatabaseBuilder;
import org.springframework.jdbc.datasource.embedded.EmbeddedDatabaseType;
import org.springframework.security.authentication.UsernamePasswordAuthenticationToken;
import org.springframework.security.core.context.SecurityContextHolder;

import java.util.List;
import java.util.Map;

import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.Mockito.*;

class OperationsDataSetsTest {
    private static final String CODE = "biz_payment_daily";
    private static final Map<String, Object> PERIOD = Map.of("start", "2026-01-01", "end", "2026-01-01");

    private void login(long tenant) {
        LoginUser user = new LoginUser().setId(tenant).setTenantId(tenant).setUserType(UserTypeEnum.ADMIN.getValue());
        SecurityContextHolder.getContext().setAuthentication(new UsernamePasswordAuthenticationToken(user, null, List.of()));
        TenantContextHolder.setTenantId(tenant);
    }

    @AfterEach
    void clear() {
        TenantContextHolder.clear();
        SecurityContextHolder.clearContext();
    }

    @Test
    void sameDatasetReturnsOnlyOwnPaymentsAndRequiresFinancialScope() throws Exception {
        EmbeddedDatabase db = new EmbeddedDatabaseBuilder().setType(EmbeddedDatabaseType.H2)
                .addScript("phase02/payments.sql")
                .setName(java.util.UUID.randomUUID() + ";MODE=MySQL;NON_KEYWORDS=DAY").build();
        try {
            BusinessReportMapper mapper = MapperFixture.session(db).getMapper(BusinessReportMapper.class);
            PermissionApi permissions = mock(PermissionApi.class);
            SecurityFrameworkService security = mock(SecurityFrameworkService.class);
            OperationsDataSets datasets = new OperationsDataSets(new BusinessReportServiceImpl(mock(StoreService.class), permissions, mapper), security);
            when(permissions.areTenantPermissionsEnabled(anySet())).thenReturn(true);
            when(permissions.getDeptDataPermission(anyLong())).thenReturn(new DeptDataPermissionRespDTO().setAll(true));
            when(security.hasPermission(anyString())).thenReturn(true);

            login(901);
            assertEquals(9, datasets.query(CODE, PERIOD).get(0).getBigDecimal("net").intValueExact());
            login(902);
            assertEquals(56, datasets.query(CODE, PERIOD).get(0).getBigDecimal("net").intValueExact());
            TenantContextHolder.setTenantId(901L);
            assertThrows(ServiceException.class, () -> datasets.query(CODE, PERIOD));
            login(902);
            when(permissions.areTenantPermissionsEnabled(argThat(
                actions -> actions != null && actions.contains("pay:refund:query")))).thenReturn(false);
            assertFalse(datasets.canRead(CODE));
            when(permissions.areTenantPermissionsEnabled(argThat(
                actions -> actions != null && actions.contains("pay:refund:query")))).thenReturn(true);
            assertTrue(datasets.canRead(CODE));
            when(permissions.getDeptDataPermission(902L)).thenReturn(new DeptDataPermissionRespDTO());
            assertFalse(datasets.canRead(CODE));
            assertThrows(ServiceException.class, () -> datasets.query(CODE, PERIOD));
            when(permissions.getDeptDataPermission(902L)).thenReturn(new DeptDataPermissionRespDTO().setAll(true));
            when(security.hasPermission("pay:refund:query")).thenReturn(false);
            assertFalse(datasets.canRead(CODE));
        } finally {
            db.shutdown();
        }
    }
}
