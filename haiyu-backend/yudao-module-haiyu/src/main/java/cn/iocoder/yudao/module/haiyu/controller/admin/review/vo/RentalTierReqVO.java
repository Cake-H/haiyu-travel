package cn.iocoder.yudao.module.haiyu.controller.admin.review.vo;

import io.swagger.v3.oas.annotations.media.Schema;
import jakarta.validation.constraints.Max;
import jakarta.validation.constraints.Min;
import jakarta.validation.constraints.NotNull;

@Schema(description = "取消费档位")
public record RentalTierReqVO(
        @Schema(description = "距离取车时间（小时）")
        @NotNull @Min(0) @Max(87600) Integer hours,
        @Schema(description = "取消费比例（万分比）")
        @NotNull @Min(0) @Max(10000) Integer basisPoints) {
}
