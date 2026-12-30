package cn.iocoder.yudao.module.haiyu.controller.app.mini;

import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.tags.Tag;
import cn.iocoder.yudao.module.haiyu.service.mini.fulfillment.MiniFileGrantService;
import cn.iocoder.yudao.framework.apilog.core.annotation.ApiAccessLog;
import cn.iocoder.yudao.module.haiyu.service.mini.fulfillment.MiniFileService;
import cn.iocoder.yudao.framework.common.pojo.CommonResult;
import cn.iocoder.yudao.framework.ratelimiter.core.annotation.RateLimiter;
import cn.iocoder.yudao.module.haiyu.framework.ratelimiter.TenantUserRateLimiterKeyResolver;
import jakarta.validation.Valid;
import jakarta.validation.constraints.Max;
import jakarta.validation.constraints.NotNull;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import jakarta.validation.constraints.Min;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Pattern;
import jakarta.validation.constraints.Positive;
import jakarta.validation.constraints.Size;
import lombok.RequiredArgsConstructor;
import org.springframework.http.CacheControl;
import org.springframework.http.ResponseEntity;
import org.springframework.validation.annotation.Validated;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

/** 海域小程序 · 私有文件。 */
@Tag(name = "海域小程序 · 私有文件")
@RestController
@Validated
@RequiredArgsConstructor
public class MiniFileController {

    private final MiniFileService files;
    private final MiniFileGrantService grants;

    public record GrantRequest(@NotBlank @Size(max = 40) String number, @Positive Long storeId,
                               @NotNull @Pattern(regexp = "CONTRACT|INVOICE|HANDOVER|AGREEMENT") String type,
                               @Min(0) @Max(5) int side, @Size(max = 40) String receipt) {
    }

    /** 申请一次性文件访问凭证。 */
    @Operation(summary = "申请一次性文件访问凭证")
    @PostMapping("/haiyu/mini/file/grant")
    @RateLimiter(time = 60, count = 20, keyResolver = TenantUserRateLimiterKeyResolver.class)
    @ApiAccessLog(requestEnable = false, responseEnable = false)
    public CommonResult<MiniFileGrantService.Grant> grant(@RequestBody @Valid GrantRequest request)
            throws java.io.IOException {
        return CommonResult.success(grants.issue(new MiniFileService.Selection(request.number(), request.storeId(),
                request.type(), request.receipt(), request.side())));
    }

    /** 核销访问凭证并重新校验下载权限。 */
    @Operation(summary = "核销访问凭证并重新校验下载权限")
    @GetMapping("/haiyu/mini/file/redeem")
    @RateLimiter(time = 60, count = 30, keyResolver = TenantUserRateLimiterKeyResolver.class)
    @ApiAccessLog(requestEnable = false, responseEnable = false)
    public ResponseEntity<byte[]> redeem(@RequestParam @Pattern(regexp = "[a-f0-9]{32}") String token)
            throws java.io.IOException {
        var file = grants.redeem(token);
        return response(file.type(), file.content());
    }

    /** 按订单权限下载私有文件。 */
    @Operation(summary = "按订单权限下载私有文件")
    @GetMapping("/haiyu/mini/file")
    @ApiAccessLog(requestEnable = false, responseEnable = false)
    public ResponseEntity<byte[]> file(@RequestParam @NotBlank @Size(max = 40) String number,
            @RequestParam(required = false) @Positive Long storeId,
            @RequestParam @Pattern(regexp = "CONTRACT|INVOICE|HANDOVER|AGREEMENT") String type,
            @RequestParam(defaultValue = "0") @Min(0) @Max(5) int side,
            @RequestParam(required = false) @Size(max = 40) String receipt) throws java.io.IOException {
        byte[] data = files.download(number, storeId, type, receipt, side);
        return response(type, data);
    }

    private ResponseEntity<byte[]> response(String type, byte[] data) {
        return ResponseEntity.ok().cacheControl(CacheControl.noStore())
                .header("Content-Type", "HANDOVER".equals(type) ? "image/jpeg" : "application/pdf")
                .header("X-Content-Type-Options", "nosniff").body(data);
    }
}
