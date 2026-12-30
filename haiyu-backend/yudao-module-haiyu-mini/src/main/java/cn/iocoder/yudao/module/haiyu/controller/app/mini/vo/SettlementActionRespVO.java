package cn.iocoder.yudao.module.haiyu.controller.app.mini.vo;

import cn.iocoder.yudao.module.haiyu.api.finance.RentalSettlementApi;
import io.swagger.v3.oas.annotations.media.Schema;

@Schema(description = "小程序 - 扣款")
public record SettlementActionRespVO(
        @Schema(description = "编号") long id,
        @Schema(description = "金额（分）") long amount,
        @Schema(description = "状态") int status,
        @Schema(description = "事由") String reason,
        @Schema(description = "已申诉") boolean disputed) {

    public static SettlementActionRespVO from(RentalSettlementApi.Action value) {
        return new SettlementActionRespVO(
                value.id(),
                value.amount(),
                value.status(),
                value.reason(),
                value.disputed());
    }
}
