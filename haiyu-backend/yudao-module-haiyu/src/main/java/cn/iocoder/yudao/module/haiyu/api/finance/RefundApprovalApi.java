package cn.iocoder.yudao.module.haiyu.api.finance;

import cn.iocoder.yudao.module.haiyu.enums.finance.ApprovalStageEnum;
/** 退款复核与渠道出款分开处理。 */
public interface RefundApprovalApi {

    /** 按阶段复核同一门店的退款申请，实际审批人来自后台登录账号。 */
    void approve(long store, long refund, ApprovalStageEnum stage, String reason);
}
