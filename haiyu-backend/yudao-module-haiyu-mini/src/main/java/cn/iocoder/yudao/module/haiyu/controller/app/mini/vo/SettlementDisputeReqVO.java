package cn.iocoder.yudao.module.haiyu.controller.app.mini.vo;

import io.swagger.v3.oas.annotations.media.Schema;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Positive;
import jakarta.validation.constraints.Size;

@Schema(description = "小程序 - 扣款申诉")
public record SettlementDisputeReqVO(
        @Schema(description = "业务编号") @NotBlank @Size(max = 40) String number,
        @Schema(description = "扣款编号") @Positive long actionId,
        @Schema(description = "事由") @NotBlank @Size(max = 500) String reason) {
}
