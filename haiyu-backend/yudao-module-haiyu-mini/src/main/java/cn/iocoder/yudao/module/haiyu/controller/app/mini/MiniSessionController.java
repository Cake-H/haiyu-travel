package cn.iocoder.yudao.module.haiyu.controller.app.mini;

import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.tags.Tag;
import cn.iocoder.yudao.framework.apilog.core.annotation.ApiAccessLog;
import cn.iocoder.yudao.framework.common.pojo.CommonResult;
import cn.iocoder.yudao.framework.ratelimiter.core.annotation.RateLimiter;
import cn.iocoder.yudao.module.haiyu.framework.ratelimiter.TenantClientIpRateLimiterKeyResolver;
import cn.iocoder.yudao.module.member.api.auth.dto.MemberMiniSessionRespDTO;
import cn.iocoder.yudao.module.member.api.auth.MemberMiniApi;
import jakarta.annotation.security.PermitAll;
import jakarta.validation.Valid;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Size;
import lombok.RequiredArgsConstructor;
import org.springframework.validation.annotation.Validated;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RestController;

/** 海域小程序 · 会员会话。 */
@Tag(name = "海域小程序 · 会员会话")
@RestController
@Validated
@RequiredArgsConstructor
public class MiniSessionController {

    private final MemberMiniApi members;

    public record Restore(@NotBlank @Size(max = 256) String code) {}

    /** 恢复微信会员会话。 */
    @Operation(summary = "恢复微信会员会话")
    @PermitAll
    @PostMapping("/haiyu/mini/session/restore")
    @ApiAccessLog(requestEnable = false, responseEnable = false)
    @RateLimiter(time = 60, count = 10, keyResolver = TenantClientIpRateLimiterKeyResolver.class)
    public CommonResult<MemberMiniSessionRespDTO> restore(@Valid @RequestBody Restore form) {
        return CommonResult.success(members.loginBoundMini(form.code()));
    }
}
