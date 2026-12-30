package cn.iocoder.yudao.module.haiyu.service.finance;

import cn.iocoder.yudao.framework.tenant.core.context.TenantContextHolder;
import cn.iocoder.yudao.module.haiyu.api.finance.SettlementPostingApi;
import cn.iocoder.yudao.module.haiyu.dal.mysql.finance.SettlementPostingMapper;
import cn.iocoder.yudao.module.haiyu.service.rental.RentalOrderStateService;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Propagation;
import org.springframework.transaction.annotation.Transactional;

import java.util.UUID;

import static cn.iocoder.yudao.module.haiyu.enums.rental.RentalOrderStatusEnum.AWAITING_SETTLEMENT;
import static cn.iocoder.yudao.module.haiyu.service.finance.FinanceValidation.require;

/** 补收或退款核实后才结清对应版本，退款申请和押金预留随订单一同提交。 */
@Service
@RequiredArgsConstructor
@Transactional(rollbackFor = Exception.class)
public class SettlementPostingServiceImpl implements SettlementPostingApi {

    private static final int RENTAL_DEPOSIT = 1;
    private static final int VIOLATION_DEPOSIT = 2;

    private final RentalOrderStateService stateService;
    private final SettlementPostingMapper mapper;

    /** 核对租户后锁定原订单，后续金额核对均使用锁内版本。 */
    private SettlementPostingMapper.Order lock(long tenant, long orderId) {
        checkTenant(tenant);
        var order = mapper.lockOrder(tenant, orderId);
        require(order != null, "结算订单不存在");
        return order;
    }

    /** 禁止从其他企业或忽略租户的上下文推进结算。 */
    private void checkTenant(long tenant) {
        require(!TenantContextHolder.isIgnore() && TenantContextHolder.getRequiredTenantId() == tenant,
                "结算归属不符");
    }

    /** 完成已核实的结算，订单状态与押金申请同事务提交。 */
    @Override
    public void complete(long tenant, long orderId) {
        complete(lock(tenant, orderId), false);
    }

    /** 为仍冻结的信用押金登记释放请求，等待渠道最终确认。 */
    @Override
    public void requestRelease(long tenant, long orderId) {
        checkTenant(tenant);
        int count = mapper.insertReleaseActions(tenant, orderId);
        require(mapper.markReleasing(tenant, orderId) == count, "信用押金释放记录不一致");
    }

    /** 锁定订单并核对结算版本和差额，防止旧回执结清新账单。 */
    @Override
    public void paid(long tenant, long orderId, long revision, long amount) {
        var order = lock(tenant, orderId);
        require(order.status() == AWAITING_SETTLEMENT.getStatus()
                && mapper.settleRevision(tenant, orderId, revision, amount, order.revision()) == 1, "结算版本或补收金额已变化");
        complete(order, true);
    }

    /** 完成已核实的结算，订单状态与押金申请同事务提交。 */
    private void complete(SettlementPostingMapper.Order order, boolean additional) {
        long tenant = order.tenant();
        stateService.complete(tenant, order.id(), order.customer(), additional);
        requestRelease(tenant, order.id());
        new DepositRefund(tenant, order.id(), order.store(), RENTAL_DEPOSIT)
                .reserve(mapper, null, "结算后退租车押金", null);
    }

    /** 新单和两类押金必须在同一事务登记，零金额不建账。 */
    @Override
    @Transactional(propagation = Propagation.MANDATORY, rollbackFor = Exception.class)
    public void openDeposits(long tenant, long store, long order, long rental, long violation) {
        require(TenantContextHolder.getRequiredTenantId() == tenant, "订单租户不一致");
        deposit(tenant, store, order, RENTAL_DEPOSIT, rental);
        deposit(tenant, store, order, VIOLATION_DEPOSIT, violation);
    }

    /** 各类押金独立编号，不与租金混记。 */
    private void deposit(long tenant, long store, long order, int type, long amount) {
        require(amount >= 0, "押金金额无效");
        if (amount > 0) {
            require(mapper.insertDeposit(tenant, UUID.randomUUID().toString(), order, store, type, amount) == 1,
                    "押金登记失败");
        }
    }

    /** 仅清理未入账押金，已授权项目沿用既有解冻指令。 */
    @Override
    @Transactional(propagation = Propagation.MANDATORY, rollbackFor = Exception.class)
    public void cancelDeposits(long tenant, long order) {
        require(TenantContextHolder.getRequiredTenantId() == tenant, "订单租户不一致");
        mapper.cancelDeposit(tenant, order);
        requestRelease(tenant, order);
    }
}
