package cn.iocoder.yudao.module.haiyu.controller.app.mini.vo;

import io.swagger.v3.oas.annotations.media.Schema;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Positive;
import jakarta.validation.constraints.Size;

@Schema(description = "小程序 - 结算试算")
public record SettlementCalculationReqVO(
        @Schema(description = "业务编号") @NotBlank @Size(max = 40) String number,
        @Schema(description = "门店编号") @Positive long storeId) {
}
