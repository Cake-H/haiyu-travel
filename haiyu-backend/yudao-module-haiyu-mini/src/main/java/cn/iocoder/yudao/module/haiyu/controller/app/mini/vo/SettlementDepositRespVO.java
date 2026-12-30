package cn.iocoder.yudao.module.haiyu.controller.app.mini.vo;

import cn.iocoder.yudao.module.haiyu.api.finance.RentalSettlementApi;
import io.swagger.v3.oas.annotations.media.Schema;

@Schema(description = "小程序 - 押金或退款")
public record SettlementDepositRespVO(
        @Schema(description = "类型") int type,
        @Schema(description = "金额（分）") long amount,
        @Schema(description = "状态") int status) {

    public static SettlementDepositRespVO from(RentalSettlementApi.Deposit value) {
        return new SettlementDepositRespVO(
                value.type(),
                value.amount(),
                value.status());
    }
}
