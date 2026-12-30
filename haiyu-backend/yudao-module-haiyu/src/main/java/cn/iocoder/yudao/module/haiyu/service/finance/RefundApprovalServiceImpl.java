package cn.iocoder.yudao.module.haiyu.service.finance;

import cn.iocoder.yudao.module.haiyu.api.finance.RefundApprovalApi;
import cn.iocoder.yudao.module.haiyu.dal.mysql.finance.RentalRefundMapper;
import cn.iocoder.yudao.module.haiyu.enums.finance.ApprovalStageEnum;
import cn.iocoder.yudao.module.haiyu.service.store.StoreService;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import static cn.iocoder.yudao.module.haiyu.service.finance.FinanceValidation.require;

/** 同一申请的审核串行执行，初审与财务复核不得由同一人完成。 */
@Service
@RequiredArgsConstructor
public class RefundApprovalServiceImpl implements RefundApprovalApi {

    private final RentalRefundMapper mapper;
    private final StoreService stores;
    private final FinanceReviewer reviewers;

    /** 核对门店范围、审批顺序和不同操作人，只有最终复核能推进状态。 */
    @Override
    @Transactional(rollbackFor = Exception.class)
    public void approve(long store, long refund, ApprovalStageEnum stage, String reason) {
        var actor = FinanceOperator.current();
        long tenant = actor.tenant();
        var branch = stores.lockStore(store);
        require(branch.getTenantId() == tenant, "门店不可用");
        long staff = actor.id();
        require(mapper.lockApprovable(tenant, store, refund, staff).size() == 1,
                "请核对变更复核和签约回执，申请人不可自审");
        var approval = FinanceApproval.next(mapper, reviewers, actor, store, branch.getOrgId(),
                FinanceApproval.REFUND, refund, stage);
        require(mapper.insertApproval(approval.round(), approval.minutes(), stage.getCode(), staff, reason,
                tenant, refund) == 1, "审批记录保存失败");
        require(mapper.insertReviewAudit(tenant, store, staff,
                "REFUND_" + stage.getCode(), refund, reason) == 1,
                "审核记录写入失败");
        if (stage == ApprovalStageEnum.FINANCE) {
            require(mapper.approve(tenant, refund) == 1, "退款审批状态已变化");
        }
    }
}
