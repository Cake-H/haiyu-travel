package cn.iocoder.yudao.module.haiyu.framework;

import cn.iocoder.yudao.framework.common.enums.UserTypeEnum;
import cn.iocoder.yudao.framework.ratelimiter.core.annotation.RateLimiter;
import cn.iocoder.yudao.framework.tenant.core.context.TenantContextHolder;
import cn.iocoder.yudao.framework.web.core.util.WebFrameworkUtils;
import cn.iocoder.yudao.module.haiyu.framework.ratelimiter.TenantClientIpRateLimiterKeyResolver;
import cn.iocoder.yudao.module.haiyu.framework.ratelimiter.TenantUserRateLimiterKeyResolver;
import cn.iocoder.yudao.module.haiyu.framework.security.ChannelReceiptSizeLimitFilter;
import jakarta.servlet.FilterChain;
import org.aspectj.lang.JoinPoint;
import org.aspectj.lang.Signature;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.Test;
import org.springframework.mock.web.MockHttpServletRequest;
import org.springframework.mock.web.MockHttpServletResponse;
import org.springframework.web.context.request.RequestContextHolder;
import org.springframework.web.context.request.ServletRequestAttributes;

import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.Mockito.*;

class Batch0SecurityTest {

    @AfterEach
    void tearDown() {
        TenantContextHolder.clear();
        RequestContextHolder.resetRequestAttributes();
    }

    @Test
    void tenantClientIpRateLimiterIgnoresArgsAndIsolatesTenantsAndIps() {
        var resolver = new TenantClientIpRateLimiterKeyResolver();
        RateLimiter annotation = mock(RateLimiter.class);

        JoinPoint callA = mockJoinPoint("restore", new Object[]{"code-111"});
        JoinPoint callB = mockJoinPoint("restore", new Object[]{"code-222"});

        bindRequest("10.0.0.1", null, null);
        TenantContextHolder.setTenantId(101L);
        String keyA = resolver.resolver(callA, annotation);
        String keyB = resolver.resolver(callB, annotation);
        assertEquals(keyA, keyB, "变换参数不得绕过租户+IP限流");

        TenantContextHolder.setTenantId(102L);
        String keyOtherTenant = resolver.resolver(callA, annotation);
        assertNotEquals(keyA, keyOtherTenant, "不同租户应隔离限流桶");

        TenantContextHolder.setTenantId(101L);
        bindRequest("10.0.0.2", null, null);
        String keyOtherIp = resolver.resolver(callA, annotation);
        assertNotEquals(keyA, keyOtherIp, "不同客户端 IP 应独立限流");
    }

    @Test
    void tenantUserRateLimiterIgnoresArgsAndIsolatesUsers() {
        var resolver = new TenantUserRateLimiterKeyResolver();
        RateLimiter annotation = mock(RateLimiter.class);

        JoinPoint phone1 = mockJoinPoint("customer", new Object[]{"13800000001"});
        JoinPoint phone2 = mockJoinPoint("customer", new Object[]{"13800000002"});

        TenantContextHolder.setTenantId(101L);
        bindRequest("10.0.0.1", 5001L, UserTypeEnum.MEMBER.getValue());
        String key1 = resolver.resolver(phone1, annotation);
        String key2 = resolver.resolver(phone2, annotation);
        assertEquals(key1, key2, "变换手机号/提示词参数不得绕过用户限流");

        bindRequest("10.0.0.1", 5002L, UserTypeEnum.MEMBER.getValue());
        String keyOtherUser = resolver.resolver(phone1, annotation);
        assertNotEquals(key1, keyOtherUser, "不同用户应独立限流");
    }

    @Test
    void channelReceiptSizeLimitFilterRejectsOversizedContentLength() throws Exception {
        var filter = new ChannelReceiptSizeLimitFilter();
        MockHttpServletRequest request = new MockHttpServletRequest("POST", "/app-api/haiyu/mini/channel/receipt");
        request.addHeader("Content-Length", String.valueOf(25L * 1024 * 1024));
        MockHttpServletResponse response = new MockHttpServletResponse();
        FilterChain chain = mock(FilterChain.class);

        filter.doFilter(request, response, chain);

        assertEquals(413, response.getStatus());
        verify(chain, never()).doFilter(any(), any());
    }

    @Test
    void channelReceiptSizeLimitFilterAllowsNormalPayload() throws Exception {
        var filter = new ChannelReceiptSizeLimitFilter();
        MockHttpServletRequest request = new MockHttpServletRequest("POST", "/app-api/haiyu/mini/channel/receipt");
        request.setContent("{\"ok\":true}".getBytes());
        MockHttpServletResponse response = new MockHttpServletResponse();
        FilterChain chain = (req, res) -> {
            byte[] all = req.getInputStream().readAllBytes();
            assertEquals("{\"ok\":true}", new String(all));
        };

        filter.doFilter(request, response, chain);
        assertEquals(200, response.getStatus());
    }

    @Test
    void channelReceiptSizeLimitFilterTruncatesChunkedOverflowMidStream() throws Exception {
        var filter = new ChannelReceiptSizeLimitFilter(16L);
        MockHttpServletRequest request = new MockHttpServletRequest("POST", "/app-api/haiyu/mini/channel/receipt") {
            @Override
            public long getContentLengthLong() {
                return -1L;
            }
        };
        request.setContent("0123456789abcdefghijklmnopqrstuvwxyz".getBytes());
        MockHttpServletResponse response = new MockHttpServletResponse();
        FilterChain chain = (req, res) -> req.getInputStream().readAllBytes();

        filter.doFilter(request, response, chain);
        assertEquals(413, response.getStatus());
    }

    private static JoinPoint mockJoinPoint(String method, Object[] args) {
        JoinPoint jp = mock(JoinPoint.class);
        Signature sig = mock(Signature.class);
        when(sig.toString()).thenReturn("CommonResult MiniController." + method + "(Object)");
        when(jp.getSignature()).thenReturn(sig);
        when(jp.getArgs()).thenReturn(args);
        return jp;
    }

    private static void bindRequest(String ip, Long userId, Integer userType) {
        MockHttpServletRequest request = new MockHttpServletRequest();
        request.setRemoteAddr(ip);
        if (userId != null) {
            WebFrameworkUtils.setLoginUserId(request, userId);
        }
        if (userType != null) {
            WebFrameworkUtils.setLoginUserType(request, userType);
        }
        RequestContextHolder.setRequestAttributes(new ServletRequestAttributes(request));
    }
}
