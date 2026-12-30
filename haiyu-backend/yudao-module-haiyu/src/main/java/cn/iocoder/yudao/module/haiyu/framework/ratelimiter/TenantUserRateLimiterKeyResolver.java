package cn.iocoder.yudao.module.haiyu.framework.ratelimiter;

import cn.hutool.crypto.SecureUtil;
import cn.iocoder.yudao.framework.common.util.servlet.ServletUtils;
import cn.iocoder.yudao.framework.ratelimiter.core.annotation.RateLimiter;
import cn.iocoder.yudao.framework.ratelimiter.core.keyresolver.RateLimiterKeyResolver;
import cn.iocoder.yudao.framework.tenant.core.context.TenantContextHolder;
import cn.iocoder.yudao.framework.web.core.util.WebFrameworkUtils;
import org.aspectj.lang.JoinPoint;
import org.springframework.stereotype.Component;

/**
 * 租户 + 登录用户维度限流 Key 解析器（不包含请求参数，防止枚举手机号、刷 GPT/地图配额或暴力探测凭证）。
 */
@Component
public class TenantUserRateLimiterKeyResolver implements RateLimiterKeyResolver {

    @Override
    public String resolver(JoinPoint joinPoint, RateLimiter rateLimiter) {
        Long tenantId = TenantContextHolder.getTenantId();
        String methodName = joinPoint.getSignature().toString();
        Long userId = WebFrameworkUtils.getLoginUserId();
        Integer userType = WebFrameworkUtils.getLoginUserType();
        String principal = userId != null
                ? "u:" + userType + ":" + userId
                : "ip:" + (ServletUtils.getClientIP() != null ? ServletUtils.getClientIP() : "unknown");
        String key = (tenantId != null ? tenantId : "none") + "|" + methodName + "|" + principal;
        return SecureUtil.md5(key);
    }

}
