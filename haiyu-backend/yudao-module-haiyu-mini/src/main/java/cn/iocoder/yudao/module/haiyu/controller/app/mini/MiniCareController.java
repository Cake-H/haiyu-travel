package cn.iocoder.yudao.module.haiyu.controller.app.mini;

import cn.iocoder.yudao.framework.apilog.core.annotation.ApiAccessLog;
import cn.iocoder.yudao.framework.common.pojo.CommonResult;
import cn.iocoder.yudao.module.haiyu.api.customer.CustomerCareApi;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.tags.Tag;
import jakarta.validation.Valid;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Positive;
import jakarta.validation.constraints.Size;
import lombok.RequiredArgsConstructor;
import org.springframework.validation.annotation.Validated;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

import java.util.List;

import static cn.iocoder.yudao.framework.common.pojo.CommonResult.success;

/** 海域小程序 · 客户服务。 */
@Tag(name = "海域小程序 · 客户服务")
@RestController
@RequestMapping("/haiyu/mini/care")
@RequiredArgsConstructor
@Validated
public class MiniCareController {

    private final CustomerCareApi service;

    /** 查询可见工单。 */
    @Operation(summary = "查询可见工单")
    @GetMapping("/tickets")
    @ApiAccessLog(requestEnable = false, responseEnable = false)
    public CommonResult<List<CustomerCareApi.Ticket>> tickets(@RequestParam(required = false) @Positive Long storeId) {
        return success(service.tickets(storeId));
    }

    /** 查看工单处理记录。 */
    @Operation(summary = "查看工单处理记录")
    @GetMapping("/history")
    @ApiAccessLog(requestEnable = false, responseEnable = false)
    public CommonResult<List<CustomerCareApi.Log>> history(
            @RequestParam @Positive long ticketId,
            @RequestParam(required = false) @Positive Long storeId) {
        return success(service.history(ticketId, storeId));
    }

    /** 创建服务工单。 */
    @Operation(summary = "创建服务工单")
    @PostMapping("/create")
    @ApiAccessLog(requestEnable = false, responseEnable = false)
    public CommonResult<Long> create(@Valid @RequestBody CustomerCareApi.Issue form) {
        return success(service.create(form));
    }

    /** 回复或处理工单。 */
    @Operation(summary = "回复或处理工单")
    @PostMapping("/reply")
    @ApiAccessLog(requestEnable = false, responseEnable = false)
    public CommonResult<Boolean> reply(@Valid @RequestBody CustomerCareApi.Reply form) {
        service.reply(form);
        return success(true);
    }

    /** 提交订单评价。 */
    @Operation(summary = "提交订单评价")
    @PostMapping("/review")
    @ApiAccessLog(requestEnable = false, responseEnable = false)
    public CommonResult<Boolean> review(@Valid @RequestBody CustomerCareApi.Review form) {
        service.review(form);
        return success(true);
    }

    /** 登记门店回访。 */
    @Operation(summary = "登记门店回访")
    @PostMapping("/follow")
    @ApiAccessLog(requestEnable = false, responseEnable = false)
    public CommonResult<Boolean> follow(@Valid @RequestBody CustomerCareApi.Follow form) {
        service.follow(form);
        return success(true);
    }

    /** 登记订单违章。 */
    @Operation(summary = "登记订单违章")
    @PostMapping("/violation")
    @ApiAccessLog(requestEnable = false, responseEnable = false)
    public CommonResult<Boolean> violation(@Valid @RequestBody CustomerCareApi.Violation form) {
        service.violation(form);
        return success(true);
    }

    /** 查询订单违章记录。 */
    @Operation(summary = "查询订单违章记录")
    @GetMapping("/violations")
    @ApiAccessLog(requestEnable = false, responseEnable = false)
    public CommonResult<List<CustomerCareApi.Penalty>> violations(
            @RequestParam @NotBlank @Size(max = 40) String number,

            @RequestParam(required = false) @Positive Long storeId) {
        return success(service.violations(number, storeId));
    }

    /** 按手机号查询门店客户。 */
    @Operation(summary = "按手机号查询门店客户")
    @cn.iocoder.yudao.framework.ratelimiter.core.annotation.RateLimiter(time = 60, count = 10,
            keyResolver = cn.iocoder.yudao.module.haiyu.framework.ratelimiter.TenantUserRateLimiterKeyResolver.class)
    @PostMapping("/customer")
    @ApiAccessLog(requestEnable = false, responseEnable = false)
    public CommonResult<CustomerCareApi.Customer> customer(@Valid @RequestBody CustomerCareApi.Lookup form) {
        return success(service.customer(form));
    }
}
