package cn.iocoder.yudao.module.haiyu.controller.app.mini.vo;

import cn.iocoder.yudao.module.haiyu.api.finance.RentalSettlementApi;
import io.swagger.v3.oas.annotations.media.Schema;

import java.util.List;

@Schema(description = "小程序 - 结算明细")
public record SettlementSummaryRespVO(
        @Schema(description = "交接记录") List<SettlementEvidenceRespVO> evidence,
        @Schema(description = "押金") List<SettlementDepositRespVO> deposits,
        @Schema(description = "扣款") List<SettlementActionRespVO> charges,
        @Schema(description = "费用明细") SettlementAmountRespVO amount,
        @Schema(description = "状态") int status,
        @Schema(description = "退款") List<SettlementDepositRespVO> refunds) {

    public static SettlementSummaryRespVO from(RentalSettlementApi.Summary value) {
        return new SettlementSummaryRespVO(
                value.evidence().stream().map(SettlementEvidenceRespVO::from).toList(),
                value.deposits().stream().map(SettlementDepositRespVO::from).toList(),
                value.charges().stream().map(SettlementActionRespVO::from).toList(),
                SettlementAmountRespVO.from(value.amount()),
                value.status(),
                value.refunds().stream().map(SettlementDepositRespVO::from).toList());
    }
}
