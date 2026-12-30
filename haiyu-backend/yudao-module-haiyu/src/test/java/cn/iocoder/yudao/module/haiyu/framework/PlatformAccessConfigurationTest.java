package cn.iocoder.yudao.module.haiyu.framework;

import cn.iocoder.yudao.framework.common.enums.UserTypeEnum;
import cn.iocoder.yudao.framework.common.exception.ServiceException;
import cn.iocoder.yudao.framework.security.core.LoginUser;
import cn.iocoder.yudao.framework.tenant.core.context.TenantContextHolder;
import cn.iocoder.yudao.module.system.controller.admin.tenant.TenantController;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.BeanCreationException;
import org.springframework.context.annotation.AnnotationConfigApplicationContext;
import org.springframework.core.env.MapPropertySource;
import org.springframework.mock.web.MockHttpServletRequest;
import org.springframework.mock.web.MockHttpServletResponse;
import org.springframework.security.authentication.UsernamePasswordAuthenticationToken;
import org.springframework.security.core.context.SecurityContextHolder;
import org.springframework.web.method.HandlerMethod;
import org.springframework.web.servlet.HandlerMapping;

import java.util.List;
import java.util.Map;

import static org.junit.jupiter.api.Assertions.*;

class PlatformAccessConfigurationTest {
    private final PlatformAccessConfiguration guard = new PlatformAccessConfiguration(1, 1, true, true);
    private final MockHttpServletRequest request = new MockHttpServletRequest();

    private void login(long id, long tenant) {
        LoginUser user = new LoginUser();
        user.setId(id);
        user.setTenantId(tenant);
        TenantContextHolder.setTenantId(tenant);
        user.setUserType(UserTypeEnum.ADMIN.getValue());
        SecurityContextHolder.getContext().setAuthentication(new UsernamePasswordAuthenticationToken(user, null, List.of()));
    }

    private boolean simpleList() throws Exception {
        request.setAttribute(HandlerMapping.BEST_MATCHING_PATTERN_ATTRIBUTE, "/admin-api/system/tenant/simple-list");
        return guard.preHandle(request, new MockHttpServletResponse(), new HandlerMethod(new TenantController(), "getSimpleTenantList"));
    }

    @AfterEach
    void clear() {
        SecurityContextHolder.clearContext();
        TenantContextHolder.clear();
    }

    @Test
    void ownerCanUsePlatformManagement() throws Exception {
        login(1, 1);
        assertTrue(simpleList());
    }

    @Test
    void ordinaryRoleCannotGrantPlatformAccess() {
        login(100, 1);
        assertThrows(ServiceException.class, this::simpleList);
        login(316, 173);
        assertThrows(ServiceException.class, this::simpleList);
    }

    @Test
    void ownerCannotUseUnapprovedVisitHeader() {
        login(1, 1);
        request.addHeader("visit-tenant-id","173");
        assertThrows(ServiceException.class, this::simpleList);
    }

    @Test
    void loginCanResolveTenantName() throws Exception {
        request.setAttribute(HandlerMapping.BEST_MATCHING_PATTERN_ATTRIBUTE, "/admin-api/system/tenant/get-id-by-name");
        HandlerMethod lookup = new HandlerMethod(new TenantController(), "getTenantIdByName", String.class);
        assertTrue(guard.preHandle(request, new MockHttpServletResponse(), lookup));
    }

    @Test
    void rawPathCannotBypassTheResolvedRouteOrMissingPermitAll() throws Exception {
        login(316, 173);
        request.setRequestURI("/admin-api/system/tenant/get-id-by-name");
        assertThrows(ServiceException.class, this::simpleList);
        HandlerMethod list = new HandlerMethod(new TenantController(), "getSimpleTenantList");
        request.setAttribute(HandlerMapping.BEST_MATCHING_PATTERN_ATTRIBUTE, "/admin-api/system/tenant/get-id-by-name");
        assertThrows(ServiceException.class, () -> guard.preHandle(request, new MockHttpServletResponse(), list));
        request.removeAttribute(HandlerMapping.BEST_MATCHING_PATTERN_ATTRIBUTE);
        assertThrows(ServiceException.class, () -> guard.preHandle(request, new MockHttpServletResponse(), list));
    }

    @Test
    void missingOwnerOrDisabledGuardsCannotStart() {
        assertThrows(IllegalArgumentException.class, () -> new PlatformAccessConfiguration(0, 1, true, true));
        assertThrows(IllegalArgumentException.class, () -> new PlatformAccessConfiguration(1, 0, true, true));
        assertThrows(IllegalArgumentException.class, () -> new PlatformAccessConfiguration(1, 1, false, true));
        assertThrows(IllegalArgumentException.class, () -> new PlatformAccessConfiguration(1, 1, true, false));
        login(1, 1);
        TenantContextHolder.clear();
        assertThrows(ServiceException.class, this::simpleList);
        TenantContextHolder.setTenantId(1L);
        TenantContextHolder.setIgnore(true);
        assertThrows(ServiceException.class, this::simpleList);
    }

    @Test
    void ownerIdentityMustBeConfiguredExplicitly() {
        try (var context = new AnnotationConfigApplicationContext()) {
            var sources = context.getEnvironment().getPropertySources();
            sources.remove("systemEnvironment");
            sources.remove("systemProperties");
            sources.addFirst(new MapPropertySource("test", Map.of("haiyu.platform.tenant-id", 1)));
            context.register(PlatformAccessConfiguration.class);
            assertThrows(BeanCreationException.class, context::refresh);
        }
    }
}
