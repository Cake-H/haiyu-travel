package cn.iocoder.yudao.module.haiyu.controller.app.mini.vo;

import io.swagger.v3.oas.annotations.media.Schema;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Positive;
import jakarta.validation.constraints.Size;

@Schema(description = "小程序 - 支付请求")
public record MiniCheckoutReqVO(
        @Schema(description = "订单编号") @NotBlank @Size(max = 40) String number,
        @Schema(description = "结算补缴") boolean supplement,
        @Schema(description = "变更原版本") @Positive Integer changeRevision,
        @Schema(description = "变更单号") @Size(max = 40) String changeNo) {
}
