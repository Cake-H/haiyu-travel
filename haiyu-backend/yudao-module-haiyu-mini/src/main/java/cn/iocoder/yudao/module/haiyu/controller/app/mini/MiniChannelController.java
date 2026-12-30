package cn.iocoder.yudao.module.haiyu.controller.app.mini;

import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.tags.Tag;
import cn.iocoder.yudao.framework.apilog.core.annotation.ApiAccessLog;
import cn.iocoder.yudao.framework.common.pojo.CommonResult;
import cn.iocoder.yudao.framework.ratelimiter.core.annotation.RateLimiter;
import cn.iocoder.yudao.module.haiyu.api.customer.CustomerAccessApi;
import cn.iocoder.yudao.module.haiyu.framework.ratelimiter.TenantUserRateLimiterKeyResolver;
import cn.iocoder.yudao.module.haiyu.service.provider.ProviderRuntime;
import cn.iocoder.yudao.module.haiyu.service.mini.integration.MiniChannelService;
import cn.iocoder.yudao.module.haiyu.service.mini.integration.MiniProviderService;
import cn.iocoder.yudao.module.haiyu.service.mini.integration.TencentMapClient;
import jakarta.validation.Valid;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Positive;
import lombok.RequiredArgsConstructor;
import org.springframework.validation.annotation.Validated;
import org.springframework.web.bind.annotation.*;

import static cn.iocoder.yudao.framework.common.pojo.CommonResult.success;
import static cn.iocoder.yudao.framework.common.exception.util.ServiceExceptionUtil.invalidParamException;

/** 海域小程序 · 渠道服务。 */
@Tag(name = "海域小程序 · 渠道服务")
@RestController
@RequestMapping("/haiyu/mini/channel")
@RequiredArgsConstructor
@Validated
public class MiniChannelController {

    private final MiniChannelService service;
    private final ProviderRuntime runtime;
    private final MiniProviderService tasks;
    private final TencentMapClient http;
    private final CustomerAccessApi access;

    public enum Fleet { GPS, VIOLATION }
    public enum Catalog { MODEL, EXTRA }
    public record Point(@NotNull Double latitude, @NotNull Double longitude) {}

    /** 获取外部服务跳转参数。 */
    @Operation(summary = "获取外部服务跳转参数")
    @GetMapping("/launch")
    @ApiAccessLog(requestEnable = false, responseEnable = false)
    @RateLimiter(time = 60, count = 10, keyResolver = TenantUserRateLimiterKeyResolver.class)
    public CommonResult<MiniProviderService.Launch> launch(@RequestParam String request) {
        return success(tasks.launch(request, runtime));
    }

    /** 查询可用消息渠道。 */
    @Operation(summary = "查询可用消息渠道")
    @GetMapping("/notices")
    @RateLimiter(time = 60, count = 15, keyResolver = TenantUserRateLimiterKeyResolver.class)
    public CommonResult<MiniChannelService.Notices> notices() {
        return success(service.notices());
    }

    /** 查询订单消息送达状态。 */
    @Operation(summary = "查询订单消息送达状态")
    @GetMapping("/delivery")
    public CommonResult<java.util.Map<String, String>> delivery(@RequestParam @jakarta.validation.constraints.NotBlank String number) {
        return success(service.delivery(number));
    }

    /** 发送订单消息并返回已确认的送达情况。 */
    @Operation(summary = "发送订单消息并返回已确认的送达情况")
    @PostMapping("/send")
    @RateLimiter(time = 60, count = 5, keyResolver = TenantUserRateLimiterKeyResolver.class)
    public CommonResult<Boolean> send(@Valid @RequestBody MiniChannelService.Send form) {
        return success(service.send(form));
    }

    /** 将坐标解析为地址。 */
    @Operation(summary = "将坐标解析为地址")
    @PostMapping("/address")
    @ApiAccessLog(requestEnable = false, responseEnable = false)
    @RateLimiter(time = 60, count = 15, keyResolver = TenantUserRateLimiterKeyResolver.class)
    public CommonResult<String> address(@Valid @RequestBody Point point) {
        access.account();
        if (!(Math.abs(point.latitude())<=90 && Math.abs(point.longitude())<=180)) {
            throw invalidParamException("地图坐标无效");
        }
        return success(runtime.find("MAP").isEmpty() ? "" : http.address(point.latitude(), point.longitude()));
    }

    /** 查询车辆定位设备或违章信息。 */
    @Operation(summary = "查询车辆定位设备或违章信息")
    @GetMapping("/vehicle")
    @RateLimiter(time = 60, count = 12, keyResolver = TenantUserRateLimiterKeyResolver.class)
    public CommonResult<String> vehicle(@RequestParam @Positive long storeId, @RequestParam @Positive long vehicleId,
                                        @RequestParam Fleet type) {
        return success(service.vehicle(storeId, vehicleId, type.name()));
    }

    /** 获取车型或附加服务说明。 */
    @Operation(summary = "获取车型或附加服务说明")
    @GetMapping("/description")
    @RateLimiter(time = 60, count = 20, keyResolver = TenantUserRateLimiterKeyResolver.class)
    public CommonResult<String> description(@RequestParam @Positive long storeId, @RequestParam @Positive long item,
                                            @RequestParam Catalog type) {
        return success(service.description(storeId, item, type.name()));
    }
}
