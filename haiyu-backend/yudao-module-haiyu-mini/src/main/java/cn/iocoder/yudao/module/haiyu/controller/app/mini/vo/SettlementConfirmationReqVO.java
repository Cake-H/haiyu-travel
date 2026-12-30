package cn.iocoder.yudao.module.haiyu.controller.app.mini.vo;

import io.swagger.v3.oas.annotations.media.Schema;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Positive;
import jakarta.validation.constraints.Size;

@Schema(description = "小程序 - 确认结算")
public record SettlementConfirmationReqVO(
        @Schema(description = "业务编号") @NotBlank @Size(max = 40) String number,
        @Schema(description = "版本") @Positive int revision) {
}
