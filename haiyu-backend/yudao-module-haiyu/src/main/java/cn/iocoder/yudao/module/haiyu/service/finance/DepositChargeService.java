package cn.iocoder.yudao.module.haiyu.service.finance;

import cn.iocoder.yudao.module.haiyu.enums.finance.ApprovalStageEnum;

import java.util.List;

/** 现金押金扣款、异议及违章押金退还。 */
public interface DepositChargeService {

    record Request(long store, long order, int kind, long source, long file, String reason) {
    }

    record Review(long store, long order, long action, String reason) {
    }

    record Task(long id, long orderId, String number, long amount, int kind, long source, int status,
                String dispute, Integer disputeStatus, long applicant) {
    }

    /** 查询待复核或待处理的申诉。 */
    List<Task> list(long store, long after);

    /** 从原始凭证和业务单提取金额。 */
    long request(Request request);

    /** 初审与复核由不同后台账号执行。 */
    void approve(Review review, ApprovalStageEnum stage);

    /** 驳回扣款或处理争议，已执行动作只能追加冲正。 */
    void decide(Review review, boolean cancel);

    /** 违章押金独立退还，仍需走原退款审批。 */
    long release(long store, long order, String reason);
}
