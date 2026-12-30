package cn.iocoder.yudao.module.haiyu.controller.admin.review.vo;

import io.swagger.v3.oas.annotations.media.Schema;
import jakarta.validation.constraints.Max;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Positive;
import jakarta.validation.constraints.PositiveOrZero;
import jakarta.validation.constraints.Size;

@Schema(description = "租赁审核请求")
public record RentalReviewReqVO(
        @Schema(description = "门店编号")
        @Positive long storeId,
        @Schema(description = "审核对象编号")
        @Positive long id,
        @Schema(description = "处理原因")
        @NotBlank @Size(max = 240) String reason,
        @Schema(description = "核定费用（分）")
        @PositiveOrZero @Max(100000000) long charge) {
}
