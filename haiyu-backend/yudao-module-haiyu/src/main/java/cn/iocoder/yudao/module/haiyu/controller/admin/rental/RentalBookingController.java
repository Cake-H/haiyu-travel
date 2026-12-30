package cn.iocoder.yudao.module.haiyu.controller.admin.rental;

import cn.iocoder.yudao.framework.apilog.core.annotation.ApiAccessLog;
import cn.iocoder.yudao.framework.common.pojo.CommonResult;
import cn.iocoder.yudao.module.haiyu.service.customer.AssistedCustomerService;
import cn.iocoder.yudao.module.haiyu.service.rental.*;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.tags.Tag;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.validation.Valid;
import jakarta.validation.constraints.*;
import lombok.RequiredArgsConstructor;
import org.springframework.format.annotation.DateTimeFormat;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.validation.annotation.Validated;
import org.springframework.web.bind.annotation.*;

import java.time.LocalDate;
import java.util.List;

import static cn.iocoder.yudao.framework.common.pojo.CommonResult.success;
import static cn.iocoder.yudao.module.haiyu.api.rental.dto.RentalForms.*;

/** 管理后台 - 海域门店预订。 */
@Tag(name = "管理后台 - 海域门店预订")
@RestController
@RequestMapping("/rental/booking")
@RequiredArgsConstructor
@Validated
public class RentalBookingController {

    private final RentalCatalog catalog;
    private final RentalPricePlanService plans;
    private final RentalPricing pricing;
    private final RentalBookingService bookings;
    private final AssistedCustomerService customers;
    private final RentalCouponService coupons;

    /** 查询会员可选优惠券。 */
    @Operation(summary = "查询会员可选优惠券")
    @GetMapping("/coupons")
    @PreAuthorize("@ss.hasPermission('rental:booking:create') and @ss.hasPermission('member:user:query')"
            + " and @ss.hasPermission('haiyu:operations:order') and @ss.hasPermission('haiyu:operations:fleet') and @ss.hasPermission('promotion:coupon:query')")
    public CommonResult<List<CouponOption>> coupons(
            @RequestParam @Positive long storeId,
            @RequestParam @Positive long memberId) {
        var available = coupons.available(storeId, memberId);
        return success(available.stream().map(c -> new CouponOption(c.getId(), c.getName())).toList());
    }

    public record CouponOption(Long id, String name) {}

    /** 分页搜索门店车辆。 */
    @Operation(summary = "分页搜索门店车辆")
    @GetMapping("/vehicles")
    @PreAuthorize("@ss.hasPermission('rental:booking:query') and @ss.hasPermission('haiyu:operations:fleet')")
    public CommonResult<List<VehicleRow>> vehicles(@RequestParam @Positive long storeId,
            @RequestParam(defaultValue = "") @Size(max = 80) String keyword, @RequestParam(defaultValue = "1") @Positive int page) {
        return success(catalog.vehicles(storeId, keyword, page));
    }

    /** 登记门店车辆。 */
    @Operation(summary = "登记门店车辆")
    @PostMapping("/vehicle")
    @PreAuthorize("@ss.hasPermission('rental:fleet:create') and @ss.hasPermission('product:spu:query')")
    @ApiAccessLog(sanitizeKeys = {"vin","plateNo"})
    public CommonResult<Boolean> vehicle(@Valid @RequestBody Vehicle form) {
        catalog.addVehicle(form);
        return success(true);
    }

    /** 发布车型价格。 */
    @Operation(summary = "发布车型价格")
    @PostMapping("/rates")
    @PreAuthorize("@ss.hasPermission('rental:price:publish')")
    public CommonResult<Boolean> rates(@Valid @RequestBody Rates form) {
        plans.publish(form);
        return success(true);
    }

    /** 查询车型价格日历。 */
    @Operation(summary = "查询车型价格日历")
    @GetMapping("/calendar")
    @PreAuthorize("@ss.hasPermission('rental:booking:query') and @ss.hasPermission('haiyu:operations:fleet')")
    public CommonResult<List<CalendarRow>> calendar(@RequestParam @Positive long storeId,
            @RequestParam @Positive long modelId, @RequestParam @DateTimeFormat(iso = DateTimeFormat.ISO.DATE) LocalDate start) {
        return success(plans.calendar(storeId, modelId, start));
    }

    public record Member(@Positive long storeId, @NotNull @Pattern(regexp="1[3-9][0-9]{9}") String mobile) {}

    /** 按手机号查找或创建会员。 */
    @Operation(summary = "按手机号查找或创建会员")
    @PostMapping("/member")
    @ApiAccessLog(sanitizeKeys = "mobile")
    @PreAuthorize("@ss.hasPermission('rental:member:create') and @ss.hasPermission('member:user:query')")
    public CommonResult<Long> member(@Valid @RequestBody Member input, HttpServletRequest request) {
        return success(customers.getOrCreateMember(input.storeId(), input.mobile(), request.getRemoteAddr()));
    }

    /** 预览租金和费用。 */
    @Operation(summary = "预览租金和费用")
    @PostMapping("/preview")
    @PreAuthorize("@ss.hasPermission('rental:booking:create') and @ss.hasPermission('member:user:query')"
            + " and @ss.hasPermission('haiyu:operations:order') and @ss.hasPermission('haiyu:operations:fleet')")
    public CommonResult<Preview> preview(@Valid @RequestBody Request form) {
        return success(pricing.preview(form));
    }

    /** 按报价创建订单。 */
    @Operation(summary = "按报价创建订单")
    @PostMapping("/create")
    @PreAuthorize("@ss.hasPermission('rental:booking:create') and @ss.hasPermission('member:user:query')"
            + " and @ss.hasPermission('haiyu:operations:order') and @ss.hasPermission('haiyu:operations:fleet')")
    public CommonResult<String> create(@Valid @RequestBody Action form) {
        return success(bookings.book(form));
    }

    /** 取消门店订单。 */
    @Operation(summary = "取消门店订单")
    @PostMapping("/cancel")
    @PreAuthorize("@ss.hasPermission('rental:booking:cancel') and @ss.hasPermission('haiyu:operations:order')")
    public CommonResult<Boolean> cancel(@Valid @RequestBody Action form) {
        bookings.cancel(form);
        return success(true);
    }
}
