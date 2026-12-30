package cn.iocoder.yudao.module.haiyu.framework;

import cn.iocoder.yudao.module.haiyu.dal.mysql.platform.TenantCapabilityMapper;
import cn.iocoder.yudao.module.system.api.permission.PermissionApi;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpServletResponse;
import cn.iocoder.yudao.framework.tenant.core.context.TenantContextHolder;
import lombok.RequiredArgsConstructor;
import org.springframework.core.annotation.AnnotatedElementUtils;
import org.springframework.web.servlet.HandlerMapping;
import org.springframework.context.annotation.Configuration;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.method.HandlerMethod;
import org.springframework.web.servlet.HandlerInterceptor;
import org.springframework.web.servlet.config.annotation.InterceptorRegistry;
import org.springframework.web.servlet.config.annotation.WebMvcConfigurer;

import java.util.LinkedHashSet;
import java.util.List;
import java.util.Set;

import static cn.iocoder.yudao.framework.common.exception.enums.GlobalErrorCodeConstants.FORBIDDEN;
import static cn.iocoder.yudao.framework.common.exception.util.ServiceExceptionUtil.exception;

/** 先检查租户套餐，再由原生控制器校验岗位操作权限，覆盖原生开放的辅助列表。 */
@Configuration(proxyBeanMethods = false)
@RequiredArgsConstructor
public class CommerceAccessConfiguration implements WebMvcConfigurer, HandlerInterceptor {
    private final PermissionApi tenants;
    private final TenantCapabilityMapper capabilities;

    @Override
    public void addInterceptors(InterceptorRegistry registry) {
        registry.addInterceptor(this).addPathPatterns("/admin-api/**", "/app-api/**");
    }

    @Override
    public boolean preHandle(HttpServletRequest request, HttpServletResponse response, Object handler) {
        if (!(handler instanceof HandlerMethod endpoint)) {
            return true;
        }
        Set<String> required = new LinkedHashSet<>();
        // Spring 已解析的映射包含仅声明在方法上的路径。类上的别名也必须受原套餐约束。
        Object pattern = request.getAttribute(HandlerMapping.BEST_MATCHING_PATTERN_ATTRIBUTE);
        if (pattern != null) {
            required.add(capabilityOf(pattern.toString().replaceFirst("^/(?:admin|app)-api/", "/")));
        }
        RequestMapping mapping = AnnotatedElementUtils.findMergedAnnotation(endpoint.getBeanType(), RequestMapping.class);
        if (mapping != null) {
            for (String route : mapping.path()) {
                required.add(capabilityOf(route));
            }
        }
        required.remove(null);
        if (required.isEmpty()) {
            return true;
        }
        if (TenantContextHolder.getTenantId() == null || TenantContextHolder.isIgnore()) {
            throw exception(FORBIDDEN);
        }

        Set<Long> menuIds = new LinkedHashSet<>();
        for (String capability : required) {
            List<Long> matches = capabilities.selectMenuIds(capability);
            if (matches == null || matches.size() != 1) {
                throw exception(FORBIDDEN);
            }
            menuIds.add(matches.get(0));
        }
        if (!tenants.areTenantMenusEnabled(menuIds)) {
            throw exception(FORBIDDEN);
        }
        return true;
    }

    /** 使用 Spring 注册的 API 前缀，不读取客户端提交的菜单或 URI。 */
    static String capabilityOf(String route) {
        if (route.startsWith("/promotion/kefu-")) {
            return "kefu";
        }
        if (route.equals("/rental/booking") || route.startsWith("/rental/booking/")) {
            return "trade";
        }
        String module = route.replaceFirst("^/", "").split("/", 2)[0];
        return switch (module) {
            case "member", "bpm" -> "/" + module;
            case "product", "trade", "promotion", "statistics" -> module;
            default -> null;
        };
    }
}
