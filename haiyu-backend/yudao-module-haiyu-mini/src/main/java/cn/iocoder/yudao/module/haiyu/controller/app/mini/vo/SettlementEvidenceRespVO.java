package cn.iocoder.yudao.module.haiyu.controller.app.mini.vo;

import cn.iocoder.yudao.module.haiyu.api.finance.RentalSettlementApi;
import io.swagger.v3.oas.annotations.media.Schema;

@Schema(description = "小程序 - 交接记录")
public record SettlementEvidenceRespVO(
        @Schema(description = "业务编号") String number,
        @Schema(description = "类型") int type,
        @Schema(description = "表显里程（公里）") String mileage,
        @Schema(description = "油量或电量百分比") int energy,
        @Schema(description = "交接时间") String time,
        @Schema(description = "状态") int status) {

    public static SettlementEvidenceRespVO from(RentalSettlementApi.Evidence value) {
        return new SettlementEvidenceRespVO(
                value.number(),
                value.type(),
                value.mileage(),
                value.energy(),
                value.time(),
                value.status());
    }
}
