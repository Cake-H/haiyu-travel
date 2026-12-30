package cn.iocoder.yudao.module.haiyu.controller.app.mini.vo;

import io.swagger.v3.oas.annotations.media.Schema;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Positive;
import jakarta.validation.constraints.Size;

@Schema(description = "撤回变更申请")
public record MiniChangeWithdrawReqVO(
        @Schema(description = "订单号")
        @NotBlank @Size(max = 40) String number,
        @Schema(description = "代办门店编号，客户本人办理时不传")
        @Positive Long storeId,
        @Schema(description = "变更单号")
        @NotBlank @Size(max = 40) String changeNo) {
}
