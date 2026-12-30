package cn.iocoder.yudao.module.haiyu.service.finance;

import cn.iocoder.yudao.framework.tenant.core.context.TenantContextHolder;
import cn.iocoder.yudao.module.haiyu.api.finance.OrderRefundAllocationApi;
import cn.iocoder.yudao.module.haiyu.api.finance.RefundAllocationApi;
import cn.iocoder.yudao.module.haiyu.api.rental.RentalOrderQueryApi;
import cn.iocoder.yudao.module.haiyu.dal.mysql.finance.RefundAllocationMapper;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Propagation;
import org.springframework.transaction.annotation.Transactional;

import static cn.iocoder.yudao.module.haiyu.service.finance.FinanceValidation.require;

/** 仅从已鉴权并锁定的订单提取退款归属。 */
@Service
@RequiredArgsConstructor
public class OrderRefundAllocationServiceImpl implements OrderRefundAllocationApi {

    private static final int PENDING_REVIEW = 1;
    private static final int ROWS_PER_DEPOSIT = 2;

    private final RefundAllocationApi refunds;
    private final RefundAllocationMapper mapper;

    /** 订单归属来自服务端，禁止使用表单提供的租户和门店替代。 */
    @Override
    public void request(RentalOrderQueryApi.Locked order, Long change, Long settlement, Long staff,
                        long rent, long deposits) {
        var ref = new RefundAllocationApi.OrderRef(order.tenant(), order.id(), order.store());
        refunds.request(ref, change, settlement, staff, rent, deposits);
    }

    /** 与变更状态同事务。每笔押金同时更新预留动作和押金本身，少改任一行都不允许提交。 */
    @Override
    @Transactional(propagation = Propagation.MANDATORY, rollbackFor = Exception.class)
    public void cancelChangeRefunds(long tenant, long changeId) {
        require(!TenantContextHolder.isIgnore() && TenantContextHolder.getRequiredTenantId() == tenant, "退款租户不符");
        var statuses = mapper.lockChangeRefunds(tenant, changeId);
        if (statuses.isEmpty()) {
            return;
        }
        require(statuses.stream().allMatch(status -> status == PENDING_REVIEW),
                "退款已提交，无法撤回");
        int deposits = mapper.lockRefundDeposits(tenant, changeId).size();
        require(mapper.releaseReservedDeposit(tenant, changeId) == deposits * ROWS_PER_DEPOSIT, "押金预留与退款明细不符");
        require(mapper.closeUnsubmittedRefund(tenant, changeId) == statuses.size(),
                "退款状态已变化");
    }
}
