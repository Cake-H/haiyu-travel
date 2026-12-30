package cn.iocoder.yudao.module.haiyu.service.rental;

import cn.iocoder.yudao.framework.common.util.json.JsonUtils;
import cn.iocoder.yudao.framework.tenant.core.context.TenantContextHolder;
import cn.iocoder.yudao.module.haiyu.api.customer.CustomerAccessApi;
import cn.iocoder.yudao.module.haiyu.api.finance.OrderRefundAllocationApi;
import cn.iocoder.yudao.module.haiyu.api.fulfillment.ContractDispatchApi;
import cn.iocoder.yudao.module.haiyu.api.fulfillment.ContractSigningApi;
import cn.iocoder.yudao.module.haiyu.api.fulfillment.DeliveryFeeApi;
import cn.iocoder.yudao.module.haiyu.api.rental.RentalChangeApi;
import cn.iocoder.yudao.module.haiyu.api.rental.RentalOfferApi;
import cn.iocoder.yudao.module.haiyu.api.rental.RentalOrderQueryApi;
import cn.iocoder.yudao.module.haiyu.api.rental.RentalReservationApi;
import cn.iocoder.yudao.module.haiyu.api.rental.dto.RentalForms;
import cn.iocoder.yudao.module.haiyu.convert.rental.RentalStoreConvert;
import cn.iocoder.yudao.module.haiyu.dal.mysql.rental.RentalChangeMapper;
import cn.iocoder.yudao.module.haiyu.enums.rental.RentalChangeTypeEnum;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.time.LocalDateTime;
import java.time.ZoneId;
import java.util.List;
import java.util.UUID;

import static cn.iocoder.yudao.module.haiyu.enums.rental.RentalChangeStatusEnum.*;
import static cn.iocoder.yudao.module.haiyu.enums.rental.RentalOrderActorEnum.*;
import static cn.iocoder.yudao.module.haiyu.enums.rental.RentalOrderStatusEnum.*;
import static cn.iocoder.yudao.module.haiyu.service.rental.RentalCatalog.require;

/** 处理订单变更试算、申请与后续生效。 */
@Service
@RequiredArgsConstructor
@Transactional(rollbackFor = Exception.class)
public class RentalChangeServiceImpl implements RentalChangeApi {

    private static final int STORE_PICKUP = 1;
    private static final int HOME_DELIVERY = 2;
    private static final int RETURN_TASK = 3;
    private static final int BASIS_POINTS = 10000;
    private static final int FIRST_EXTRA_LINE = 1000;
    private static final int CHANGE_HOLD_MINUTES = 60;

    private final RentalStockService stockService;
    private final RentalOrderStateService stateService;
    private final RentalChangeMapper mapper;
    private final CustomerAccessApi access;
    private final RentalOrderQueryApi orders;
    private final RentalOfferApi catalog;
    private final RentalReservationApi reservations;
    private final DeliveryFeeApi delivery;
    private final RentalPricing pricing;
    private final RentalBookingService booking;
    private final OrderRefundAllocationApi allocation;
    private final ContractSigningApi contracts;
    private final ContractDispatchApi dispatch;

    private record Source(long member, RentalForms.Quote quote, byte[] address, long quoteId,
                          List<RentalReservationApi.Option> options) {}
    private record Tier(long hours, int basisPoints) {}

    /** 核对订单访问权限后只读返回历史版本和补款进度。 */
    @Override
    @Transactional(readOnly = true)
    public List<Result> history(String number, Long storeId) {
        return orders.history(storeId, number).stream()
                .map(row -> new Result(row.revision(), row.total(), row.difference(), row.penalty(), row.status(),
                        row.action(), row.paid(), row.changeNo(), row.agreement()))
                .toList();
    }

    /** 仅只读试算租期调整、取消费用与差额，不持有订单排他行锁。 */
    @Override
    @Transactional(readOnly = true)
    public Result preview(Proposal form) {
        return change(form, false);
    }

    /** 校验订单版本后登记变更申请。 */
    @Override
    public Result submit(Proposal form) {
        require(form.reason() != null && !form.reason().isBlank(), "请填写变更原因");
        return change(form, true);
    }

    /** 试算与正式提交共用费用规则，试算走只读查询，只有提交才加锁并进入变更写入流程。 */
    private Result change(Proposal form, boolean submit) {
        var o = submit ? orders.lock(form.storeId(), form.number()) : orders.find(form.storeId(), form.number());
        long tenant = o.tenant();
        Long actor = dispatcher(form, o);
        require(o.status() <= RENTING.getStatus() && mapper.selectPending(tenant, o.id()).isEmpty(), "当前状态不可变更或存在未完成的变更");
        Source original = source(o);
        var type = RentalChangeTypeEnum.fromAction(form.action());
        if (type == RentalChangeTypeEnum.CANCEL) {
            return cancel(form, o, original, actor, submit);
        }
        var old = original.quote();
        var store = catalog.active(o.store());
        ZoneId zone = ZoneId.of(store.zone());
        var period = resolvePeriod(form, o, original, type, store, zone);
        var point = period.destination();
        var end = period.end();
        long target = targetVehicle(form, o, type, actor, old.modelId(), submit);
        var req = new RentalForms.Request(o.store(), target, original.member(), period.start(), end, old.couponId());
        var quote = pricing.calculate(RentalStoreConvert.toStore(store, tenant), req, submit, o.id(), old);
        require(type != RentalChangeTypeEnum.SWAP || quote.modelId() == old.modelId(), "请选择本店同车型车辆");
        require(old.deposit() == quote.deposit() && old.violation() == quote.violation(), "押金标准已调整，请联系门店复核");
        require(mapper.selectExpiredCredit(tenant, o.id(), RentalPricing.utc(end, zone)).isEmpty(), "免押授权未覆盖新租期");
        reservations.validateDates(tenant, o.customer(), quote);
        var rule = type == RentalChangeTypeEnum.ADDRESS || old.delivery() == null
                ? delivery.match(tenant, store, point) : old.delivery();
        quote = quote.withDelivery(rule);
        long fee = rule == null ? 0 : rule.amount(quote.payable());
        var extras = reservations.extras(original.options(), quote.days().size());
        long charges = extras.stream().mapToLong(RentalForms.Extra::amount).reduce(fee, Math::addExact);
        long total = Math.addExact(quote.payable(), charges);
        long diff = total - o.payable();
        boolean direct = o.status() == UNPAID.getStatus() && mapper.selectPayments(tenant, o.id()).isEmpty();
        require(o.status() != UNPAID.getStatus() || direct, "付款处理中，请先核对支付结果");
        var result = new Result(o.revision(), total, diff, 0,
                direct ? EFFECTIVE.getStatus() : PENDING_CONFIRMATION.getStatus(), form.action());

        // 试算到此返回，不写入正式变更记录。
        if (!submit) {
            return result;
        }
        long id = pricing.saveQuote(RentalStoreConvert.toStore(store, tenant), req, quote, o.customer(), charges).quoteId();
        int revision = save(form, o, result, type, actor, id);
        require(mapper.insertRevision(quote.vehicleId(), revision, id, actor, delivery.seal(tenant, id, point),
                JsonUtils.toJsonString(result), tenant, o.id(), o.revision()) == 1, "订单费用版本已变化");
        booking.addLines(tenant, o.id(), quote, fee, revision);
        int line = FIRST_EXTRA_LINE;
        for (var extra : extras) {
            require(mapper.insertExtra(tenant, o.id(), revision, ++line, extra.id(), extra.amount(), extra.name()) == 1, "写入变更附加费用失败");
        }
        if (direct) {
            int nextStatus = apply(o, quote, total, point != null, zone, revision);
            stateService.record(tenant, o.id(), UNPAID.getStatus(), nextStatus,
                    actor == null ? o.customer() : actor, actor == null ? CUSTOMER.getCode() : STAFF.getCode(),
                    nextStatus == AWAITING_SIGNATURE.getStatus() ? "未付款订单变更后应收归零，进入待签约" : "未付款订单变更");
        }
        return result;
    }

    private record Period(LocalDateTime start, LocalDateTime end, DeliveryFeeApi.Destination destination) {
    }

    /** 沿用原报价的本地时区口径，租中变更只校验还车营业时段。 */
    private Period resolvePeriod(Proposal form, RentalOrderQueryApi.Locked order, Source original,
                                 RentalChangeTypeEnum type, RentalOfferApi.Store store, ZoneId zone) {
        var old = original.quote();
        boolean active = order.status() == RENTING.getStatus();
        require(active == type.requiresRental(), "请根据履约进度选择变更方式");
        var start = type == RentalChangeTypeEnum.DATES ? form.start() : old.start();
        var end = type == RentalChangeTypeEnum.ADDRESS || type == RentalChangeTypeEnum.SWAP ? old.end() : form.end();
        require(start != null && end != null && end.isAfter(LocalDateTime.now(zone)) && end.isAfter(start)
                && (type != RentalChangeTypeEnum.EXTEND || end.isAfter(old.end()))
                && (type != RentalChangeTypeEnum.EARLY || end.isBefore(old.end())), "变更时段不正确");
        var point = type == RentalChangeTypeEnum.ADDRESS ? form.destination()
                : delivery.open(order.tenant(), original.quoteId(), original.address());
        if (active) {
            catalog.checkHours(order.store(), end, RETURN_TASK);
        } else {
            catalog.validateTime(store, start, end, point != null);
        }
        return new Period(start, end, point);
    }

    /** 员工办理变更时需具备订单归属门店的调度权限。 */
    private Long dispatcher(Proposal form, RentalOrderQueryApi.Locked order) {
        if (form.storeId() == null) {
            return null;
        }
        var staff = access.requireStaff(order.store());
        require(staff.dispatcher(), "请由调度员办理变更");
        return staff.id();
    }

    /** 从当前生效修订读取历史费用、配送及服务项目。 */
    private Source source(RentalOrderQueryApi.Locked order) {
        var versions = mapper.selectSource(order.tenant(), order.id(), order.revision(), order.customer());
        require(versions.size() == 1, "原始费用版本缺失，请联系门店");
        var row = versions.get(0);
        return new Source(row.member(), JsonUtils.parseObject(row.snapshot(), RentalForms.Quote.class),
                row.address(), row.quote(), JsonUtils.parseArray(row.options(), RentalReservationApi.Option.class));
    }

    /** 已收款取消要先审批和补退，未收款取消直接释放预留。 */
    private Result cancel(Proposal form, RentalOrderQueryApi.Locked order, Source original, Long actor, boolean submit) {
        require(order.status() < RENTING.getStatus(), "已取车请办理提前还车");
        boolean unpaid = order.status() == UNPAID.getStatus();
        long penalty = unpaid ? 0 : penalty(order, original.quote().cancellation());
        var result = new Result(order.revision(), penalty, penalty - order.payable(), penalty,
                unpaid ? EFFECTIVE.getStatus() : PENDING_CONFIRMATION.getStatus(), form.action());
        if (submit) {
            save(form, order, result, RentalChangeTypeEnum.CANCEL, actor, null);
            if (unpaid) {
                booking.close(order.tenant(), order.store(), order.id(), actor == null ? order.customer() : actor,
                        actor == null ? CUSTOMER.getCode() : STAFF.getCode(), form.reason());
            }
        }
        return result;
    }

    /** 试算不持有换车锁，提交时按车辆主键升序加锁。 */
    private long targetVehicle(Proposal form, RentalOrderQueryApi.Locked order, RentalChangeTypeEnum type,
                               Long actor, long model, boolean submit) {
        if (type != RentalChangeTypeEnum.SWAP) {
            return order.vehicle();
        }
        require(actor != null && form.vehicleId() != null && form.vehicleId() != order.vehicle(),
                "请由本店调度员选择替换车辆");
        if (submit) {
            lockSwap(order, form.vehicleId(), model);
        }
        return form.vehicleId();
    }

    /** 应用获批变更并同步订单版本和库存占用（按正序合锁防止死锁，应收与押金归零时推进至待签约）。 */
    private int apply(RentalOrderQueryApi.Locked o, RentalForms.Quote quote, long total, boolean home, ZoneId zone, int revision) {
        int version = stateService.lockVersion(o.tenant(), o.id(), UNPAID.getStatus());
        var dates = RentalPricing.occupied(quote.start(), quote.end());
        stockService.lockForChange(o.tenant(), o.id(), o.store(), quote.modelId(), quote.vehicleId(), dates);
        stockService.release(o.tenant(), o.id(), true);
        int nextStatus = total == 0 && o.deposit() == 0 ? AWAITING_SIGNATURE.getStatus() : UNPAID.getStatus();
        require(mapper.updateUnpaid(quote.vehicleId(), RentalPricing.utc(quote.start(), zone), RentalPricing.utc(quote.end(), zone), home ? HOME_DELIVERY : STORE_PICKUP,
                revision, total, nextStatus, o.tenant(), o.id(), o.revision(), version) == 1, "订单已过期");
        stockService.reserve(o.tenant(), o.id(), dates);
        return nextStatus;
    }

    /** 审批已支付变更通过时立即预占增量日期/换车目标库存，避免付款与签约期间被抢订致资金卡死。 */
    @Override
    public void holdTargetStock(long tenant, long changeId) {
        require(!TenantContextHolder.isIgnore() && TenantContextHolder.getRequiredTenantId() == tenant, "变更租户不符");
        var items = mapper.lockPending(tenant, changeId).stream()
                .map(row -> new Pending(new RentalOrderQueryApi.Locked(tenant, row.id(), row.customer(),
                row.store(), row.vehicle(), row.status(), row.revision(), row.payable(), row.deposit(), row.quote()),
                RentalChangeTypeEnum.fromCode(row.type()), row.difference(), row.next())).toList();
        if (items.size() != 1) {
            return;
        }
        var item = items.get(0);
        if (item.type() == RentalChangeTypeEnum.CANCEL || item.type() == RentalChangeTypeEnum.ADDRESS
                || item.type() == RentalChangeTypeEnum.EARLY) {
            return;
        }
        var o = item.order();
        var revisions = mapper.selectRevision(tenant, o.id(), item.next(), o.customer(), o.store());
        require(revisions.size() == 1, "缺少已确认的报价版本");
        var q = JsonUtils.parseObject(revisions.get(0).snapshot(), RentalForms.Quote.class);
        if (item.type() == RentalChangeTypeEnum.SWAP) {
            lockSwap(o, q.vehicleId(), q.modelId());
        }
        boolean renting = o.status() == RENTING.getStatus();
        boolean swap = item.type() == RentalChangeTypeEnum.SWAP;
        require(mapper.lockVehicle(tenant, o.store(), q.vehicleId(),
                renting && !swap, true, renting && swap).size() == 1, "车辆不可用");
        stockService.holdChange(tenant, o.id(), o.store(), q.modelId(), q.vehicleId(),
                RentalPricing.occupied(q.start(), q.end()), CHANGE_HOLD_MINUTES);
    }

    /** 仅供后台复核流程调用。账款、解约和补充协议从已核实的记录反查。 */
    @Override
    public void effective(long changeId) {
        long tenant = TenantContextHolder.getRequiredTenantId();
        var items = mapper.lockPending(tenant, changeId).stream()
                .map(row -> new Pending(new RentalOrderQueryApi.Locked(tenant, row.id(), row.customer(),
                row.store(), row.vehicle(), row.status(), row.revision(), row.payable(), row.deposit(), row.quote()),
                RentalChangeTypeEnum.fromCode(row.type()), row.difference(), row.next())).toList();
        require(items.size() == 1, "无待生效变更");
        var pending = items.get(0);
        var order = pending.order();
        long credit = mapper.sumPayments(tenant, order.id(), changeId);
        long debit = mapper.sumRefunds(tenant, order.id(), changeId);
        boolean cancel = pending.type() == RentalChangeTypeEnum.CANCEL;
        require(credit - debit == pending.diff() - (cancel ? order.deposit() : 0), "变更补退尚未结清");
        boolean contract = !mapper.lockContracts(tenant, order.id()).isEmpty();
        if (cancel) {
            require(order.status() < RENTING.getStatus() && !contract && mapper.selectDeposits(tenant, order.id()).isEmpty(), "请先完成解约与退押");
            int version = stateService.lockVersion(tenant, order.id(), order.status());
            require(mapper.cancelPaid(tenant, order.id(), version, order.status(), order.revision()) == 1, "订单已变化");
            stockService.release(tenant, order.id(), false);
            dispatch.cancelTasks(tenant, order.id());
            booking.returnCoupons(tenant, order.id());
        } else {
            require(!contract && order.status() == AWAITING_SIGNATURE.getStatus() || contracts.hasAmendment(changeId), "请先归档变更补充协议");
            applyPaid(pending);
        }
        require(mapper.activate(tenant, changeId) == 1, "变更已被处理");
        stateService.record(tenant, order.id(), order.status(), cancel ? CANCELLED.getStatus() : order.status(),
                null, SYSTEM.getCode(), "复核与补退完成，变更生效");
    }

    private record Pending(RentalOrderQueryApi.Locked order, RentalChangeTypeEnum type, long diff, int next) {}

    /** 变更生效前核对已付差额和合同处理结果，禁止重复套用旧版本。 */
    private void applyPaid(Pending item) {
        var o = item.order();
        long tenant = o.tenant();
        var store = catalog.active(o.store());
        var zone = ZoneId.of(store.zone());
        var revisions = mapper.selectRevision(tenant, o.id(), item.next(), o.customer(), o.store());
        require(revisions.size() == 1, "缺少已确认的报价版本");
        var q = JsonUtils.parseObject(revisions.get(0).snapshot(), RentalForms.Quote.class);
        boolean home = revisions.get(0).home();
        require((item.type() == RentalChangeTypeEnum.SWAP || q.vehicleId() == o.vehicle()) && q.end().isAfter(LocalDateTime.now(zone))
                && (o.status() == RENTING.getStatus()) == item.type().requiresRental(), "变更已失效，请复核");
        if (o.status() != RENTING.getStatus()) {
            catalog.validateTime(store, q.start(), q.end(), home);
        }
        reservations.validateDates(tenant, o.customer(), q);
        var dates = RentalPricing.occupied(q.start(), q.end());
        if (item.type() == RentalChangeTypeEnum.SWAP) {
            lockSwap(o, q.vehicleId(), q.modelId());
        }
        boolean renting = o.status() == RENTING.getStatus();
        boolean swap = item.type() == RentalChangeTypeEnum.SWAP;
        boolean requireRentable = item.type() != RentalChangeTypeEnum.EARLY && item.type() != RentalChangeTypeEnum.ADDRESS;
        require(mapper.lockVehicle(tenant, o.store(), q.vehicleId(),
                renting && !swap, requireRentable, renting && swap).size() == 1, "车辆不可用");
        stockService.lockForChange(tenant, o.id(), o.store(), q.modelId(), q.vehicleId(), dates);
        stockService.releaseChangeHold(tenant, o.id());
        stockService.release(tenant, o.id(), false);
        LocalDateTime start = RentalPricing.utc(q.start(), zone);
        LocalDateTime end = RentalPricing.utc(q.end(), zone);
        int version = stateService.lockVersion(tenant, o.id(), o.status());
        require(mapper.updatePaid(q.vehicleId(), start, end, home ? HOME_DELIVERY : STORE_PICKUP, item.next(), Math.addExact(o.payable(), item.diff()),
                tenant, o.id(), version, o.status(), o.revision()) == 1, "订单版本已变化");
        stockService.reserve(tenant, o.id(), dates);
        dispatch.reschedule(tenant, o.id(), q.vehicleId(), start, end, home ? HOME_DELIVERY : STORE_PICKUP);
    }

    /** 按照距取车时间匹配取消费率和应扣金额。 */
    private long penalty(RentalOrderQueryApi.Locked o, RentalForms.CancellationRule snapshot) {
        var rules = snapshot == null ? mapper.selectTiers(o.tenant(), o.store()) : List.of(snapshot.tiers());
        require(!rules.isEmpty(), "门店尚未配置阶梯取消规则");
        long hours = mapper.selectHours(o.tenant(), o.id());
        var chosen = JsonUtils.parseArray(rules.get(0), Tier.class).stream()
                .filter(t -> t.hours() <= Math.max(hours, 0)).max(java.util.Comparator.comparingLong(Tier::hours));
        require(chosen.isPresent() && chosen.get().basisPoints() >= 0 && chosen.get().basisPoints() <= BASIS_POINTS,
                "取消规则未覆盖当前时段");
        return Math.addExact(Math.multiplyExact(o.payable(), chosen.get().basisPoints()), BASIS_POINTS / 2L) / BASIS_POINTS;
    }

    /** 保存变更前后的报价关联与审核所需快照。 */
    private int save(Proposal form, RentalOrderQueryApi.Locked o, Result result, RentalChangeTypeEnum type, Long actor, Long quote) {
        require(java.util.Objects.equals(form.revision(), result.revision())
                && java.util.Objects.equals(form.difference(), result.difference()), "费用或版本变化，请重新试算");
        int next = mapper.nextRevision(o.revision(), o.tenant(), o.id());
        var changeKey = new RentalChangeMapper.GeneratedKey();
        require(mapper.insertChange(o.tenant(), UUID.randomUUID().toString(), o.id(), o.revision(), next, quote, type.getCode(),
                result.difference(), result.penalty(), JsonUtils.toJsonString(result), actor, form.reason(),
                result.status(), changeKey) == 1, "变更申请未登记");
        if (o.status() != UNPAID.getStatus() && (type == RentalChangeTypeEnum.CANCEL || result.difference() < 0)) {
            long change = changeKey.getId();
            allocation.request(o, change, null, actor, Math.negateExact(result.difference()),
                    type == RentalChangeTypeEnum.CANCEL ? o.deposit() : 0L);
        }
        return next;
    }

    /** 仅允许关闭没有外部资金动作的申请，原版本、报价和已作废的保留记录均保留。 */
    @Override
    public void decline(long tenant, long id, int expected) {
        require(!TenantContextHolder.isIgnore() && TenantContextHolder.getRequiredTenantId() == tenant, "变更租户不符");
        require(expected == PENDING_CONFIRMATION.getStatus() || expected == APPROVED.getStatus(), "当前变更无法驳回");
        Long orderId = mapper.selectOrderId(tenant, id);
        require(mapper.declineChange(tenant, id, expected) == 1, "存在在途资金或变更状态已更新");
        if (orderId != null && expected == APPROVED.getStatus()) {
            stockService.releaseChangeHold(tenant, orderId);
        }
        allocation.cancelChangeRefunds(tenant, id);
    }

    /** 订单本人或原申请调度员撤回，沿用拒绝流程释放尚未出款的额度。 */
    @Override
    public void withdraw(Withdrawal form) {
        var order = orders.lock(form.storeId(), form.number());
        Long actor = null;
        if (form.storeId() != null) {
            var staff = access.requireStaff(form.storeId());
            require(staff.dispatcher(), "请由原调度员撤回");
            actor = staff.id();
        }
        var row = mapper.lockWithdrawal(order.tenant(), order.id(), form.changeNo(), actor);
        require(row != null, "变更不存在或无权撤回");
        if (row.status() == DECLINED.getStatus()) {
            return;
        }
        require(row.status() == PENDING_CONFIRMATION.getStatus(), "仅待确认的变更可撤回");
        decline(order.tenant(), row.id(), PENDING_CONFIRMATION.getStatus());
    }

    /** 同店同车型换车先按主键锁两辆车，再锁日历。原车释放与新车占用必须同时成功。 */
    private void lockSwap(RentalOrderQueryApi.Locked order, long target, long model) {
        require(mapper.lockSwapVehicles(order.tenant(), order.store(), order.vehicle(), target, model).size() == 2,
                "替换车辆不属于本店同一车型");
    }
}
