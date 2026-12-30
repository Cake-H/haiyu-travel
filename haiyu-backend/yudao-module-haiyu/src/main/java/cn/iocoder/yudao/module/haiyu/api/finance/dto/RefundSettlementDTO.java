package cn.iocoder.yudao.module.haiyu.api.finance.dto;

/** 本次到账恰好补足待退差额时，由调用方在同一事务中完成结算。 */
public record RefundSettlementDTO(long orderId, long revisionId, long differenceCent) {
}
