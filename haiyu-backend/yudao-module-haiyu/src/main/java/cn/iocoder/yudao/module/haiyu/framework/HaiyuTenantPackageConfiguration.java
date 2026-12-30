package cn.iocoder.yudao.module.haiyu.framework;

import cn.iocoder.yudao.framework.common.enums.UserTypeEnum;
import cn.iocoder.yudao.framework.security.core.LoginUser;
import cn.iocoder.yudao.framework.security.core.util.SecurityFrameworkUtils;
import cn.iocoder.yudao.framework.tenant.core.context.TenantContextHolder;
import cn.iocoder.yudao.module.system.api.permission.PermissionApi;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpServletResponse;
import lombok.RequiredArgsConstructor;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.context.annotation.Configuration;
import org.springframework.core.annotation.AnnotatedElementUtils;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.web.method.HandlerMethod;
import org.springframework.web.servlet.HandlerInterceptor;
import org.springframework.web.servlet.HandlerMapping;
import org.springframework.web.servlet.config.annotation.InterceptorRegistry;
import org.springframework.web.servlet.config.annotation.WebMvcConfigurer;

import java.lang.reflect.Method;
import java.util.LinkedHashSet;
import java.util.Map;
import java.util.Objects;
import java.util.Set;
import java.util.concurrent.ConcurrentHashMap;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

import static cn.iocoder.yudao.framework.common.exception.enums.GlobalErrorCodeConstants.FORBIDDEN;
import static cn.iocoder.yudao.framework.common.exception.util.ServiceExceptionUtil.exception;

/**
 * 统一收口 /admin-api/haiyu/** 的租户套餐权限校验，避免租户内 super_admin 角色绕过套餐回收。
 * 平台运营接口（/admin-api/haiyu/platform/**）由 PlatformAccessConfiguration 独立管控，不归属企业套餐。
 */
@Configuration(proxyBeanMethods = false)
@RequiredArgsConstructor
public class HaiyuTenantPackageConfiguration implements WebMvcConfigurer, HandlerInterceptor {

    private static final Pattern HAS_PERMISSION = Pattern.compile("hasPermission\\s*\\(\\s*'([^']+)'\\s*\\)");
    private static final Pattern HAS_ANY_PERMISSIONS = Pattern.compile("hasAnyPermissions\\s*\\(([^)]+)\\)");
    private static final Pattern QUOTED = Pattern.compile("'([^']+)'");

    private final PermissionApi permissionApi;
    @Value("${haiyu.platform.tenant-id:1}")
    private long platformTenantId = 1L;
    private final Map<Method, Requirement> cache = new ConcurrentHashMap<>();

    record Requirement(Set<String> allOf, Set<String> anyOf) {
        boolean isEmpty() {
            return allOf.isEmpty() && anyOf.isEmpty();
        }
    }

    @Override
    public void addInterceptors(InterceptorRegistry registry) {
        registry.addInterceptor(this)
                .addPathPatterns("/admin-api/haiyu/**", "/admin-api/rental/**")
                .excludePathPatterns("/admin-api/haiyu/platform/**");
    }

    @Override
    public boolean preHandle(HttpServletRequest request, HttpServletResponse response, Object handler) {
        if (!(handler instanceof HandlerMethod endpoint)) {
            return true;
        }
        Object pattern = request.getAttribute(HandlerMapping.BEST_MATCHING_PATTERN_ATTRIBUTE);
        if (pattern != null && pattern.toString().startsWith("/admin-api/haiyu/platform")) {
            return true;
        }
        Requirement requirement = cache.computeIfAbsent(endpoint.getMethod(), HaiyuTenantPackageConfiguration::parse);
        if (requirement.isEmpty()) {
            return true;
        }
        Long tenantId = TenantContextHolder.getTenantId();
        LoginUser user = SecurityFrameworkUtils.getLoginUser();
        if (tenantId == null || TenantContextHolder.isIgnore()
                || user == null || !Objects.equals(UserTypeEnum.ADMIN.getValue(), user.getUserType())) {
            throw exception(FORBIDDEN);
        }
        // 平台租户所有者按平台菜单授权，不走业务租户套餐表；其余租户严格按套餐校验。
        if (Objects.equals(tenantId, platformTenantId)) {
            return true;
        }
        if (!requirement.allOf().isEmpty() && !permissionApi.areTenantPermissionsEnabled(requirement.allOf())) {
            throw exception(FORBIDDEN);
        }
        if (!requirement.anyOf().isEmpty()) {
            boolean anyEnabled = requirement.anyOf().stream()
                    .anyMatch(code -> permissionApi.areTenantPermissionsEnabled(Set.of(code)));
            if (!anyEnabled) {
                throw exception(FORBIDDEN);
            }
        }
        return true;
    }

    /** 解析控制器方法上的 @PreAuthorize 权限标识。 */
    static Requirement parse(Method method) {
        PreAuthorize annotation = AnnotatedElementUtils.findMergedAnnotation(method, PreAuthorize.class);
        if (annotation == null || annotation.value() == null || annotation.value().isBlank()) {
            return new Requirement(Set.of(), Set.of());
        }
        String expr = annotation.value();
        Set<String> allOf = new LinkedHashSet<>();
        Set<String> anyOf = new LinkedHashSet<>();
        Matcher single = HAS_PERMISSION.matcher(expr);
        while (single.find()) {
            allOf.add(single.group(1));
        }
        Matcher any = HAS_ANY_PERMISSIONS.matcher(expr);
        while (any.find()) {
            Matcher item = QUOTED.matcher(any.group(1));
            while (item.find()) {
                anyOf.add(item.group(1));
            }
        }
        return new Requirement(Set.copyOf(allOf), Set.copyOf(anyOf));
    }
}
