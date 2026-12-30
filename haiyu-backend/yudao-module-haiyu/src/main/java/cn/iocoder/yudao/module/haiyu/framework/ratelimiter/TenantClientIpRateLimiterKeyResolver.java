package cn.iocoder.yudao.module.haiyu.framework.ratelimiter;

import cn.hutool.crypto.SecureUtil;
import cn.iocoder.yudao.framework.common.util.servlet.ServletUtils;
import cn.iocoder.yudao.framework.ratelimiter.core.annotation.RateLimiter;
import cn.iocoder.yudao.framework.ratelimiter.core.keyresolver.RateLimiterKeyResolver;
import cn.iocoder.yudao.framework.tenant.core.context.TenantContextHolder;
import org.aspectj.lang.JoinPoint;
import org.springframework.stereotype.Component;

/**
 * 租户 + 客户端 IP 维度限流 Key 解析器（不包含请求参数，防止通过变换 code/token/手机号绕过限流）。
 */
@Component
public class TenantClientIpRateLimiterKeyResolver implements RateLimiterKeyResolver {

    @Override
    public String resolver(JoinPoint joinPoint, RateLimiter rateLimiter) {
        Long tenantId = TenantContextHolder.getTenantId();
        String methodName = joinPoint.getSignature().toString();
        String clientIp = ServletUtils.getClientIP();
        String key = (tenantId != null ? tenantId : "none") + "|" + methodName + "|" + (clientIp != null ? clientIp : "unknown");
        return SecureUtil.md5(key);
    }

}
