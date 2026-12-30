package cn.iocoder.yudao.module.report.framework.security.config;

import cn.iocoder.yudao.framework.tenant.core.service.TenantFrameworkService;
import org.aspectj.lang.ProceedingJoinPoint;
import org.aspectj.lang.Signature;
import org.springframework.web.context.request.RequestContextHolder;
import org.springframework.web.context.request.ServletRequestAttributes;
import static org.mockito.Mockito.*;
import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import cn.iocoder.yudao.framework.common.enums.UserTypeEnum;
import cn.iocoder.yudao.framework.common.exception.ServiceException;
import cn.iocoder.yudao.framework.security.core.LoginUser;
import cn.iocoder.yudao.framework.tenant.core.context.TenantContextHolder;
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

import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

class ReportDataAccessConfigurationTest {

    private final ReportDataAccessConfiguration guard = new ReportDataAccessConfiguration();
    private final MockHttpServletRequest request = new MockHttpServletRequest();

    @AfterEach
    void clear() {
        TenantContextHolder.clear();
        SecurityContextHolder.clearContext();
    }

    private boolean allowed(String route) throws NoSuchMethodException {
        request.setAttribute(HandlerMapping.BEST_MATCHING_PATTERN_ATTRIBUTE, "/admin-api/report/" + route);
        return guard.preHandle(request, new MockHttpServletResponse(), new HandlerMethod(this, getClass().getDeclaredMethod("clear")));
    }

    @Test
    void tenantCannotExportDefinitionsOrUseRawDataSources() throws Exception {
        assertTrue(allowed("aj/data-set/get-by-code"));
        assertTrue(allowed("aj/dashboard/export"));
        for (String route : List.of("aj/data-set/export", "aj/data-set/import", "aj/data-source/get",
                "aj/data-source/test-connection", "go-view/data/get-by-sql", "aj/dashboard/import",
                "ureport2/file/delete")) {
            assertThrows(ServiceException.class, () -> allowed(route));
        }
        request.setParameter("showDataSet[]", "2");
        assertThrows(ServiceException.class, () -> allowed("aj/dashboard/export"));
        request.removeParameter("showDataSet[]");
        request.setParameter("showDataSet", "1");
        assertTrue(allowed("aj/dashboard/export"));
        request.addParameter("showDataSet", "2");
        assertThrows(ServiceException.class, () -> allowed("aj/dashboard/export"));
        request.setParameter("showDataSet", "2");
        assertThrows(ServiceException.class, () -> allowed("aj/dashboard/export"));
    }

    @Test
    void platformOwnerMustBeInOwnTenantWithoutIgnoreOrVisit() throws Exception {
        ReflectionTestUtils.setField(guard, "platformTenantId", 10L);
        ReflectionTestUtils.setField(guard, "platformUserId", 99L);
        LoginUser owner = new LoginUser().setId(99L).setTenantId(10L).setUserType(UserTypeEnum.ADMIN.getValue());
        SecurityContextHolder.getContext().setAuthentication(
                new UsernamePasswordAuthenticationToken(owner, null, List.of()));
        TenantContextHolder.setTenantId(20L);
        assertThrows(ServiceException.class, () -> allowed("aj/data-set/export"));
        TenantContextHolder.setTenantId(10L);
        assertTrue(allowed("aj/data-set/export"));
        TenantContextHolder.setIgnore(true);
        assertThrows(ServiceException.class, () -> allowed("aj/data-set/export"));
        TenantContextHolder.setIgnore(false);
        owner.setVisitTenantId(20L);
        assertThrows(ServiceException.class, () -> allowed("aj/data-set/export"));
    }

    @Test
    void targetTenantRequiresOwnerAndRestoresContextAfterFailure() throws Throwable {
        TenantFrameworkService tenants = mock(TenantFrameworkService.class);
        var aspect = new ReportDataAdministrationAspect(tenants);
        ReflectionTestUtils.setField(aspect, "platformTenantId", 10L);
        ReflectionTestUtils.setField(aspect, "platformUserId", 99L);
        request.addHeader("report-data-tenant-id", "20");
        RequestContextHolder.setRequestAttributes(new ServletRequestAttributes(request));
        try {
            var call = mock(ProceedingJoinPoint.class);
            TenantContextHolder.setTenantId(10L);
            assertThrows(ServiceException.class, () -> aspect.manageTenantData(call));
            LoginUser owner = new LoginUser().setId(99L).setTenantId(10L).setUserType(UserTypeEnum.ADMIN.getValue());
            SecurityContextHolder.getContext().setAuthentication(
                    new UsernamePasswordAuthenticationToken(owner, null, List.of()));
            when(call.getSignature()).thenReturn(mock(Signature.class));
            when(call.proceed()).thenAnswer(invocation -> {
                assertEquals(20L, TenantContextHolder.getTenantId());
                assertFalse(TenantContextHolder.isIgnore());
                throw new IllegalStateException("rollback");
            });
            assertThrows(IllegalStateException.class, () -> aspect.manageTenantData(call));
            assertEquals(10L, TenantContextHolder.getTenantId());
            assertFalse(TenantContextHolder.isIgnore());
            doThrow(new ServiceException(403, "停用")).when(tenants).validTenant(20L);
            assertThrows(ServiceException.class, () -> aspect.manageTenantData(call));
            verify(call).proceed();
            assertEquals(10L, TenantContextHolder.getTenantId());
        } finally {
            RequestContextHolder.resetRequestAttributes();
        }
    }

}
