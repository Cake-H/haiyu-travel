package cn.iocoder.yudao.module.haiyu.controller.app.mini;

import cn.iocoder.yudao.framework.apilog.core.annotation.ApiAccessLog;
import cn.iocoder.yudao.framework.common.pojo.CommonResult;
import cn.iocoder.yudao.module.haiyu.api.customer.CustomerAccessApi;
import cn.iocoder.yudao.module.haiyu.api.fulfillment.FulfillmentTaskApi;
import cn.iocoder.yudao.module.haiyu.api.rental.RentalOrderQueryApi;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.tags.Tag;
import jakarta.validation.Valid;
import jakarta.validation.constraints.*;
import lombok.RequiredArgsConstructor;
import org.springframework.validation.annotation.Validated;
import org.springframework.web.bind.annotation.*;

import java.util.List;

import static cn.iocoder.yudao.framework.common.pojo.CommonResult.success;

/** 海域小程序 · 店铺管理。 */
@Tag(name = "海域小程序 · 店铺管理")
@RestController
@RequestMapping("/haiyu/mini/work")
@RequiredArgsConstructor
@Validated
public class MiniWorkController {

    private final FulfillmentTaskApi work;
    private final RentalOrderQueryApi orders;

    public record Accept(@Positive long storeId, @Positive long taskId) {
    }

    public record Assign(@Positive long storeId, @Positive long taskId, @Positive Long previous,
                         @Positive long employee) {
    }

    /** 查询可用作业人员。 */
    @Operation(summary = "查询可用作业人员")
    @GetMapping("/operators")
    public CommonResult<List<CustomerAccessApi.Operator>> operators(@RequestParam @Positive long storeId) {
        return success(work.operators(storeId));
    }

    /** 分派门店任务。 */
    @Operation(summary = "分派门店任务")
    @PostMapping("/assign")
    public CommonResult<Boolean> assign(@RequestBody @Valid Assign form) {
        work.assign(form.storeId(), form.taskId(), form.previous(), form.employee());
        return success(true);
    }

    public record Incident(@Positive long storeId, @NotBlank @Size(max = 40) String number,
                           @Min(1) @Max(6) int type, @NotBlank @Size(max = 500) String note) {
    }

    /** 查询作业任务。 */
    @Operation(summary = "查询作业任务")
    @GetMapping("/tasks")
    public CommonResult<List<FulfillmentTaskApi.Task>> tasks(@RequestParam @Positive long storeId) {
        return success(work.tasks(storeId));
    }

    /** 接受作业任务。 */
    @Operation(summary = "接受作业任务")
    @PostMapping("/accept")
    public CommonResult<Boolean> accept(@RequestBody @Valid Accept form) {
        work.accept(form.storeId(), form.taskId());
        return success(true);
    }

    public record Search(@Positive long storeId, @Min(1) @Max(8) Integer status, @Positive int page,
                         @Size(max = 40) String filter, @Min(0) @Max(7) int period) {}

    /** 按条件检索门店订单。 */
    @Operation(summary = "按条件检索门店订单")
    @PostMapping("/search")
    @ApiAccessLog(requestEnable = false)
    @cn.iocoder.yudao.framework.ratelimiter.core.annotation.RateLimiter(time = 60, count = 40,
            keyResolver = cn.iocoder.yudao.framework.ratelimiter.core.keyresolver.impl.UserRateLimiterKeyResolver.class)
    public CommonResult<List<RentalOrderQueryApi.Order>> search(@RequestBody @Valid Search request) {
        return success(orders.search(request.storeId(), null, request.status(), request.page(),
                request.filter(), request.period()));
    }

    /** 分页查询门店订单。 */
    @Operation(summary = "分页查询门店订单")
    @GetMapping("/orders")
    public CommonResult<List<RentalOrderQueryApi.Order>> orders(@RequestParam @Positive long storeId,
            @RequestParam(required = false) @Min(1) @Max(8) Integer status,
            @RequestParam(defaultValue = "1") @Positive int page) {
        return success(orders.list(storeId, null, status, page));
    }

    /** 查看门店订单详情。 */
    @Operation(summary = "查看门店订单详情")
    @GetMapping("/order")
    public CommonResult<RentalOrderQueryApi.Detail> order(@RequestParam @Positive long storeId,
            @RequestParam @NotBlank @Size(max = 40) String number) {
        return success(orders.detail(storeId, number));
    }

    /** 查询门店作业车辆。 */
    @Operation(summary = "查询门店作业车辆")
    @GetMapping("/vehicles")
    public CommonResult<List<FulfillmentTaskApi.Vehicle>> vehicles(@RequestParam @Positive long storeId) {
        return success(work.vehicles(storeId));
    }

    /** 登记订单异常事件。 */
    @Operation(summary = "登记订单异常事件")
    @PostMapping("/incident")
    @ApiAccessLog(requestEnable = false)
    public CommonResult<Boolean> incident(@RequestBody @Valid Incident form) {
        work.incident(form.storeId(), form.number(), form.type(), form.note());
        return success(true);
    }
}
