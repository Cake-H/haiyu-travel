package cn.iocoder.yudao.module.haiyu.controller.app.mini;

import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.tags.Tag;
import cn.iocoder.yudao.framework.apilog.core.annotation.ApiAccessLog;
import cn.iocoder.yudao.framework.common.pojo.CommonResult;
import cn.iocoder.yudao.framework.ratelimiter.core.annotation.RateLimiter;
import cn.iocoder.yudao.module.haiyu.framework.ratelimiter.TenantClientIpRateLimiterKeyResolver;
import cn.iocoder.yudao.module.haiyu.service.mini.integration.ChannelReceiptService;
import jakarta.annotation.security.PermitAll;
import lombok.RequiredArgsConstructor;
import org.springframework.validation.annotation.Validated;
import org.springframework.web.bind.annotation.*;

/** 海域小程序 · 渠道回执。 */
@Tag(name = "海域小程序 · 渠道回执")
@RestController
@Validated
@RequiredArgsConstructor
public class ChannelReceiptController {

    private final ChannelReceiptService receipts;

    /** 接收并校验第三方业务回执。 */
    @Operation(summary = "接收并校验第三方业务回执")
    @PermitAll
    @ApiAccessLog(requestEnable = false, responseEnable = false)
    @RateLimiter(time = 60, count = 120, keyResolver = TenantClientIpRateLimiterKeyResolver.class)
    @PostMapping("/haiyu/mini/channel/receipt")
    public CommonResult<Boolean> receive(@RequestHeader("X-Time") long timestamp,
            @RequestHeader("X-Signature") String signature, @RequestBody byte[] body) {
        try {
            receipts.accept(timestamp, signature, body);
            return CommonResult.success(true);
        } catch (Exception invalid) {
            return CommonResult.error(400,"回执未确认，请核对签名、业务状态及金额");
        }
    }
}
