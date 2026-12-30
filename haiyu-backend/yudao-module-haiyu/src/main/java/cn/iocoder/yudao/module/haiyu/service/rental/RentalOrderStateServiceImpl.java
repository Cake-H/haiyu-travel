package cn.iocoder.yudao.module.haiyu.service.rental;

import cn.iocoder.yudao.framework.tenant.core.context.TenantContextHolder;
import cn.iocoder.yudao.module.haiyu.dal.mysql.rental.RentalOrderStateMapper;
import cn.iocoder.yudao.module.haiyu.enums.rental.RentalOrderStatusEnum;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Propagation;
import org.springframework.transaction.annotation.Transactional;

import static cn.iocoder.yudao.module.haiyu.enums.rental.RentalOrderActorEnum.*;
import static cn.iocoder.yudao.module.haiyu.enums.rental.RentalOrderStatusEnum.*;
import static cn.iocoder.yudao.module.haiyu.service.rental.RentalCatalog.require;

/** 订单变更只在持有主单锁的短事务中写入，任何一项失败都回滚。 */
@Service
@RequiredArgsConstructor
@Transactional(propagation = Propagation.MANDATORY, rollbackFor = Exception.class)
public class RentalOrderStateServiceImpl implements RentalOrderStateService {

    private final RentalOrderStateMapper mapper;

    /** 拒绝无租户或忽略租户的调用。 */
    private void checkTenant(long tenant) {
        require(!TenantContextHolder.isIgnore() && TenantContextHolder.getRequiredTenantId() == tenant, "订单归属无效");
    }

    /** 同一订单的付款、取消、超时、履约和变更使用同一把主单行锁。 */
    @Override
    public int lockVersion(long tenant, long orderId, int expected) {
        checkTenant(tenant);
        var current = mapper.lockState(tenant, orderId);
        require(current != null && current.status() == expected, "订单状态已变化");
        return current.version();
    }

    /** 以主单写版本生成事件序号，唯一键阻止重复登记。 */
    @Override
    public void record(long tenant, long orderId, int before, int after, Long actor, int actorType, String reason) {
        checkTenant(tenant);
        require(mapper.insertFlow(tenant, orderId, before, after, actorType, actor, reason) == 1, "订单流水登记失败");
        require(mapper.insertEvent(tenant, orderId, before, after) == 1, "订单事件登记失败");
    }

    /** 支付确认只推进原订单，不恢复已取消订单。 */
    @Override
    public void paid(long tenant, long orderId, long amount) {
        int version = lockVersion(tenant, orderId, UNPAID.getStatus());
        require(mapper.confirmOrder(tenant, orderId, amount, version) == 1, "支付订单状态异常，请核对");
        record(tenant, orderId, UNPAID.getStatus(), AWAITING_SIGNATURE.getStatus(), null, SYSTEM.getCode(), "微信支付已核实");
    }

    /** 履约方向来自显式状态规则，状态 5 另需实际还车和两次稽核。 */
    @Override
    public void advance(long tenant, long orderId, int before, long staff, String reason) {
        int next = RentalOrderStatusEnum.fulfillmentTarget(before).getStatus();
        int version = lockVersion(tenant, orderId, before);
        require(mapper.advance(tenant, orderId, before, next, version) == 1, "订单已变更或还车证据不足");
        record(tenant, orderId, before, next, staff, STAFF.getCode(), reason);
    }

    /** 对应结算版本已确认后完成订单。 */
    @Override
    public void complete(long tenant, long orderId, Long customer, boolean additional) {
        int version = lockVersion(tenant, orderId, AWAITING_SETTLEMENT.getStatus());
        require(mapper.completeOrder(tenant, orderId, version) == 1, "结算记录已变更");
        record(tenant, orderId, AWAITING_SETTLEMENT.getStatus(), COMPLETED.getStatus(), additional ? null : customer,
                additional ? SYSTEM.getCode() : CUSTOMER.getCode(),
                additional ? "结算补退已核实" : "本人已确认结算");
    }

    /** 仅登记已校验的履约异常，保留原状态。 */
    @Override
    public void incident(long tenant, long orderId, long staff) {
        checkTenant(tenant);
        var current = mapper.lockState(tenant, orderId);
        require(current != null && current.status() >= AWAITING_PICKUP.getStatus()
                && current.status() <= AWAITING_SETTLEMENT.getStatus(), "订单不可登记异常");
        int status = current.status();
        require(mapper.markException(tenant, orderId, status, current.version()) == 1, "订单状态已变化");
        record(tenant, orderId, status, status, staff, STAFF.getCode(), "登记履约异常");
    }

    /** 全部异常结案后清除订单异常标记，不改变当前履约环节。 */
    @Override
    public void clearException(long tenant, long orderId, long staff) {
        checkTenant(tenant);
        var current = mapper.lockState(tenant, orderId);
        if (current == null) {
            return;
        }
        int status = current.status();
        if (mapper.clearException(tenant, orderId, status, current.version()) == 1) {
            record(tenant, orderId, status, status, staff, STAFF.getCode(), "履约异常已全部闭环");
        }
    }

    /** 串行化渠道到账和释放库存的订单指令。 */
    @Override
    public int lockStatus(long tenant, long orderId) {
        checkTenant(tenant);
        var state = mapper.lockState(tenant, orderId);
        require(state != null, "订单不存在");
        return state.status();
    }

    /** 付款已核实但无占用时保留原状态并标记异常，退款由资金域复核。 */
    @Override
    public void latePayment(long tenant, long orderId, int status) {
        require(status == UNPAID.getStatus() || status == CANCELLED.getStatus(), "请先核对收款归属");
        int version = lockVersion(tenant, orderId, status);
        require(mapper.markException(tenant, orderId, status, version) == 1, "收款订单已变化");
        record(tenant, orderId, status, status, null, SYSTEM.getCode(), "库存已释放，迟到支付待原路退款复核");
    }

    /** 变更补差或结算补缴的迟到到账保留原履约状态、标记异常并登记原路退款复核事件。 */
    @Override
    public void lateAuxPayment(long tenant, long orderId, int status) {
        require(status >= UNPAID.getStatus() && status <= CANCELLED.getStatus(), "请先核对收款归属");
        int version = lockVersion(tenant, orderId, status);
        require(mapper.markException(tenant, orderId, status, version) == 1, "收款订单已变化");
        record(tenant, orderId, status, status, null, SYSTEM.getCode(), "迟到补款已登记原路退款复核");
    }

    /** 只调整应付现金押金，原始计价快照不变。付款或取消抢先完成时拒绝更新。 */
    @Override
    public void deductCreditDeposit(long tenant, long orderId, int version, long amount) {
        checkTenant(tenant);
        require(amount > 0 && mapper.deductCreditDeposit(tenant, orderId, version, amount) == 1, "订单押金或版本已变化");
        record(tenant, orderId, UNPAID.getStatus(), UNPAID.getStatus(), null, SYSTEM.getCode(), "信用免押冻结已确认");
    }
}
