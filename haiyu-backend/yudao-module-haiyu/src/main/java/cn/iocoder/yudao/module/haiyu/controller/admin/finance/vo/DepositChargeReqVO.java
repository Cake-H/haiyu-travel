package cn.iocoder.yudao.module.haiyu.controller.admin.finance.vo;

import io.swagger.v3.oas.annotations.media.Schema;
import jakarta.validation.constraints.Max;
import jakarta.validation.constraints.Min;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Positive;
import jakarta.validation.constraints.Size;

@Schema(description = "管理后台 - 扣款申请")
public record DepositChargeReqVO(
        @Schema(description = "门店") @Positive long storeId,
        @Schema(description = "订单") @Positive long orderId,
        @Schema(description = "1异常 2违章") @Min(1) @Max(2) int kind,
        @Schema(description = "来源单据") @Positive long sourceId,
        @Schema(description = "凭证") @Positive long fileId,
        @Schema(description = "原因") @NotBlank @Size(max = 240) String reason) {
}
