package cn.iocoder.yudao.module.haiyu.controller.app.mini;

import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.tags.Tag;
import cn.iocoder.yudao.framework.apilog.core.annotation.ApiAccessLog;
import cn.iocoder.yudao.framework.common.pojo.CommonResult;
import cn.iocoder.yudao.framework.ratelimiter.core.annotation.RateLimiter;
import cn.iocoder.yudao.module.haiyu.framework.ratelimiter.TenantUserRateLimiterKeyResolver;
import cn.iocoder.yudao.module.haiyu.service.mini.customer.MiniHelpService;
import jakarta.validation.Valid;
import lombok.RequiredArgsConstructor;
import org.springframework.validation.annotation.Validated;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

import static cn.iocoder.yudao.framework.common.pojo.CommonResult.success;

/** 海域小程序 · 智能帮助。 */
@Tag(name = "海域小程序 · 智能帮助")
@RestController
@RequestMapping("/haiyu/mini/help")
@RequiredArgsConstructor
@Validated
public class MiniHelpController {

    private final MiniHelpService service;

    /** 查询企业已发布的常见问题解答。 */
    @Operation(summary = "查询企业已发布的常见问题解答")
    @PostMapping("/ask")
    @ApiAccessLog(requestEnable = false, responseEnable = false)
    @RateLimiter(time = 60, count = 10, keyResolver = TenantUserRateLimiterKeyResolver.class)
    public CommonResult<MiniHelpService.Answer> ask(@Valid @RequestBody MiniHelpService.Question form) {
        return success(service.ask(form));
    }
}
