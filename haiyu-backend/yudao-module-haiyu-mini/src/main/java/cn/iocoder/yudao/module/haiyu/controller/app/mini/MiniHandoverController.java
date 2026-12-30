package cn.iocoder.yudao.module.haiyu.controller.app.mini;

import cn.iocoder.yudao.framework.apilog.core.annotation.ApiAccessLog;
import cn.iocoder.yudao.framework.common.pojo.CommonResult;
import cn.iocoder.yudao.framework.ratelimiter.core.annotation.RateLimiter;
import cn.iocoder.yudao.framework.ratelimiter.core.keyresolver.impl.UserRateLimiterKeyResolver;
import cn.iocoder.yudao.module.haiyu.api.fulfillment.PrivateEvidenceApi;
import cn.iocoder.yudao.module.haiyu.api.fulfillment.RentalHandoverApi;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.tags.Tag;
import jakarta.validation.Valid;
import jakarta.validation.constraints.*;
import lombok.RequiredArgsConstructor;
import org.springframework.validation.annotation.Validated;
import org.springframework.web.bind.annotation.*;
import org.springframework.web.multipart.MultipartFile;

import java.io.IOException;

import static cn.iocoder.yudao.framework.common.pojo.CommonResult.success;

/** 海域小程序 · 取还车。 */
@Tag(name = "海域小程序 · 取还车")
@RestController
@RequestMapping("/haiyu/mini")
@RequiredArgsConstructor
@Validated
public class MiniHandoverController {

    private final RentalHandoverApi handovers;
    private final PrivateEvidenceApi evidence;

    public record Issue(@NotBlank @Size(max = 40) String number) {
    }

    /** 获取订单交接二维码。 */
    @Operation(summary = "获取订单交接二维码")
    @PostMapping("/code")
    @ApiAccessLog(requestEnable = false, responseEnable = false)
    @RateLimiter(time = 60, count = 6, keyResolver = UserRateLimiterKeyResolver.class)
    public CommonResult<String> issue(@RequestBody @Valid Issue form) throws Exception {
        return success(handovers.qr(handovers.issue(form.number())));
    }

    /** 上传交接任务照片。 */
    @Operation(summary = "上传交接任务照片")
    @PostMapping("/work/photo")
    @ApiAccessLog(requestEnable = false)
    @RateLimiter(time = 60, count = 30, keyResolver = UserRateLimiterKeyResolver.class)
    public CommonResult<Long> photo(@RequestParam @Positive long storeId, @RequestParam @Positive long taskId,
            @RequestParam @Min(0) @Max(5) int slot, @RequestParam MultipartFile file) throws IOException {
        return success(evidence.upload(storeId, taskId, slot, file));
    }

    /** 核验并确认车辆交接。 */
    @Operation(summary = "核验并确认车辆交接")
    @PostMapping("/work/handover")
    @ApiAccessLog(requestEnable = false)
    @RateLimiter(time = 60, count = 12, keyResolver = UserRateLimiterKeyResolver.class)
    public CommonResult<Boolean> handover(@RequestBody @Valid RentalHandoverApi.Form form) {
        handovers.confirm(form);
        return success(true);
    }

    /** 原客户确认退回任务补正。 */
    @Operation(summary = "获取交接补正确认码")
    @PostMapping("/code/correction")
    @ApiAccessLog(requestEnable = false, responseEnable = false)
    @RateLimiter(time = 60, count = 6, keyResolver = UserRateLimiterKeyResolver.class)
    public CommonResult<String> correction(@Valid @RequestBody Issue form,
                                           @Positive @RequestParam long taskId) throws Exception {
        return success(handovers.qr(handovers.issueCorrection(form.number(), taskId)));
    }
}
