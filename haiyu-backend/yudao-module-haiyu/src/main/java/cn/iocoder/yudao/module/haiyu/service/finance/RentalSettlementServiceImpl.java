package cn.iocoder.yudao.module.haiyu.service.finance;

import cn.iocoder.yudao.framework.common.util.json.JsonUtils;
import cn.iocoder.yudao.module.haiyu.api.customer.CustomerAccessApi;
import cn.iocoder.yudao.module.haiyu.api.finance.OrderRefundAllocationApi;
import cn.iocoder.yudao.module.haiyu.api.finance.RentalSettlementApi;
import cn.iocoder.yudao.module.haiyu.api.finance.SettlementPostingApi;
import cn.iocoder.yudao.module.haiyu.api.fulfillment.ContractDispatchApi;
import cn.iocoder.yudao.module.haiyu.api.rental.RentalOrderQueryApi.Locked;
import cn.iocoder.yudao.module.haiyu.api.rental.RentalOrderQueryApi;
import cn.iocoder.yudao.module.haiyu.dal.mysql.finance.RentalSettlementMapper.Current;
import cn.iocoder.yudao.module.haiyu.dal.mysql.finance.RentalSettlementMapper;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Isolation;
import org.springframework.transaction.annotation.Transactional;

import java.math.BigDecimal;
import java.math.RoundingMode;
import java.util.Comparator;
import java.util.UUID;

import static cn.iocoder.yudao.framework.common.exception.util.ServiceExceptionUtil.exception;
import static cn.iocoder.yudao.module.haiyu.enums.ErrorCodeConstants.SETTLEMENT_RATE_MISSING;
import static cn.iocoder.yudao.module.haiyu.enums.finance.SettlementStatusEnum.DIFFERENCE;
import static cn.iocoder.yudao.module.haiyu.enums.finance.SettlementStatusEnum.PENDING;
import static cn.iocoder.yudao.module.haiyu.enums.finance.SettlementStatusEnum.SETTLED;
import static cn.iocoder.yudao.module.haiyu.enums.rental.RentalOrderStatusEnum.AWAITING_SETTLEMENT;
import static cn.iocoder.yudao.module.haiyu.enums.rental.RentalOrderStatusEnum.RETURN_REVIEW;
import static cn.iocoder.yudao.module.haiyu.service.finance.FinanceValidation.require;

/** 汇总还车证据、费用、押金及争议处理情况。 */
@Service
@RequiredArgsConstructor
@Transactional(isolation = Isolation.READ_COMMITTED, rollbackFor = Exception.class)
public class RentalSettlementServiceImpl implements RentalSettlementApi {

    private final SettlementPostingApi posting;
    private final OrderRefundAllocationApi allocation;
    private final RentalSettlementMapper mapper;
    private final CustomerAccessApi access;
    private final RentalOrderQueryApi orders;
    private final ContractDispatchApi dispatch;

    private static final int AUDITED = 2;
    private static final int REJECTED = 3;
    private static final int PICKUP = 1;
    private static final int RETURN = 2;
    private static final int FAILED_ACTION = 4;

    private record Rate(Long configId, Long version, Long hourly, Long cap, Long energy, Long includedKm, Long excessKm) {
    }

    /** 由订单域只读校验本人或员工授权订单，保留退回的历史交接记录，避免查询持有主单行锁。 */
    @Override
    @Transactional(readOnly = true)
    public Summary summary(String number, Long storeId) {
        var order = orders.find(storeId, number);
        long tenant = order.tenant();
        long id = order.id();
        var current = mapper.selectCurrent(tenant, id, order.store());
        return new Summary(mapper.selectEvidence(tenant, id), mapper.selectDeposits(tenant, id),
                mapper.selectCharges(tenant, id), current == null ? null : snapshot(current),
                current == null ? 0 : current.status(), mapper.selectRefunds(tenant, id));
    }

    /** 历史主单缺少对应版本时不得推断为首次结算。 */
    private Amount snapshot(Current current) {
        require(current.id() != null && current.snapshot() != null, "历史结算版本缺失，请核对");
        var amount = JsonUtils.parseObject(current.snapshot(), Amount.class);
        require(amount != null && amount.revision() == current.revision() && amount.rent() == current.rent()
                && amount.paid() == current.paid() && amount.due() == current.due()
                && amount.difference() == current.difference(), "结算快照与分项不符");
        return amount;
    }

    /** 订单锁内按有效取还车证据重算，旧版只读，版本冲突时整单回滚。 */
    @Override
    public Amount calculate(Calculation form) {
        var order = orders.lock(form.storeId(), form.number());
        long tenant = order.tenant();
        long actor = access.requireStaff(order.store()).id();
        require(order.status() == RETURN_REVIEW.getStatus() || order.status() == AWAITING_SETTLEMENT.getStatus(),
                "还车后才可生成结算");
        var before = mapper.selectCurrent(tenant, order.id(), order.store());
        require(before == null || before.status() == PENDING.getStatus(), "已确认账单不可变更");
        int revision = before == null ? 1 : Math.incrementExact(snapshot(before).revision());
        require(mapper.countOpen(tenant, order.id()) == 0, "请先处理未结案异常");
        Rate rate = rates(order, before);
        var result = calculateAmount(order, revision, rate);
        int changed = before == null
                ? mapper.insertBill(tenant, UUID.randomUUID().toString(), order.id(), order.store())
                : mapper.advanceRevision(tenant, order.id(), revision);
        require(changed == 1 && mapper.insertRevision(tenant, order.id(), order.revision(), result,
                Math.subtractExact(result.due(), result.rent()), JsonUtils.toJsonString(result),
                JsonUtils.toJsonString(rate)) == 1, "结算版本冲突");
        if (order.status() == RETURN_REVIEW.getStatus()) {
            dispatch.advance(tenant, order.id(), order.status(), actor, "还车费用已核算");
        }
        return result;
    }

    /** 只计已入账租赁和增值服务，押金分账，未决扣款与争议阻止结清。 */
    private long netPaid(Locked order, long overdue) {
        long tenant = order.tenant();
        long id = order.id();
        require(mapper.unresolved(tenant, id, order.store()) == 0, "请核对收款分项和未决退款");
        require(mapper.countPending(tenant, id) == 0, "请先处理押金扣款或申诉");
        long paid = Math.subtractExact(mapper.selectPaid(tenant, id), mapper.selectReturned(tenant, id));
        require(paid >= 0, "退款明细与实收不符");
        long offset = mapper.overdueOffset(tenant, id);
        require(offset == 0 || offset == overdue, "逾期抵扣金额与核定费用不符");
        return Math.addExact(paid, offset);
    }

    /** 首次结算固化配置主键、版本和费率。无原始费率的历史单仅允许查询和核对，禁止套用现价。 */
    private Rate rates(Locked order, Current before) {
        if (before != null && !JsonUtils.parseTree(before.snapshot()).hasNonNull("returnRate")) {
            throw exception(SETTLEMENT_RATE_MISSING);
        }
        Rate rate = before == null
                ? JsonUtils.parseObject(mapper.selectRates(order.tenant(), order.store()), Rate.class)
                : JsonUtils.parseObject(before.snapshot(), "returnRate", Rate.class);
        require(rate != null && rate.configId() != null && rate.version() != null,
                "缺少还车费率或历史费率版本，请核对");
        require(rate.hourly() != null && rate.hourly() >= 0 && rate.cap() != null && rate.cap() >= 0
                && rate.energy() != null && rate.energy() >= 0 && rate.includedKm() != null && rate.includedKm() >= 0
                && rate.excessKm() != null && rate.excessKm() >= 0, "还车费率无效");
        return rate;
    }

    /** 逾期按小时向上取整后封顶，超里程费用四舍五入至分。 */
    private Amount calculateAmount(Locked order, int rev, Rate rate) {
        long tenant = order.tenant();
        var current = mapper.selectEvidence(tenant, order.id()).stream().filter(e -> e.status() != REJECTED)
                .sorted(Comparator.comparingInt(Evidence::type)).toList();
        require(current.size() == 2 && current.get(0).type() == PICKUP && current.get(1).type() == RETURN
                && current.stream().allMatch(e -> e.status() == AUDITED), "请先完成两次交接稽核");
        Integer hours = mapper.selectHours(tenant, order.id());
        require(hours != null, "历史订单缺少实际还车时间，请先核对还车凭证");
        var start = current.get(0);
        var end = current.get(1);
        BigDecimal km = new BigDecimal(end.mileage()).subtract(new BigDecimal(start.mileage()));
        require(km.signum() >= 0, "还车里程异常");
        int lost = Math.max(0, start.energy() - end.energy());
        long overdue = Math.min(rate.cap(), Math.multiplyExact(hours, rate.hourly()));
        long energy = Math.multiplyExact(lost, rate.energy());
        long mileage = km.subtract(BigDecimal.valueOf(rate.includedKm())).max(BigDecimal.ZERO)
                .multiply(BigDecimal.valueOf(rate.excessKm())).setScale(0, RoundingMode.HALF_UP).longValueExact();
        long damage = mapper.selectDamage(tenant, order.id());
        long paid = netPaid(order, overdue);
        long extra = Math.addExact(Math.addExact(overdue, energy), Math.addExact(mileage, damage));
        long due = Math.addExact(order.payable(), extra);
        return new Amount(rev, order.payable(), overdue, energy, mileage, damage, paid, due,
                Math.subtractExact(due, paid), hours, lost, km);
    }

    /** 仅确认匹配订单版本和实收的快照，负差额发起原路退款，正差额等待补缴。 */
    @Override
    public void confirm(Confirmation form) {
        var order = orders.lock(null, form.number());
        long tenant = order.tenant();
        var current = mapper.selectCurrent(tenant, order.id(), order.store());
        require(order.status() == AWAITING_SETTLEMENT.getStatus() && current != null
                && current.status() == PENDING.getStatus(), "请刷新结算版本");
        Amount amount = snapshot(current);
        require(amount.rent() == order.payable() && current.orderRevision() == order.revision() && amount.revision() == form.revision()
                && amount.paid() == netPaid(order, amount.overdue()) && amount.damage() == mapper.selectDamage(tenant, order.id())
                && mapper.countOpen(tenant, order.id()) == 0, "请刷新结算版本");
        boolean clear = amount.difference() == 0;
        int status = clear ? SETTLED.getStatus() : DIFFERENCE.getStatus();
        require(mapper.confirm(tenant, order.id(), form.revision(), status, clear) == 1, "已确认");
        if (clear) {
            posting.complete(tenant, order.id());
        } else if (amount.difference() < 0) {
            allocation.request(order, null, current.id(), null, Math.negateExact(amount.difference()), 0);
        }
    }

    /** 按客户归属和扣费记录登记争议。 */
    @Override
    public void dispute(Dispute form) {
        var order = orders.lock(null, form.number());
        require(mapper.selectCharges(order.tenant(), order.id()).stream().anyMatch(c -> c.id() == form.actionId()
                && !c.disputed() && c.status() != FAILED_ACTION), "无法重复申诉或扣款不存在");
        require(mapper.dispute(order.tenant(), form.actionId(), order.customer(), form.reason()) == 1, "申诉登记失败");
    }
}
