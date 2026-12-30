package cn.iocoder.yudao.module.haiyu.framework;

import cn.iocoder.yudao.framework.common.exception.ServiceException;
import cn.iocoder.yudao.framework.tenant.core.context.TenantContextHolder;
import cn.iocoder.yudao.module.haiyu.dal.mysql.platform.TenantCapabilityMapper;
import cn.iocoder.yudao.module.system.api.permission.PermissionApi;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.Test;
import org.springframework.mock.web.MockHttpServletRequest;
import org.springframework.mock.web.MockHttpServletResponse;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.method.HandlerMethod;
import org.springframework.web.servlet.HandlerMapping;

import java.util.List;
import java.util.Set;

import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.mockito.Mockito.any;
import static org.mockito.Mockito.doAnswer;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.when;

class CommerceAccessConfigurationTest {

    private final PermissionApi tenants = mock(PermissionApi.class);
    private final TenantCapabilityMapper menus = mock(TenantCapabilityMapper.class);
    private final CommerceAccessConfiguration guard = new CommerceAccessConfiguration(tenants, menus);
    private final MockHttpServletRequest request = new MockHttpServletRequest();

    @RequestMapping(path = {"/product/spu", "/catalog"})
    static class Catalog {

        public void list() {
        }

    }

    @AfterEach
    public void clear() {
        TenantContextHolder.clear();
    }

    @Test
    void aliasesCannotBypassRevocationOrAmbiguousMenu() throws NoSuchMethodException {
        HandlerMethod handler = new HandlerMethod(new Catalog(), "list");
        TenantContextHolder.setTenantId(10L);
        when(menus.selectMenuIds("product")).thenReturn(List.of(42L));
        assertDenied(handler);
        grant(Set.of(42L));
        assertTrue(guard.preHandle(request, new MockHttpServletResponse(), handler));
        grant(Set.of());
        assertDenied(handler);
        grant(Set.of(42L));
        when(menus.selectMenuIds("product")).thenReturn(List.of(42L, 43L));
        assertDenied(handler);
        when(menus.selectMenuIds("product")).thenReturn(List.of());
        assertDenied(handler);
    }

    @Test
    void methodMappingRequiresAnActiveTenantAndMenu() throws NoSuchMethodException {
        HandlerMethod handler = new HandlerMethod(this, "clear");
        request.setAttribute(HandlerMapping.BEST_MATCHING_PATTERN_ATTRIBUTE, "/app-api/rental/booking/create");
        grant(Set.of(7L));
        when(menus.selectMenuIds("trade")).thenReturn(List.of(7L));
        assertDenied(handler);
        TenantContextHolder.setTenantId(20L);
        assertTrue(guard.preHandle(request, new MockHttpServletResponse(), handler));
        TenantContextHolder.setIgnore(true);
        assertDenied(handler);
    }

    private void grant(Set<Long> menuIds) {
        doAnswer(invocation -> menuIds.containsAll(invocation.getArgument(0, Set.class)))
                .when(tenants).areTenantMenusEnabled(any());
    }

    private void assertDenied(HandlerMethod handler) {
        assertThrows(ServiceException.class, () -> guard.preHandle(request, new MockHttpServletResponse(), handler));
    }

}
