package cn.iocoder.yudao.module.haiyu.controller.app.mini.vo;

import cn.iocoder.yudao.module.haiyu.api.finance.RentalSettlementApi;
import io.swagger.v3.oas.annotations.media.Schema;

import java.math.BigDecimal;

@Schema(description = "小程序 - 结算金额")
public record SettlementAmountRespVO(
        @Schema(description = "版本") int revision,
        @Schema(description = "租金分") long rent,
        @Schema(description = "逾期费分") long overdue,
        @Schema(description = "油电费（分）") long energy,
        @Schema(description = "超里程费（分）") long mileage,
        @Schema(description = "损失费分") long damage,
        @Schema(description = "净收分") long paid,
        @Schema(description = "应收分") long due,
        @Schema(description = "差额分") long difference,
        @Schema(description = "逾期小时") int hours,
        @Schema(description = "油电消耗百分比") int lost,
        @Schema(description = "行驶公里") BigDecimal distance) {

    public static SettlementAmountRespVO from(RentalSettlementApi.Amount value) {
        return value == null ? null : new SettlementAmountRespVO(
                value.revision(),
                value.rent(),
                value.overdue(),
                value.energy(),
                value.mileage(),
                value.damage(),
                value.paid(),
                value.due(),
                value.difference(),
                value.hours(),
                value.lost(),
                value.distance());
    }
}
