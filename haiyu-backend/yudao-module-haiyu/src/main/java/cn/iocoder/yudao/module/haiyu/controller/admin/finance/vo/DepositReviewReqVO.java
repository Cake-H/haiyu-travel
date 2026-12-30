package cn.iocoder.yudao.module.haiyu.controller.admin.finance.vo;

import io.swagger.v3.oas.annotations.media.Schema;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Positive;
import jakarta.validation.constraints.Size;

@Schema(description = "管理后台 - 处理扣款")
public record DepositReviewReqVO(
        @Schema(description = "门店") @Positive long storeId,
        @Schema(description = "订单") @Positive long orderId,
        @Schema(description = "动作") @Positive long actionId,
        @Schema(description = "原因") @NotBlank @Size(max = 240) String reason) {
}
