package cn.iocoder.yudao.module.haiyu.service.finance;

import cn.iocoder.yudao.module.haiyu.api.customer.CustomerCareApi;
import cn.iocoder.yudao.module.haiyu.dal.mysql.finance.DepositChargeMapper.Balance;
import cn.iocoder.yudao.module.haiyu.dal.mysql.finance.DepositChargeMapper.Charge;
import cn.iocoder.yudao.module.haiyu.dal.mysql.finance.DepositChargeMapper;
import cn.iocoder.yudao.module.haiyu.dal.mysql.finance.RentalRefundMapper;
import cn.iocoder.yudao.module.haiyu.dal.mysql.finance.SettlementPostingMapper;
import cn.iocoder.yudao.module.haiyu.enums.finance.ApprovalStageEnum;
import cn.iocoder.yudao.module.haiyu.enums.rental.RentalOrderStatusEnum;
import cn.iocoder.yudao.module.haiyu.service.store.StoreService;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Isolation;
import org.springframework.transaction.annotation.Transactional;

import java.util.List;

import static cn.iocoder.yudao.module.haiyu.service.finance.FinanceValidation.require;

/** 先锁订单再锁现金押金。授信解冻仍由信用渠道回执完成。 */
@Service
@RequiredArgsConstructor
@Transactional(isolation = Isolation.READ_COMMITTED, rollbackFor = Exception.class)
public class DepositChargeServiceImpl implements DepositChargeService {

    private static final int INCIDENT = 1;
    private static final int VIOLATION = 2;
    private static final int PENDING = 1;
    private static final int EXECUTED = 3;
    private static final int DISPUTE_CLOSED = 3;
    private static final int HELD = 2;
    private static final int RENT = 1;
    private static final int RENT_DEPOSIT = 3;
    private static final int VIOLATION_DEPOSIT = 4;
    private static final int INCOME = 1;
    private static final int EXPENSE = 2;
    private static final int DEPOSIT_LINE = 1;
    private static final int RENT_LINE = 2;
    private static final int TRANSFER_LINES = 2;

    private final StoreService stores;
    private static final String REQUEST_PERMISSION = "haiyu:finance:deposit-request";
    private static final String QUERY_PERMISSION = "haiyu:finance:deposit-query";

    private final FinanceReviewer reviewers;
    private final DepositChargeMapper mapper;
    private final RentalRefundMapper reviews;
    private final SettlementPostingMapper posting;
    private final CustomerCareApi care;

    /** 每次操作重新校验门店范围。 */
    private FinanceOperator operator(long store) {
        var actor = FinanceOperator.current();
        require(stores.getStore(store).getTenantId() == actor.tenant(), "门店不可用");
        return actor;
    }

    /** 与小程序申诉、结算及退款共用原订单行锁。 */
    private Long lock(FinanceOperator actor, long store, long order) {
        var branch = stores.lockStore(store);
        require(branch.getTenantId() == actor.tenant(), "门店不可用");
        require(mapper.lockOrder(actor.tenant(), store, order) != null, "订单不在当前门店或尚未还车");
        return branch.getOrgId();
    }

    /** 游标按扣款动作主键递增。 */
    @Override
    public List<Task> list(long store, long after) {
        var actor = operator(store);
        reviewers.requireDepositAction(actor.id(), QUERY_PERMISSION);
        return mapper.tasks(actor.tenant(), store, after).stream()
                .map(t -> new Task(t.id(), t.orderId(), t.number(), t.amount(), t.kind(), t.source(), t.status(),
                        t.dispute(), t.disputeStatus(), t.applicant())).toList();
    }

    /** 锁定原支付分项，禁止用租车押金支付违章或反向挪用。 */
    private Balance balance(long tenant, long store, long order, int kind) {
        require(kind == INCIDENT || kind == VIOLATION, "扣款类型无效");
        var balance = mapper.lockBalance(tenant, store, order, kind);
        require(balance != null && balance.allocated() <= balance.amount(), "现金押金不可用");
        return balance;
    }

    /** 异常须已核损且有稽核照片，违章须已过处理期限且有本单凭证。 */
    private long amount(long tenant, Request form, Balance balance) {
        Long value = form.kind() == INCIDENT
                ? mapper.lockIncident(tenant, form.store(), form.order(), balance.customer(), form.source(), form.file())
                : mapper.lockViolation(tenant, form.store(), form.order(), balance.customer(), form.source(), form.file());
        require(value != null && value > 0, "扣款凭证、时效或核定金额无效");
        return value;
    }

    /** 申请仅预留可扣额度，不改变已收金额。 */
    @Override
    public long request(Request form) {
        var actor = FinanceOperator.current();
        reviewers.requireDepositAction(actor.id(), REQUEST_PERMISSION);
        lock(actor, form.store(), form.order());
        var balance = balance(actor.tenant(), form.store(), form.order(), form.kind());
        long amount = amount(actor.tenant(), form, balance);
        require(amount <= balance.amount() - balance.allocated(), "押金余额不足");
        var key = new DepositChargeMapper.GeneratedKey();
        require(mapper.insertCharge(key, actor.tenant(), balance.deposit(), form.kind(), form.source(),
                form.file(), amount) == 1, "重复扣款申请");
        audit(actor, form.store(), "DEPOSIT_REQUEST", key.getId(), form.reason());
        return key.getId();
    }

    /** 只允许处理本单本店且申请人不同的动作。 */
    private Charge charge(FinanceOperator actor, Review form) {
        var item = mapper.lockCharge(actor.tenant(), form.store(), form.order(), form.action());
        require(item != null && item.applicant() != actor.id(), "扣款不存在或申请人不可自审");
        return item;
    }

    /** 审批时再核证据和金额，复核与成对分录同事务提交。 */
    @Override
    public void approve(Review form, ApprovalStageEnum stage) {
        var actor = FinanceOperator.current();
        Long orgId = lock(actor, form.store(), form.order());
        long tenant = actor.tenant();
        var item = charge(actor, form);
        require(item.status() == PENDING && (item.dispute() == null || item.disputeStatus() == DISPUTE_CLOSED),
                "扣款已处理或存在未决申诉");
        var balance = balance(tenant, form.store(), form.order(), item.kind());
        var source = new Request(form.store(), form.order(), item.kind(), item.source(), item.file(), form.reason());
        require(item.deposit() == balance.deposit() && amount(tenant, source, balance) == item.amount(), "扣款来源变化");
        var vote = FinanceApproval.next(reviews, reviewers, actor, form.store(),
                orgId, FinanceApproval.DEDUCTION, item.id(), stage);
        require(mapper.insertApproval(tenant,
                item, stage.getCode(), vote.round(), vote.minutes(), actor.id(), form.reason()) == 1,
                "扣款审批失败");
        audit(actor, form.store(), "DEPOSIT_APPROVE_" + stage.getCode(), item.id(), form.reason());
        if (stage == ApprovalStageEnum.FINANCE) {
            post(tenant, form.store(), item, balance);
        }
    }

    /** 科目间划转不产生新的渠道实收，原押金金额始终不改。 */
    private void post(long tenant, long store, Charge item, Balance balance) {
        int account = item.kind() == INCIDENT ? RENT_DEPOSIT : VIOLATION_DEPOSIT;
        require(mapper.executeCharge(tenant, item.id()) == 1
                && mapper.post(tenant, store, item, DEPOSIT_LINE, account, EXPENSE) == 1
                && mapper.post(tenant, store, item, RENT_LINE, RENT, INCOME) == 1, "押金划转失败");
        if (item.kind() == VIOLATION) {
            care.recordDeduction(tenant, item.orderId(), item.source(), item.amount(), false);
        }
        if (balance.amount() == balance.allocated() && mapper.pending(tenant, item.deposit()) == 0) {
            require(mapper.consume(tenant, item.deposit()) == 1, "押金状态变化");
        }
    }

    /** 未执行可驳回，已执行须有客户申诉且追加冲正；排除本笔扣款原审批人单方裁决。 */
    @Override
    public void decide(Review form, boolean cancel) {
        var actor = FinanceOperator.current();
        Long orgId = lock(actor, form.store(), form.order());
        require(reviewers.authorized(actor.id(), orgId, ApprovalStageEnum.FINANCE, true), "无押金争议处置权限");
        var item = charge(actor, form);
        require(!mapper.hasReviewed(actor.tenant(), item.id(), actor.id()), "原审批人不可裁决或冲正本笔押金扣款");
        boolean disputed = item.dispute() != null && item.disputeStatus() != DISPUTE_CLOSED;
        require(disputed || (item.status() == PENDING && cancel && item.dispute() == null),
                "没有待处理申请");
        Long refund = null;
        if (cancel && item.status() == PENDING) {
            require(mapper.decline(actor.tenant(), item.id()) == 1, "扣款状态冲突");
        } else if (cancel) {
            refund = reverse(actor, form, item);
        }
        if (disputed) {
            require(mapper.closeDispute(actor.tenant(), item.dispute(), actor.id(), form.reason(), refund) == 1,
                    "申诉已处理");
        }
        audit(actor, form.store(), cancel ? "DEPOSIT_CANCEL" : "DEPOSIT_UPHOLD", item.id(), form.reason());
    }

    /** 在途退款不得叠加补退。尚未退押时恢复余额，已清退或全额抵扣后重新预留补退；已计入已确认结算单的逾期抵扣禁止单边冲正。 */
    private Long reverse(FinanceOperator actor, Review form, Charge item) {
        long tenant = actor.tenant();
        require(item.kind() != INCIDENT || !mapper.isConfirmedOverdueOffset(tenant, item.orderId(), item.source()),
                "该逾期押金抵扣已计入已确认结算单，禁止单边冲正退押");
        require(item.status() == EXECUTED && mapper.reverse(tenant, item) == TRANSFER_LINES,
                "原分录不完整");
        if (item.kind() == VIOLATION) {
            care.recordDeduction(tenant, item.orderId(), item.source(), item.amount(), true);
        }
        if (item.depositStatus() == HELD) {
            return null;
        }
        require(mapper.reopen(tenant, item.deposit()) == 1, "请先核对在途退款");
        return new DepositRefund(tenant, form.order(), form.store(), item.kind())
                .reserve(posting, actor.id(), form.reason(), item.amount());
    }

    /** 违章押金不随租车押金自动退还，未处理违章或申诉须先核对。 */
    @Override
    public long release(long store, long order, String reason) {
        var actor = FinanceOperator.current();
        reviewers.requireDepositAction(actor.id(), REQUEST_PERMISSION);
        lock(actor, store, order);
        long tenant = actor.tenant();
        var balance = balance(tenant, store, order, VIOLATION);
        require(balance.orderStatus() == RentalOrderStatusEnum.COMPLETED.getStatus()
                && mapper.outstandingViolations(tenant, order) == 0 && mapper.pending(tenant, balance.deposit()) == 0,
                "请先完成结算并处理违章及争议");
        long refund = new DepositRefund(tenant, order, store, VIOLATION).reserve(posting, actor.id(), reason, null);
        audit(actor, store, "VIOLATION_RELEASE", refund, reason);
        return refund;
    }

    /** 留存申请、审核、退还及争议处置依据。 */
    private void audit(FinanceOperator actor, long store, String action, long id, String reason) {
        require(reason != null && !reason.isBlank()
                && reviews.insertReviewAudit(actor.tenant(), store, actor.id(), action, id, reason) == 1, "缺少审核依据");
    }
}
