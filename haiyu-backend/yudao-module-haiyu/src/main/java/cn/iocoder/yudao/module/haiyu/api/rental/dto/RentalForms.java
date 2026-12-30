package cn.iocoder.yudao.module.haiyu.api.rental.dto;

import jakarta.validation.constraints.*;

import java.time.LocalDate;
import java.time.LocalDateTime;
import java.util.List;

/** 租赁业务入参，集中定义报价、预订和车辆维护的校验约束。 */
public final class RentalForms {

    private RentalForms() {}

    public record Vehicle(@Positive long storeId, @Positive long spuId,
                          @NotBlank @Size(max = 12) String plateNo,
                          @NotBlank @Pattern(regexp = "[A-HJ-NPR-Z0-9]{17}") String vin,
                          @Min(1) @Max(99) int seats, @Min(1) @Max(2) int gearbox,
                          @Min(1) @Max(3) int energy, @NotBlank @Size(max = 12) String licenseClass) {}

    public record Rates(@Positive long storeId, @Positive long modelId,
                        @NotNull LocalDate start, @NotNull LocalDate end,
                        @Min(0) @Max(100000000) long daily, @Min(0) @Max(100000000) long service,
                        @Min(0) @Max(100000000) long deposit, @Min(0) @Max(100000000) long violation,
                        @Min(0) @Max(366) int minDays, @Min(0) @Max(366) int freeDays) {}

    public record Request(@Positive long storeId, @Positive long vehicleId,
                          @Positive long memberId, @NotNull LocalDateTime start, @NotNull LocalDateTime end,
                          @Positive Long couponId) {}

    public record Action(@Positive long storeId, @Positive long id) {}

    /** 日价已经包含节假日系数，系数仅供复核。 */
    public record DailyRule(long planId, int revision, String holidayFactor, long service, int minDays, int freeDays) {}

    /** 原生券实例即使用凭据，保留发券时的门槛、折扣和封顶值（分）。 */
    public record CouponRule(long id, Integer templateId, int minimum, int type, Integer percent,
                             Integer amount, Integer limit) {}

    public record CancellationRule(long id, int version, String tiers) {}

    public record Day(@com.fasterxml.jackson.annotation.JsonFormat(pattern = "yyyy-MM-dd", shape = com.fasterxml.jackson.annotation.JsonFormat.Shape.STRING) LocalDate date, long price, boolean free, DailyRule rule) {}

    public record Quote(long vehicleId, long modelId, long memberId, Long couponId, List<Day> days,
                        long rent, long free, long coupon, long service, long deposit, long violation,
                        long payable, LocalDateTime start, LocalDateTime end, CancellationRule cancellation,
                        cn.iocoder.yudao.module.haiyu.api.fulfillment.DeliveryFeeApi.Rule delivery, CouponRule couponRule) {

        /** 附加配送依据，保持原租金、优惠、押金和计费日不变。 */
        public Quote withDelivery(cn.iocoder.yudao.module.haiyu.api.fulfillment.DeliveryFeeApi.Rule rule) {
            return new Quote(vehicleId, modelId, memberId, couponId, days, rent, free, coupon, service, deposit,
                    violation, payable, start, end, cancellation, rule, couponRule);
        }
    }

    public record Extra(long id, String name, long amount) {}

    public record Preview(long quoteId, Quote quote) {}
    public record VehicleRow(Long id, String plateNo, Long modelId, String modelName, Integer status, Integer productStatus,
            Long referencePrice) {
    }

    public record CalendarRow(String priceDate, Long daily, Long service, Long deposit, Long violation, String minDays,
            String freeDays) {
    }

}
