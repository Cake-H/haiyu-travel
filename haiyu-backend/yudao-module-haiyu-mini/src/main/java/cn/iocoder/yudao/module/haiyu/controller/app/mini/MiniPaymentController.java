package cn.iocoder.yudao.module.haiyu.controller.app.mini;

import cn.hutool.core.util.StrUtil;
import cn.hutool.crypto.digest.HMac;
import cn.hutool.crypto.digest.HmacAlgorithm;
import cn.iocoder.yudao.framework.apilog.core.annotation.ApiAccessLog;
import cn.iocoder.yudao.framework.common.pojo.CommonResult;
import cn.iocoder.yudao.framework.ratelimiter.core.annotation.RateLimiter;
import cn.iocoder.yudao.framework.tenant.core.context.TenantContextHolder;
import cn.iocoder.yudao.module.haiyu.api.finance.RentalRefundApi;
import cn.iocoder.yudao.module.haiyu.controller.app.mini.vo.MiniCheckoutReqVO;
import cn.iocoder.yudao.module.haiyu.framework.ratelimiter.TenantClientIpRateLimiterKeyResolver;
import cn.iocoder.yudao.module.haiyu.framework.ratelimiter.TenantUserRateLimiterKeyResolver;
import cn.iocoder.yudao.module.haiyu.service.mini.finance.MiniCheckoutService;
import cn.iocoder.yudao.module.haiyu.service.mini.finance.MiniPaymentService;
import cn.iocoder.yudao.module.pay.api.notify.dto.PayOrderNotifyReqDTO;
import cn.iocoder.yudao.module.pay.api.notify.dto.PayRefundNotifyReqDTO;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.tags.Tag;
import jakarta.annotation.security.PermitAll;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.validation.Valid;
import lombok.RequiredArgsConstructor;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.boot.autoconfigure.condition.ConditionalOnExpression;
import org.springframework.validation.annotation.Validated;
import org.springframework.web.bind.annotation.*;

import java.nio.charset.StandardCharsets;
import java.security.MessageDigest;
import java.util.Set;

import static cn.iocoder.yudao.framework.common.exception.enums.GlobalErrorCodeConstants.FORBIDDEN;
import static cn.iocoder.yudao.framework.common.exception.util.ServiceExceptionUtil.exception;
import static cn.iocoder.yudao.framework.common.pojo.CommonResult.success;
import static cn.iocoder.yudao.framework.common.util.servlet.ServletUtils.getClientIP;

/** 只受理微信小程序支付。渠道请求在本地分账事务提交后发起。 */
@Tag(name = "海域小程序 · 订单支付")
@Validated
@RestController
@RequestMapping("/haiyu/mini/payment")
@ConditionalOnExpression("${yudao.pay.transactions-enabled:false} || ${yudao.pay.history-notifications-enabled:false}")
@RequiredArgsConstructor
public class MiniPaymentController {

    private static final long NOTIFY_WINDOW_SECONDS = 300L;
    private static final Set<String> LOOPBACK_ADDRS = Set.of("127.0.0.1", "::1", "0:0:0:0:0:0:0:1");

    private final MiniCheckoutService checkout;
    private final MiniPaymentService payment;
    private final RentalRefundApi refunds;

    @Value("${yudao.pay.internal-notify-secret:}")
    private String internalNotifySecret;

    /** 提交微信支付并返回调起参数，支付结果另行确认。 */
    @Operation(summary = "提交微信支付并返回调起参数，支付结果另行确认")
    @ApiAccessLog(requestEnable = false, responseEnable = false)
    @PostMapping("/submit")
    @RateLimiter(time = 10, count = 3, keyResolver = TenantUserRateLimiterKeyResolver.class)
    public CommonResult<String> submit(@RequestBody @Valid MiniCheckoutReqVO form) {
        var request = new MiniCheckoutService.Checkout(form.number(), form.supplement(),
                form.changeRevision(), form.changeNo());
        return success(checkout.submit(request, getClientIP()));
    }

    /** 处理支付模块的退款通知。 */
    @Operation(summary = "处理支付模块的退款通知")
    @PermitAll
    @ApiAccessLog(requestEnable = false, responseEnable = false)
    @RateLimiter(time = 60, count = 120, keyResolver = TenantClientIpRateLimiterKeyResolver.class)
    @PostMapping("/refund-notify")
    public CommonResult<Boolean> refund(@RequestBody @Valid PayRefundNotifyReqDTO event,
                                        @RequestHeader(value = "X-Pay-Notify-Timestamp", required = false) String timestamp,
                                        @RequestHeader(value = "X-Pay-Notify-Signature", required = false) String signature,
                                        HttpServletRequest request) {
        verifyInternalNotify("REFUND", event.getPayRefundId(), event.getMerchantRefundId(), timestamp, signature, request);
        refunds.reconcile(event.getPayRefundId(), event.getMerchantRefundId());
        return success(true);
    }

    /** 处理支付模块的支付通知。 */
    @Operation(summary = "处理支付模块的支付通知")
    @PermitAll
    @ApiAccessLog(requestEnable = false, responseEnable = false)
    @RateLimiter(time = 60, count = 120, keyResolver = TenantClientIpRateLimiterKeyResolver.class)
    @PostMapping("/notify")
    public CommonResult<Boolean> notifyOrder(@RequestBody @Valid PayOrderNotifyReqDTO event,
                                             @RequestHeader(value = "X-Pay-Notify-Timestamp", required = false) String timestamp,
                                             @RequestHeader(value = "X-Pay-Notify-Signature", required = false) String signature,
                                             HttpServletRequest request) {
        verifyInternalNotify("ORDER", event.getPayOrderId(), event.getMerchantOrderId(), timestamp, signature, request);
        payment.sync(event.getPayOrderId(), event.getMerchantOrderId());
        return success(true);
    }

    /** 校验内部支付回调来源：配置密钥时强制 HMAC-SHA256 与时间窗校验，未配置时仅允许本机回环调用。 */
    private void verifyInternalNotify(String action, Long dataId, String merchantNo,
                                      String timestamp, String signature, HttpServletRequest request) {
        Long tenantId = TenantContextHolder.getTenantId();
        if (tenantId == null || TenantContextHolder.isIgnore()) {
            throw exception(FORBIDDEN);
        }
        if (StrUtil.isNotBlank(internalNotifySecret)) {
            if (StrUtil.isBlank(timestamp) || StrUtil.isBlank(signature)) {
                throw exception(FORBIDDEN);
            }
            long ts;
            try {
                ts = Long.parseLong(timestamp);
            } catch (NumberFormatException ex) {
                throw exception(FORBIDDEN);
            }
            if (Math.abs((System.currentTimeMillis() / 1000) - ts) > NOTIFY_WINDOW_SECONDS) {
                throw exception(FORBIDDEN);
            }
            String canonical = tenantId + "\n" + action + "\n" + dataId
                    + "\n" + StrUtil.nullToEmpty(merchantNo) + "\n" + timestamp;
            String expected = new HMac(HmacAlgorithm.HmacSHA256,
                    internalNotifySecret.getBytes(StandardCharsets.UTF_8)).digestHex(canonical);
            if (!MessageDigest.isEqual(expected.getBytes(StandardCharsets.UTF_8),
                    signature.getBytes(StandardCharsets.UTF_8))) {
                throw exception(FORBIDDEN);
            }
            return;
        }
        String remoteAddr = request != null ? request.getRemoteAddr() : null;
        if (remoteAddr == null || !LOOPBACK_ADDRS.contains(remoteAddr)) {
            throw exception(FORBIDDEN);
        }
    }
}
