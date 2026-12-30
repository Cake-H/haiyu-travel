package cn.iocoder.yudao.module.system.controller.admin.auth;

import cn.iocoder.yudao.framework.security.core.LoginUser;
import cn.iocoder.yudao.framework.test.core.ut.BaseMockitoUnitTest;
import cn.iocoder.yudao.module.system.dal.dataobject.tenant.TenantDO;
import cn.iocoder.yudao.module.system.dal.dataobject.user.AdminUserDO;
import cn.iocoder.yudao.module.system.service.permission.PermissionService;
import cn.iocoder.yudao.module.system.service.tenant.TenantService;
import cn.iocoder.yudao.module.system.service.user.AdminUserService;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.Test;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.springframework.security.authentication.UsernamePasswordAuthenticationToken;
import org.springframework.security.core.context.SecurityContextHolder;

import java.util.Collections;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.mockito.Mockito.when;

class AuthTenantBrandingTest extends BaseMockitoUnitTest {

    @InjectMocks
    private AuthController controller;
    @Mock
    private AdminUserService userService;
    @Mock
    private PermissionService permissionService;
    @Mock
    private TenantService tenantService;

    @AfterEach
    void clearAuthentication() {
        SecurityContextHolder.clearContext();
    }

    @Test
    void returnsTheCompanyNameFromTheAuthenticatedUsersTenant() {
        authenticate(173L);
        when(tenantService.getTenant(173L)).thenReturn(
                TenantDO.builder().id(173L).name("海域出行").packageId(119L).build());

        assertEquals("海域出行", controller.getPermissionInfo().getData().getTenantName());
    }

    @Test
    void builtInPlatformTenantUsesTheDefaultBrand() {
        authenticate(1L);
        when(tenantService.getTenant(1L)).thenReturn(
                TenantDO.builder().id(1L).name("内部系统租户").packageId(TenantDO.PACKAGE_ID_SYSTEM).build());

        assertNull(controller.getPermissionInfo().getData().getTenantName());
    }

    private void authenticate(Long tenantId) {
        LoginUser principal = new LoginUser();
        principal.setId(42L);
        SecurityContextHolder.getContext().setAuthentication(
                new UsernamePasswordAuthenticationToken(principal, null, Collections.emptyList()));
        AdminUserDO user = new AdminUserDO();
        user.setId(42L);
        user.setTenantId(tenantId);
        when(userService.getUser(42L)).thenReturn(user);
        when(permissionService.getUserRoleIdListByUserId(42L)).thenReturn(Collections.emptySet());
    }
}
