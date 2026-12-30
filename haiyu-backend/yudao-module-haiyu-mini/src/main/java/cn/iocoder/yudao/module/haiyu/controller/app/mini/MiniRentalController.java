package cn.iocoder.yudao.module.haiyu.controller.app.mini;

import cn.iocoder.yudao.framework.apilog.core.annotation.ApiAccessLog;
import cn.iocoder.yudao.framework.common.pojo.CommonResult;
import cn.iocoder.yudao.framework.ratelimiter.core.annotation.RateLimiter;
import cn.iocoder.yudao.framework.ratelimiter.core.keyresolver.impl.UserRateLimiterKeyResolver;
import cn.iocoder.yudao.module.haiyu.api.customer.CustomerAccessApi;
import cn.iocoder.yudao.module.haiyu.api.rental.RentalOfferApi;
import cn.iocoder.yudao.module.haiyu.api.rental.RentalOrderQueryApi;
import cn.iocoder.yudao.module.haiyu.api.rental.RentalReservationApi;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.tags.Tag;
import jakarta.annotation.security.PermitAll;
import jakarta.validation.Valid;
import jakarta.validation.constraints.*;
import lombok.RequiredArgsConstructor;
import org.springframework.format.annotation.DateTimeFormat;
import org.springframework.validation.annotation.Validated;
import org.springframework.web.bind.annotation.*;

import java.time.LocalDateTime;
import java.util.List;

import static cn.iocoder.yudao.framework.common.pojo.CommonResult.success;

/** 海域小程序 · 顾客预订。 */
@Tag(name = "海域小程序 · 顾客预订")
@RestController
@RequestMapping("/haiyu/mini")
@RequiredArgsConstructor
@Validated
public class MiniRentalController {

    private final RentalOfferApi catalog;
    private final RentalReservationApi rental;
    private final CustomerAccessApi access;
    private final RentalOrderQueryApi orders;

    public record Submit(@Positive long quoteId, @NotBlank String terms) {
    }

    public record Cancellation(@NotBlank @Size(max = 40) String number, @NotBlank @Size(max = 100) String reason) {
    }

    /** 查询可用门店。 */
    @Operation(summary = "查询可用门店")
    @GetMapping("/stores")
    @PermitAll
    public CommonResult<List<RentalOfferApi.Store>> stores() {
        return success(catalog.stores());
    }

    /** 读取门店车辆媒体。 */
    @Operation(summary = "读取门店车辆媒体")
    @GetMapping("/media")
    @PermitAll
    public CommonResult<List<RentalOfferApi.Media>> media(@RequestParam @Positive long storeId,
                                                              @RequestParam @Positive long vehicleId) {
        return success(catalog.media(storeId, vehicleId));
    }

    /** 按租期和取车方式查询可租车辆。 */
    @Operation(summary = "按租期和取车方式查询可租车辆")
    @GetMapping("/cars")
    @PermitAll
    public CommonResult<List<RentalOfferApi.Car>> cars(@RequestParam @Positive long storeId,
            @RequestParam @DateTimeFormat(iso = DateTimeFormat.ISO.DATE_TIME) LocalDateTime start,
            @RequestParam @DateTimeFormat(iso = DateTimeFormat.ISO.DATE_TIME) LocalDateTime end,
            @RequestParam(defaultValue = "false") boolean delivery) {
        return success(catalog.cars(storeId, start, end, delivery));
    }

    /** 查询当前会员资料。 */
    @Operation(summary = "查询当前会员资料")
    @GetMapping("/me")
    public CommonResult<CustomerAccessApi.Profile> me() {
        return success(access.profile());
    }

    /** 查询未使用的优惠券。 */
    @Operation(summary = "查询未使用的优惠券")
    @GetMapping("/coupons")
    public CommonResult<List<RentalReservationApi.Voucher>> coupons() {
        return success(rental.vouchers());
    }

    /** 查询门店预订选项。 */
    @Operation(summary = "查询门店预订选项")
    @GetMapping("/options")
    public CommonResult<List<RentalReservationApi.Option>> options(@RequestParam @Positive long storeId) {
        return success(rental.options(storeId));
    }

    /** 计算租赁报价。 */
    @Operation(summary = "计算租赁报价")
    @PostMapping("/quote")
    @ApiAccessLog(requestEnable = false)
    @RateLimiter(time = 10, count = 12, keyResolver = UserRateLimiterKeyResolver.class)
    public CommonResult<RentalReservationApi.Offer> quote(@RequestBody @Valid RentalReservationApi.Estimate form) {
        return success(rental.estimate(form));
    }

    /** 确认条款并按报价下单。 */
    @Operation(summary = "确认条款并按报价下单")
    @PostMapping("/book")
    @RateLimiter(time = 10, count = 5, keyResolver = UserRateLimiterKeyResolver.class)
    public CommonResult<String> book(@RequestBody @Valid Submit form) {
        return success(rental.submit(form.quoteId(), form.terms()));
    }

    /** 取消本人订单。 */
    @Operation(summary = "取消本人订单")
    @PostMapping("/cancel")
    @ApiAccessLog(requestEnable = false)
    public CommonResult<Boolean> cancel(@RequestBody @Valid Cancellation form) {
        rental.cancel(form.number(), form.reason());
        return success(true);
    }

    /** 分页查询本人订单。 */
    @Operation(summary = "分页查询本人订单")
    @GetMapping("/orders")
    public CommonResult<List<RentalOrderQueryApi.Order>> list(
            @RequestParam(required = false) @Min(1) @Max(8) Integer status,
            @RequestParam(defaultValue = "1") @Positive int page) {
        return success(orders.list(null, null, status, page));
    }

    /** 查看本人订单详情。 */
    @Operation(summary = "查看本人订单详情")
    @GetMapping("/order")
    public CommonResult<RentalOrderQueryApi.Detail> order(@RequestParam @NotBlank @Size(max = 40) String number) {
        return success(orders.detail(null, number));
    }
}
