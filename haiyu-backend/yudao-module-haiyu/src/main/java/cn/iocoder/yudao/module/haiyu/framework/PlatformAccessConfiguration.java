package cn.iocoder.yudao.module.haiyu.framework;

import cn.iocoder.yudao.framework.common.enums.UserTypeEnum;
import cn.iocoder.yudao.framework.security.core.LoginUser;
import cn.iocoder.yudao.framework.security.core.util.SecurityFrameworkUtils;
import cn.iocoder.yudao.framework.tenant.core.context.TenantContextHolder;
import cn.iocoder.yudao.framework.web.core.util.WebFrameworkUtils;
import cn.iocoder.yudao.module.report.framework.security.config.ReportPlatformAdminVerifier;
import cn.iocoder.yudao.module.system.api.permission.PermissionApi;
import jakarta.annotation.security.PermitAll;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpServletResponse;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import org.springframework.core.Ordered;
import org.springframework.web.method.HandlerMethod;
import org.springframework.web.servlet.HandlerInterceptor;
import org.springframework.web.servlet.HandlerMapping;
import org.springframework.web.servlet.config.annotation.InterceptorRegistry;
import org.springframework.web.servlet.config.annotation.WebMvcConfigurer;

import java.util.Objects;
import java.util.Set;

import static cn.iocoder.yudao.framework.common.exception.enums.GlobalErrorCodeConstants.FORBIDDEN;
import static cn.iocoder.yudao.framework.common.exception.util.ServiceExceptionUtil.exception;

@Configuration(proxyBeanMethods = false)
public class PlatformAccessConfiguration implements WebMvcConfigurer, HandlerInterceptor {

    private static final String LOGOUT = "/admin-api/system/auth/logout";
    private static final Set<String> PUBLIC_ROUTES = Set.of(
            "/admin-api/system/tenant/get-id-by-name", "/admin-api/system/tenant/get-by-website",
            "/admin-api/system/sms/callback/aliyun", "/admin-api/system/sms/callback/tencent",
            "/admin-api/system/sms/callback/huawei", "/admin-api/system/sms/callback/qiniu");
    private final long tenantId;
    private final long userId;
    @Autowired(required = false)
    private PermissionApi permissionApi;
    @Value("${haiyu.platform.operator-roles:}")
    private Set<String> operatorRoles = Set.of();
    @Value("${haiyu.platform.allow-tenant-sms:false}")
    private boolean allowTenantSms = false;

    public PlatformAccessConfiguration(@Value("${haiyu.platform.tenant-id}") long tenantId,
                                       @Value("${haiyu.platform.user-id}") long userId,
                                       @Value("${haiyu.platform.strict:true}") boolean strict,
                                       @Value("${haiyu.platform.report-managed:${haiyu.report.managed:true}}") boolean managed) {
        if (tenantId <= 0 || userId <= 0 || !strict || !managed) {
            throw new IllegalArgumentException("平台所有者必须显式配置并启用平台与报表权限隔离");
        }
        this.tenantId = tenantId;
        this.userId = userId;
    }

    /** 向原生报表模块提供平台管理员判定 SPI，解除 report 对 haiyu 配置键的反向依赖。 */
    @Bean
    public ReportPlatformAdminVerifier haiyuReportPlatformAdminVerifier() {
        return this::isPlatformOperator;
    }

    /** 判断当前登录用户是否为平台所有者或已显式授权的平台运营角色。 */
    public boolean isPlatformOperator(LoginUser user) {
        if (user == null || TenantContextHolder.isIgnore()
                || !Objects.equals(tenantId, user.getTenantId())
                || !Objects.equals(tenantId, TenantContextHolder.getTenantId())
                || user.getVisitTenantId() != null
                || !Objects.equals(UserTypeEnum.ADMIN.getValue(), user.getUserType())) {
            return false;
        }
        if (Objects.equals(userId, user.getId())) {
            return true;
        }
        return permissionApi != null && operatorRoles != null && !operatorRoles.isEmpty()
                && permissionApi.hasAnyRoles(user.getId(), operatorRoles.toArray(String[]::new));
    }

    @Override
    public void addInterceptors(InterceptorRegistry registry) {
        registry.addInterceptor(this).addPathPatterns("/admin-api/**").order(Ordered.HIGHEST_PRECEDENCE);
    }

    @Override
    public boolean preHandle(HttpServletRequest request, HttpServletResponse response, Object handler) {
        if (!(handler instanceof HandlerMethod endpoint)) {
            return true;
        }
        LoginUser user = SecurityFrameworkUtils.getLoginUser();
        Long visit = WebFrameworkUtils.getVisitTenantId(request);
        if (visit != null && (user == null || !Objects.equals(visit, user.getTenantId()))) {
            throw exception(FORBIDDEN);
        }
        boolean platform = user != null && Objects.equals(tenantId, user.getTenantId());
        boolean owner = isPlatformOperator(user);
        // 使用 Spring 解析后的路由模板，不信任原始请求路径，也不依赖控制器的包名或方法名。
        Object pattern = request.getAttribute(HandlerMapping.BEST_MATCHING_PATTERN_ATTRIBUTE);
        if (pattern == null) {
            throw exception(FORBIDDEN);
        }
        String route = pattern.toString();
        if (platform && !owner && !LOGOUT.equals(route)) {
            throw exception(FORBIDDEN);
        }
        boolean management = route.startsWith("/admin-api/system/tenant")
                || (!allowTenantSms && route.startsWith("/admin-api/system/sms"));
        boolean publicRoute = PUBLIC_ROUTES.contains(route) && endpoint.hasMethodAnnotation(PermitAll.class);
        if (management && !publicRoute && !owner) {
            throw exception(FORBIDDEN);
        }
        return true;
    }
}
