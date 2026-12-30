package cn.iocoder.yudao.module.haiyu.controller.admin.review.vo;

import io.swagger.v3.oas.annotations.media.Schema;
import jakarta.validation.constraints.Max;
import jakarta.validation.constraints.Positive;
import jakarta.validation.constraints.PositiveOrZero;

@Schema(description = "还车核算费率")
public record RentalRateReqVO(
        @Schema(description = "门店编号")
        @Positive long storeId,
        @Schema(description = "超时每小时费用（分）")
        @PositiveOrZero @Max(10000000) long hourly,
        @Schema(description = "费用上限（分）")
        @PositiveOrZero @Max(10000000) long cap,
        @Schema(description = "油电单价（分）")
        @PositiveOrZero @Max(1000000) long energy,
        @Schema(description = "包含里程（公里）")
        @PositiveOrZero @Max(1000000) long includedKm,
        @Schema(description = "超里程每公里费用（分）")
        @PositiveOrZero @Max(1000000) long excessKm) {
}
