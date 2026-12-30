package cn.iocoder.yudao.module.haiyu.service.finance;

import cn.iocoder.yudao.framework.mybatis.core.query.LambdaQueryWrapperX;
import cn.iocoder.yudao.framework.tenant.core.context.TenantContextHolder;
import cn.iocoder.yudao.module.haiyu.api.finance.dto.RefundIntentDTO;
import cn.iocoder.yudao.module.haiyu.api.finance.dto.RefundSettlementDTO;
import cn.iocoder.yudao.module.haiyu.dal.dataobject.finance.RefundDO;
import cn.iocoder.yudao.module.haiyu.dal.mysql.finance.RentalRefundMapper.Allocation;
import cn.iocoder.yudao.module.haiyu.dal.mysql.finance.RentalRefundMapper.Evidence;
import cn.iocoder.yudao.module.haiyu.dal.mysql.finance.RentalRefundMapper.Payment;
import cn.iocoder.yudao.module.haiyu.dal.mysql.finance.RentalRefundMapper;
import cn.iocoder.yudao.module.haiyu.enums.finance.ApprovalStageEnum;
import cn.iocoder.yudao.module.haiyu.service.store.StoreService;
import cn.iocoder.yudao.module.pay.enums.refund.PayRefundStatusEnum;
import lombok.RequiredArgsConstructor;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Isolation;
import org.springframework.transaction.annotation.Propagation;
import org.springframework.transaction.annotation.Transactional;

import java.time.LocalDateTime;
import java.time.ZoneOffset;
import java.util.List;
import java.util.Objects;
import java.util.Optional;

import static cn.iocoder.yudao.framework.common.exception.util.ServiceExceptionUtil.exception;
import static cn.iocoder.yudao.module.haiyu.enums.ErrorCodeConstants.REFUND_EVIDENCE_INVALID;
import static cn.iocoder.yudao.module.haiyu.enums.ErrorCodeConstants.REFUND_PENDING;
import static cn.iocoder.yudao.module.haiyu.enums.ErrorCodeConstants.REFUND_REVIEW_REQUIRED;
import static cn.iocoder.yudao.module.haiyu.enums.finance.RefundStatusEnum.APPROVED;
import static cn.iocoder.yudao.module.haiyu.enums.finance.RefundStatusEnum.FAILED;
import static cn.iocoder.yudao.module.haiyu.enums.finance.RefundStatusEnum.PROCESSING;
import static cn.iocoder.yudao.module.haiyu.enums.finance.RefundStatusEnum.SUCCEEDED;

/** 维护退款意图、分项预留和渠道结果。 */
@Service
@RequiredArgsConstructor
public class RefundIntentServiceImpl implements RefundIntentService {

    private final RentalRefundMapper mapper;
    private final StoreService stores;
    private final FinanceReviewer reviewers;

    /** 锁顺序为退款单、原收款、分项。提交事务内不调用渠道，复核和分项预留必须仍然有效。 */
    @Override
    @PreAuthorize("@ss.hasPermission('haiyu:review:finance')")
    @Transactional(propagation = Propagation.REQUIRES_NEW, isolation = Isolation.READ_COMMITTED,
            rollbackFor = Exception.class)
    public RefundIntentDTO prepare(long storeId, long refundId, String reason) {
        Long tenant = tenantId();
        Long staff = FinanceOperator.current().id();
        var branch = stores.lockStore(storeId);
        if (!tenant.equals(branch.getTenantId())) {
            throw exception(REFUND_REVIEW_REQUIRED);
        }
        RefundDO refund = mapper.selectOne(new LambdaQueryWrapperX<RefundDO>()
                .eq(RefundDO::getTenantId, tenant).eq(RefundDO::getStoreId, storeId)
                .eq(RefundDO::getId, refundId).last("FOR UPDATE"));
        Payment payment = lockPayment(refund);
        Evidence existing = evidence(refund, payment);
        if (PROCESSING.getStatus().equals(refund.getStatus()) || SUCCEEDED.getStatus().equals(refund.getStatus())) {
            if (existing == null) {
                throw exception(REFUND_PENDING);
            }
            bind(refund, existing.id());
            return intent(refund, payment, existing.id());
        }
        boolean retry = FAILED.getStatus().equals(refund.getStatus());
        if (retry) {
            // 仅财务再次明确操作且 Pay 确认失败时，允许沿用原商户号重试。超时或等待一律不能重发。
            if (existing == null || !PayRefundStatusEnum.isFailure(existing.status()) || !existing.id().equals(refund.getPayRefundId())
                    || refund.getNextRetryAt() == null || refund.getNextRetryAt().isAfter(LocalDateTime.now(ZoneOffset.UTC))) {
                throw exception(REFUND_PENDING);
            }
        } else if (!APPROVED.getStatus().equals(refund.getStatus()) || refund.getPayRefundId() != null) {
            throw exception(REFUND_REVIEW_REQUIRED);
        }
        var votes = mapper.lockApprovers(tenant, FinanceApproval.REFUND, refundId);
        if (staff.equals(refund.getApplicantStaffId()) || !mapper.hasApprovals(refund)
                || !reviewers.authorized(staff, branch.getOrgId(), ApprovalStageEnum.FINANCE, false)
                || votes.size() != ApprovalStageEnum.values().length
                || votes.stream().anyMatch(v -> !FinanceApproval.valid(v, reviewers, branch.getOrgId(), false))) {
            throw exception(REFUND_REVIEW_REQUIRED);
        }
        validateAllocations(refund);
        refund.setStatus(PROCESSING.getStatus());
        if (existing != null) {
            refund.setPayRefundId(existing.id());
        }
        update(refund, retry ? FAILED.getStatus() : APPROVED.getStatus());
        if (mapper.audit(refund, staff, reason) != 1) {
            throw exception(REFUND_EVIDENCE_INVALID);
        }
        return intent(refund, payment, retry ? null : refund.getPayRefundId());
    }

    /** 组装退款提交所需的原单及意图信息。 */
    private RefundIntentDTO intent(RefundDO refund, Payment payment, Long payId) {
        return new RefundIntentDTO(refund.getRefundNo(), payment.number(), Math.toIntExact(refund.getRefundCent()),
                refund.getReason(), payId);
    }

    /** 将支付模块返回的退款标识关联到本地意图，等待最终结果。 */
    @Override
    @Transactional(propagation = Propagation.REQUIRES_NEW, rollbackFor = Exception.class)
    public void associate(String number, long payRefundId) {
        RefundDO refund = lock(number);
        verify(refund, payRefundId);
        bind(refund, payRefundId);
    }

    /** 按已预留的分项入账，重复通知不能重复扣减余额。 */
    @Override
    @Transactional(propagation = Propagation.MANDATORY, rollbackFor = Exception.class)
    public Optional<RefundSettlementDTO> confirm(String number, long payRefundId, String paymentNumber,
                                                 int amountCent, LocalDateTime refundedAt) {
        RefundDO refund = lock(number);
        Evidence evidence = verify(refund, payRefundId);
        if (evidence.refundNo() == null || evidence.refundNo().isBlank()
                || (refund.getProviderRef() != null && !refund.getProviderRef().equals(evidence.refundNo()))
                || refundedAt == null || !PayRefundStatusEnum.isSuccess(evidence.status()) || !paymentNumber.equals(evidence.paymentNumber())
                || amountCent != evidence.amount()) {
            throw exception(REFUND_EVIDENCE_INVALID);
        }
        if (SUCCEEDED.getStatus().equals(refund.getStatus())) {
            return Optional.empty();
        }
        if (!PROCESSING.getStatus().equals(refund.getStatus())) {
            throw exception(REFUND_EVIDENCE_INVALID);
        }
        List<Allocation> lines = validateAllocations(refund);
        refund.setPayRefundId(payRefundId);
        refund.setStatus(SUCCEEDED.getStatus());
        refund.setRefundedAt(refundedAt);
        refund.setProviderRef(evidence.refundNo());
        update(refund, PROCESSING.getStatus());
        if (mapper.postLedger(refund, refundedAt) != lines.size()) {
            throw exception(REFUND_EVIDENCE_INVALID);
        }
        long deposits = lines.stream().filter(line -> line.depositId() != null).count();
        if (deposits > 0 && mapper.releaseDeposits(refund, refundedAt) != deposits * 2) {
            throw exception(REFUND_EVIDENCE_INVALID);
        }
        return settlement(refund);
    }

    /** 从已核实退款中提取需继续结算的版本和金额。 */
    private Optional<RefundSettlementDTO> settlement(RefundDO refund) {
        if (refund.getSettlementRevisionId() == null) {
            return Optional.empty();
        }
        Long due = mapper.lockDifference(refund);
        Long paid = mapper.sumRefunded(refund);
        if (due == null || paid == null || paid > Math.negateExact(due)) {
            throw exception(REFUND_EVIDENCE_INVALID);
        }
        if (paid < -due) {
            return Optional.empty();
        }
        return Optional.of(new RefundSettlementDTO(refund.getOrderId(), refund.getSettlementRevisionId(), due));
    }

    /** 仅将明确失败的原渠道退款记为失败。 */
    @Override
    @Transactional(propagation = Propagation.MANDATORY, rollbackFor = Exception.class)
    public void fail(String number, long payRefundId, String paymentNumber, int amountCent) {
        RefundDO refund = lock(number);
        Evidence evidence = verify(refund, payRefundId);
        if (!PayRefundStatusEnum.isFailure(evidence.status()) || !paymentNumber.equals(evidence.paymentNumber())
                || amountCent != evidence.amount() || SUCCEEDED.getStatus().equals(refund.getStatus())) {
            throw exception(REFUND_EVIDENCE_INVALID);
        }
        if (!FAILED.getStatus().equals(refund.getStatus())) {
            refund.setPayRefundId(payRefundId);
            refund.setStatus(FAILED.getStatus());
            refund.setNextRetryAt(LocalDateTime.now(ZoneOffset.UTC).plusHours(1));
            update(refund, PROCESSING.getStatus());
        }
    }

    /** 拒绝忽略租户的资金操作。 */
    private Long tenantId() {
        if (TenantContextHolder.isIgnore() || TenantContextHolder.getTenantId() == null) {
            throw exception(REFUND_EVIDENCE_INVALID);
        }
        return TenantContextHolder.getRequiredTenantId();
    }

    /** 锁定退款申请以串行化重复提交与通知。 */
    private RefundDO lock(String number) {
        RefundDO refund = mapper.selectOne(new LambdaQueryWrapperX<RefundDO>()
                .eq(RefundDO::getTenantId, tenantId()).eq(RefundDO::getRefundNo, number).last("FOR UPDATE"));
        if (refund == null || !(PROCESSING.getStatus().equals(refund.getStatus())
                || SUCCEEDED.getStatus().equals(refund.getStatus()) || FAILED.getStatus().equals(refund.getStatus()))) {
            throw exception(REFUND_EVIDENCE_INVALID);
        }
        return refund;
    }

    /** 按原收款单加锁，防止多笔退款同时占用余额。 */
    private Payment lockPayment(RefundDO refund) {
        if (refund == null || !"CNY".equals(refund.getCurrencyCode()) || refund.getRefundCent() <= 0) {
            throw exception(REFUND_EVIDENCE_INVALID);
        }
        Payment payment = mapper.lockPayment(refund);
        if (payment == null || payment.channelId() == null || payment.amount() < refund.getRefundCent()) {
            throw exception(REFUND_EVIDENCE_INVALID);
        }
        return payment;
    }

    /** 逐项核对退款金额、原收款归属及已占用额度。 */
    private List<Allocation> validateAllocations(RefundDO refund) {
        List<Allocation> lines = mapper.lockAllocations(refund);
        long total = 0;
        for (Allocation line : lines) {
            if (!refund.getPaymentId().equals(line.paymentId()) || line.requested() <= 0
                    || line.reserved() == null || line.available() < line.reserved()) {
                throw exception(REFUND_REVIEW_REQUIRED);
            }
            total = Math.addExact(total, line.requested());
        }
        if (total != refund.getRefundCent()) {
            throw exception(REFUND_REVIEW_REQUIRED);
        }
        return lines;
    }

    /** 核对渠道结果与本地意图的订单和金额。 */
    private Evidence verify(RefundDO refund, long payRefundId) {
        Evidence row = evidence(refund, lockPayment(refund));
        if (row == null || row.id() != payRefundId) {
            throw exception(REFUND_EVIDENCE_INVALID);
        }
        return row;
    }

    /** 读取用于确认退款的原单凭据。 */
    private Evidence evidence(RefundDO refund, Payment payment) {
        List<Evidence> matches = mapper.selectEvidence(refund, payment.appId());
        if (matches.isEmpty()) {
            return null;
        }
        Evidence row = matches.get(0);
        if (matches.size() != 1 || !payment.orderId().equals(row.orderId())
                || !payment.number().equals(row.paymentNumber()) || !refund.getRefundCent().equals(row.amount())
                || !payment.amount().equals(row.originalAmount()) || !payment.channelId().equals(row.channelId())
                || !payment.tradeNo().equals(row.tradeNo()) || !RentalPaymentServiceImpl.CHANNEL.equals(row.channelCode())
                || (refund.getPayRefundId() != null && !Objects.equals(refund.getPayRefundId(), row.id()))) {
            throw exception(REFUND_EVIDENCE_INVALID);
        }
        return row;
    }

    /** 绑定外部退款编号，防止重复通知改绑其他交易。 */
    private void bind(RefundDO refund, long payId) {
        if (refund.getPayRefundId() == null) {
            refund.setPayRefundId(payId);
            update(refund, refund.getStatus());
        }
    }

    /** 按原状态条件更新，冲突时回滚本次处理。 */
    private void update(RefundDO refund, int expected) {
        if (mapper.updateIntent(refund, expected) != 1) {
            throw exception(REFUND_EVIDENCE_INVALID);
        }
    }

    /** 人工核查仅绑定已核验的记录。无凭据时保留预留额度和原意图。 */
    @Override
    @Transactional(isolation = Isolation.READ_COMMITTED, rollbackFor = Exception.class)
    public boolean inspect(long storeId, long refundId, String reason) {
        long tenant = tenantId();
        long staff = FinanceOperator.current().id();
        var branch = stores.lockStore(storeId);
        if (branch.getTenantId() != tenant || !reviewers.authorized(staff, branch.getOrgId(),
                ApprovalStageEnum.FINANCE, false) || reason == null || reason.isBlank()) {
            throw exception(REFUND_REVIEW_REQUIRED);
        }
        RefundDO refund = mapper.selectOne(new LambdaQueryWrapperX<RefundDO>()
                .eq(RefundDO::getTenantId, tenant).eq(RefundDO::getStoreId, storeId)
                .eq(RefundDO::getId, refundId).eq(RefundDO::getStatus, PROCESSING.getStatus()).last("FOR UPDATE"));
        Evidence match = evidence(refund, lockPayment(refund));
        if (match != null) {
            bind(refund, match.id());
        }
        String action = match == null ? "REFUND_UNCONFIRMED" : "REFUND_VERIFIED";
        if (mapper.insertReviewAudit(tenant, storeId, staff, action, refundId, reason) != 1) {
            throw exception(REFUND_EVIDENCE_INVALID);
        }
        return match != null;
    }

}
