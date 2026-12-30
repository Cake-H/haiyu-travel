package cn.iocoder.yudao.module.haiyu.controller.app.mini.vo;

import io.swagger.v3.oas.annotations.media.Schema;
import jakarta.validation.Valid;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Pattern;
import jakarta.validation.constraints.Positive;
import jakarta.validation.constraints.Size;

import java.time.LocalDateTime;

@Schema(description = "订单变更试算和提交")
public record MiniChangeReqVO(
        @Schema(description = "订单号")
        @NotBlank @Size(max = 40) String number,
        @Schema(description = "代办门店编号，客户本人办理时不传")
        @Positive Long storeId,
        @Schema(description = "变更类型")
        @NotNull @Pattern(regexp = "DATES|ADDRESS|EXTEND|SWAP|EARLY|CANCEL") String action,
        @Schema(description = "取车时间（门店本地时间）")
        LocalDateTime start,
        @Schema(description = "还车时间（门店本地时间）")
        LocalDateTime end,
        @Schema(description = "配送地址")
        @Valid MiniChangeDestinationReqVO destination,
        @Schema(description = "申请原因")
        @Size(max = 300) String reason,
        @Schema(description = "试算依据的订单修订号")
        Integer revision,
        @Schema(description = "试算差额（分）")
        Long difference,
        @Schema(description = "换车目标车辆编号")
        @Positive Long vehicleId) {
}
