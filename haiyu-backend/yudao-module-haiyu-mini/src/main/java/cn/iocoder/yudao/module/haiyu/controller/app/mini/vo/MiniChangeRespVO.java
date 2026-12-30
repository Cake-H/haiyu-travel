package cn.iocoder.yudao.module.haiyu.controller.app.mini.vo;

import io.swagger.v3.oas.annotations.media.Schema;

@Schema(description = "订单变更结果")
public record MiniChangeRespVO(
        @Schema(description = "订单修订号")
        int revision,
        @Schema(description = "总额（分）")
        long total,
        @Schema(description = "补退差额（分）")
        long difference,
        @Schema(description = "违约金（分）")
        long penalty,
        @Schema(description = "变更状态")
        int status,
        @Schema(description = "变更类型")
        String action,
        @Schema(description = "是否已付款")
        boolean paid,
        @Schema(description = "变更单号")
        String changeNo,
        @Schema(description = "补充协议状态")
        String agreement) {
}
