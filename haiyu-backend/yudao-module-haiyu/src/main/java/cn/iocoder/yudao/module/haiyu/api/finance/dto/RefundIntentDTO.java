package cn.iocoder.yudao.module.haiyu.api.finance.dto;

/** payRefundId 非空表示已找到 Pay 证据，禁止再次发起。 */
public record RefundIntentDTO(String number, String paymentNumber, int amountCent, String reason, Long payRefundId) {
}
