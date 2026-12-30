package cn.iocoder.yudao.module.haiyu.api.finance;

/** 退款提交及历史退款结果核对。 */
public interface RentalRefundApi {

    /** 只提交通过复核的退款申请，渠道结果另行确认。 */
    long submitApproved(long storeId, long refundId, String reason, String ip);

    /** 按原退款编号查证支付模块的终态与金额。 */
    void reconcile(long payId, String number);
}
