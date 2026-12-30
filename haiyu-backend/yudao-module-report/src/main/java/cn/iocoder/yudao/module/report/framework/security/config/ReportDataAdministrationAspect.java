package cn.iocoder.yudao.module.report.framework.security.config;

import cn.iocoder.yudao.framework.common.enums.UserTypeEnum;
import cn.iocoder.yudao.framework.security.core.LoginUser;
import cn.iocoder.yudao.framework.security.core.util.SecurityFrameworkUtils;
import cn.iocoder.yudao.framework.tenant.core.context.TenantContextHolder;
import cn.iocoder.yudao.framework.tenant.core.service.TenantFrameworkService;
import cn.iocoder.yudao.framework.common.util.servlet.ServletUtils;
import jakarta.servlet.http.HttpServletRequest;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.aspectj.lang.ProceedingJoinPoint;
import org.aspectj.lang.annotation.Around;
import org.aspectj.lang.annotation.Aspect;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.core.Ordered;
import org.springframework.core.annotation.Order;
import org.springframework.stereotype.Component;

import java.util.Objects;

import static cn.iocoder.yudao.framework.common.exception.enums.GlobalErrorCodeConstants.BAD_REQUEST;
import static cn.iocoder.yudao.framework.common.exception.enums.GlobalErrorCodeConstants.FORBIDDEN;
import static cn.iocoder.yudao.framework.common.exception.util.ServiceExceptionUtil.exception;

@Aspect
@Component
@Slf4j
@RequiredArgsConstructor
@Order(Ordered.LOWEST_PRECEDENCE - 1)
public class ReportDataAdministrationAspect {
    private final TenantFrameworkService tenants;
    @Value("${yudao.report.platform-tenant-id:1}")
    private long platformTenantId;
    @Value("${yudao.report.platform-user-id:1}")
    private long platformUserId;
    @Autowired(required = false)
    private ReportPlatformAdminVerifier adminVerifier;

    /** 仅对两个原生管理控制器设置目标租户，人员身份、登录令牌和访问其他模块的范围均不变。 */
    @Around("within(cn.iocoder.yudao.module.report.controller.admin.ajreport.datasource.AjDataSourceController)"
            + " || within(cn.iocoder.yudao.module.report.controller.admin.ajreport.dataset.AjDataSetController)")
    public Object manageTenantData(ProceedingJoinPoint call) throws Throwable {
        HttpServletRequest request = ServletUtils.getRequest();
        String header = request == null ? null : request.getHeader("report-data-tenant-id");
        if (header == null) {
            return call.proceed();
        }
        LoginUser user = SecurityFrameworkUtils.getLoginUser();
        if (!isPlatformAdmin(user)) {
            throw exception(FORBIDDEN);
        }
        long target;
        try {
            target = Long.parseLong(header);
        } catch (NumberFormatException invalid) {
            throw exception(BAD_REQUEST, "报表目标租户编号无效");
        }
        if (target <= 0) {
            throw exception(BAD_REQUEST, "报表目标租户编号无效");
        }
        tenants.validTenant(target);
        Long previous = TenantContextHolder.getTenantId();
        boolean ignored = TenantContextHolder.isIgnore();
        try {
            TenantContextHolder.setTenantId(target);
            TenantContextHolder.setIgnore(false);
            log.info("平台用户 {} 管理租户 {} 的报表数据配置：{}", user.getId(), target, call.getSignature().getName());
            return call.proceed();
        } finally {
            TenantContextHolder.setTenantId(previous);
            TenantContextHolder.setIgnore(ignored);
        }
    }

    private boolean isPlatformAdmin(LoginUser user) {
        if (adminVerifier != null) {
            return adminVerifier.isPlatformAdmin(user);
        }
        return user != null && UserTypeEnum.ADMIN.getValue().equals(user.getUserType())
                && Objects.equals(user.getTenantId(), platformTenantId) && Objects.equals(user.getId(), platformUserId)
                && user.getVisitTenantId() == null && !TenantContextHolder.isIgnore()
                && Objects.equals(TenantContextHolder.getTenantId(), platformTenantId);
    }
}
