package cn.iocoder.yudao.module.haiyu.service.finance;

import cn.iocoder.yudao.framework.tenant.core.context.TenantContextHolder;
import cn.iocoder.yudao.module.haiyu.api.finance.CreditDepositApi;
import cn.iocoder.yudao.module.haiyu.api.integration.MiniRequestApi.Work;
import cn.iocoder.yudao.module.haiyu.dal.mysql.finance.CreditCallbackMapper;
import cn.iocoder.yudao.module.haiyu.dal.mysql.finance.CreditDepositMapper;
import cn.iocoder.yudao.module.haiyu.enums.rental.RentalOrderStatusEnum;
import cn.iocoder.yudao.module.haiyu.service.rental.RentalOrderStateService;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Propagation;
import org.springframework.transaction.annotation.Transactional;

import java.time.LocalDateTime;
import java.util.List;

import static cn.iocoder.yudao.framework.common.exception.enums.GlobalErrorCodeConstants.FORBIDDEN;
import static cn.iocoder.yudao.framework.common.exception.util.ServiceExceptionUtil.exception;
import static cn.iocoder.yudao.module.haiyu.enums.ErrorCodeConstants.FINANCE_REQUEST_INVALID;

/** 处理信用评估、押金冻结与解冻。 */
@Service
@RequiredArgsConstructor
@Transactional(propagation = Propagation.MANDATORY, rollbackFor = Exception.class)
public class CreditDepositServiceImpl implements CreditDepositApi {

    private static final int AWAITING_EVALUATION = 2;
    private static final int AUTHORIZED = 4;
    private static final int ELIGIBLE = 2;
    private static final int REJECTED = 3;
    private static final int RELEASED_ROWS = 2;

    private final CreditDepositMapper mapper;
    private final CreditCallbackMapper credit;
    private final RentalOrderStateService orders;

    /** 在订单范围内发起信用免押申请。 */
    @Override
    public void apply(long customer, long order, String request) {
        if (mapper.apply(tenant(), customer, order, request) != 1) {
            throw exception(FINANCE_REQUEST_INVALID, "信用申请未登记");
        }
    }

    /** 处理未通过的申请，避免将待确认授权抵扣押金。 */
    @Override
    public void reject(Work work) {
        check(work, AWAITING_EVALUATION);
        if (mapper.reject(work.tenant(), work.request(), work.customer(), work.entity()) != 1) {
            throw exception(FINANCE_REQUEST_INVALID, "评估任务状态不符");
        }
    }

    /** 登记信用评估结果与对应额度。 */
    @Override
    public boolean evaluate(Work work, Evaluation evaluation) {
        check(work, AWAITING_EVALUATION);
        if (!java.util.Objects.equals(work.provider(), evaluation.account())) {
            throw exception(FORBIDDEN);
        }
        boolean eligible = evaluation.score() >= evaluation.threshold() && evaluation.limit() > 0
                && evaluation.until().isAfter(java.time.LocalDateTime.now(java.time.ZoneOffset.UTC));
        if (mapper.evaluate(work.tenant(), work.request(), work.customer(), work.entity(), evaluation.account(),
                evaluation.reference(), evaluation.score(), eligible ? evaluation.limit() : 0,
                eligible ? ELIGIBLE : REJECTED, evaluation.threshold(), evaluation.until()) != 1) {
            throw exception(FINANCE_REQUEST_INVALID, "评估任务状态不符");
        }
        return eligible;
    }

    /** 冻结与信用评估分开处理，评估通过不能代替冻结确认。 */
    @Override
    public void freeze(Work work, long provider, String reference, long amount) {
        check(work, AUTHORIZED);
        if (!java.util.Objects.equals(work.provider(), provider) || amount <= 0 || reference == null || reference.isBlank()) {
            throw exception(FINANCE_REQUEST_INVALID, "没有已通过的评估");
        }
        long tenant = work.tenant();
        orders.lockStatus(tenant, work.entity());
        if (mapper.countConfirmed(tenant, provider, reference, amount, work.entity()) == 1) {
            return;
        }
        int version = orders.lockVersion(tenant, work.entity(), RentalOrderStatusEnum.UNPAID.getStatus());
        List<Long> deposits = mapper.lockDeposit(tenant, work.request(), provider, work.customer(), work.entity(), amount);
        if (deposits.size() != 1) {
            throw exception(FINANCE_REQUEST_INVALID, "订单已变化或额度不足，渠道需解除本次冻结");
        }
        long deposit = deposits.get(0);
        if (mapper.freeze(tenant, deposit, work.request()) != 1
                || mapper.recordFreeze(tenant, deposit, provider, reference, amount) != 1) {
            throw exception(FINANCE_REQUEST_INVALID, "押金或订单状态已变化");
        }
        orders.deductCreditDeposit(tenant, work.entity(), version, amount);
    }

    /** 按原押金记录处理释放结果，保留与冻结业务的对应关系。 */
    @Override
    public void release(long provider, String action, String reference, long amount) {
        if (amount <= 0 || mapper.release(tenant(), action, provider, reference, amount) != RELEASED_ROWS) {
            throw exception(FINANCE_REQUEST_INVALID, "未找到对应待解冻授权");
        }
    }

    /** 复核申请与原订单及押金的关联。 */
    private void check(Work work, int status) {
        if (work.tenant() != tenant() || !"CREDIT".equals(work.type()) || work.status() != status) {
            throw exception(FINANCE_REQUEST_INVALID, "评估任务状态不符");
        }
    }

    /** 在租户过滤有效时读取当前企业编号。 */
    private long tenant() {
        if (TenantContextHolder.isIgnore() || TenantContextHolder.getTenantId() == null) {
            throw exception(FORBIDDEN);
        }
        return TenantContextHolder.getRequiredTenantId();
    }

    /** 复核冻结时效及金额，过期授权转冲正流程。 */
    @Override
    public boolean canFreeze(String key, LocalDateTime until, long amount) {
        return credit.lockEligibleOrder(tenant(), key, until, amount) != null;
    }
}
