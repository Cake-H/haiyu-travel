package cn.iocoder.yudao.module.report.framework.security.config;

import cn.iocoder.yudao.framework.common.enums.UserTypeEnum;
import cn.iocoder.yudao.framework.security.core.LoginUser;
import cn.iocoder.yudao.framework.security.core.util.SecurityFrameworkUtils;
import cn.iocoder.yudao.framework.tenant.core.context.TenantContextHolder;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpServletResponse;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.context.annotation.Configuration;
import org.springframework.web.method.HandlerMethod;
import org.springframework.web.servlet.HandlerInterceptor;
import org.springframework.web.servlet.HandlerMapping;
import org.springframework.web.servlet.config.annotation.InterceptorRegistry;
import org.springframework.web.servlet.config.annotation.WebMvcConfigurer;

import java.util.Objects;
import java.util.Set;

import static cn.iocoder.yudao.framework.common.exception.enums.GlobalErrorCodeConstants.FORBIDDEN;
import static cn.iocoder.yudao.framework.common.exception.util.ServiceExceptionUtil.exception;

/** 租户使用已发布的数据集。连接、查询定义和服务端脚本只允许平台所有者维护。 */
@Configuration(proxyBeanMethods = false)
public class ReportDataAccessConfiguration implements WebMvcConfigurer, HandlerInterceptor {

    private static final String ROOT = "/admin-api/report/";
    private static final String SOURCE = ROOT + "aj/data-source/";
    private static final String DATA_SET = ROOT + "aj/data-set/";
    private static final Set<String> READ_ROUTES = Set.of(SOURCE + "page", SOURCE + "simple-list",
            SOURCE + "type-list", DATA_SET + "page", DATA_SET + "simple-list", DATA_SET + "get-by-code");

    @Value("${yudao.report.platform-tenant-id:1}")
    private long platformTenantId;
    @Value("${yudao.report.platform-user-id:1}")
    private long platformUserId;
    @Autowired(required = false)
    private ReportPlatformAdminVerifier adminVerifier;

    @Override
    public void addInterceptors(InterceptorRegistry registry) {
        registry.addInterceptor(this).addPathPatterns("/admin-api/report/**");
    }

    @Override
    public boolean preHandle(HttpServletRequest request, HttpServletResponse response, Object handler) {
        if (!(handler instanceof HandlerMethod)) {
            return true;
        }
        LoginUser user = SecurityFrameworkUtils.getLoginUser();
        if (isPlatformAdmin(user)) {
            return true;
        }
        Object pattern = request.getAttribute(HandlerMapping.BEST_MATCHING_PATTERN_ATTRIBUTE);
        if (pattern == null) {
            throw exception(FORBIDDEN);
        }
        String route = pattern.toString();
        boolean definition = route.startsWith(SOURCE) || route.startsWith(DATA_SET);
        if ((definition && !READ_ROUTES.contains(route)) || route.startsWith(ROOT + "go-view/data/")
                || route.equals(ROOT + "ureport2/file/delete") || route.equals(ROOT + "aj/dashboard/import")
                || (route.equals(ROOT + "aj/dashboard/export") && !exportsReferencesOnly(request))) {
            throw exception(FORBIDDEN);
        }
        return true;
    }

    private boolean isPlatformAdmin(LoginUser user) {
        if (adminVerifier != null) {
            return adminVerifier.isPlatformAdmin(user);
        }
        return user != null && Objects.equals(user.getId(), platformUserId)
                && Objects.equals(user.getTenantId(), platformTenantId) && user.getVisitTenantId() == null
                && UserTypeEnum.ADMIN.getValue().equals(user.getUserType())
                && !TenantContextHolder.isIgnore() && Objects.equals(TenantContextHolder.getTenantId(), platformTenantId);
    }

    /** 省略时原生默认仅带引用。拒绝重复参数，防止校验值与 MVC 绑定值不一致。 */
    private boolean exportsReferencesOnly(HttpServletRequest request) {
        if (request.getParameterValues("showDataSet[]") != null) {
            return false;
        }
        String[] values = request.getParameterValues("showDataSet");
        return values == null || (values.length == 1 && ("0".equals(values[0]) || "1".equals(values[0])));
    }
}
