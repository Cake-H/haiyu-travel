package cn.iocoder.yudao.module.haiyu.service.finance;

import cn.iocoder.yudao.module.haiyu.dal.mysql.finance.RentalRefundMapper;
import cn.iocoder.yudao.module.haiyu.enums.finance.ApprovalStageEnum;

import static cn.iocoder.yudao.framework.common.exception.util.ServiceExceptionUtil.exception;
import static cn.iocoder.yudao.module.haiyu.enums.ErrorCodeConstants.APPROVAL_ACCESS_REVOKED;
import static cn.iocoder.yudao.module.haiyu.service.finance.FinanceValidation.require;

/** 调用方先锁业务单。两级审批共用轮次，重新初审只追加记录。 */
record FinanceApproval(int round, int minutes) {

    static final int REFUND = 1;
    static final int DEDUCTION = 2;
    private static final int APPROVED = 1;

    /** 仅接受本轮有效且不同账号的初审。 */
    static FinanceApproval next(RentalRefundMapper mapper, FinanceReviewer reviewers, FinanceOperator actor,
                                long store, Long orgId, int type, long id, ApprovalStageEnum stage) {
        boolean deduction = type == DEDUCTION;
        if (stage == null || !reviewers.authorized(actor.id(), orgId, stage, deduction)) {
            throw exception(APPROVAL_ACCESS_REVOKED);
        }
        var voters = mapper.lockApprovers(actor.tenant(), type, id);
        Integer minutes = mapper.approvalMinutes(actor.tenant(), store);
        require(minutes != null && minutes > 0, "请配置资金复核有效分钟数");
        int round = voters.isEmpty() ? 1 : voters.get(0).round();
        if (stage == ApprovalStageEnum.FIRST) {
            if (!voters.isEmpty()) {
                require(voters.stream().anyMatch(v -> !valid(v, reviewers, orgId, deduction)),
                        "本轮审批仍有效");
                round = Math.incrementExact(round);
            }
        } else {
            require(voters.size() == 1 && voters.get(0).stage() == ApprovalStageEnum.FIRST.getCode()
                    && valid(voters.get(0), reviewers, orgId, deduction) && voters.get(0).reviewer() != actor.id(), "初审无效或重复审批");
        }
        return new FinanceApproval(round, minutes);
    }

    /** 已撤权的审批不能作为后续授权，原记录保留供审计。 */
    static boolean valid(RentalRefundMapper.Vote vote, FinanceReviewer reviewers, Long orgId, boolean deduction) {
        if (vote.expired() || vote.decision() != APPROVED) {
            return false;
        }
        for (var stage : ApprovalStageEnum.values()) {
            if (vote.stage() == stage.getCode()) {
                return reviewers.authorized(vote.reviewer(), orgId, stage, deduction);
            }
        }
        return false;
    }

}
