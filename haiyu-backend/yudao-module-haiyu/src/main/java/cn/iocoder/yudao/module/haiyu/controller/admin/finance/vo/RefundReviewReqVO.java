package cn.iocoder.yudao.module.haiyu.controller.admin.finance.vo;

import io.swagger.v3.oas.annotations.media.Schema;
import jakarta.validation.constraints.Max;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Positive;
import jakarta.validation.constraints.PositiveOrZero;
import jakarta.validation.constraints.Size;

@Schema(description = "管理后台 - 退款复核")
public record RefundReviewReqVO(
        @Schema(description = "门店编号") @Positive long storeId,
        @Schema(description = "退款单编号") @Positive long id,
        @Schema(description = "复核依据") @NotBlank @Size(max = 240) String reason,
        @Schema(description = "兼容原审核字段分") @PositiveOrZero @Max(100000000) long charge) {
}
