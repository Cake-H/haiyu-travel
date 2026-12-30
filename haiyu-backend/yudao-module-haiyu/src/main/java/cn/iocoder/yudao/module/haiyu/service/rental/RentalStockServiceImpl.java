package cn.iocoder.yudao.module.haiyu.service.rental;

import cn.iocoder.yudao.framework.common.util.json.JsonUtils;
import cn.iocoder.yudao.module.haiyu.api.rental.dto.RentalForms;
import cn.iocoder.yudao.module.haiyu.dal.mysql.rental.RentalStockMapper;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Propagation;
import org.springframework.transaction.annotation.Transactional;

import java.time.LocalDate;
import java.time.ZoneId;
import java.util.List;
import java.util.Map;
import java.util.function.Function;
import java.util.stream.Collectors;

import static cn.iocoder.yudao.module.haiyu.service.rental.RentalCatalog.require;

/** 车辆与日期唯一键保证逐日唯一，更新条件同时检查租户、占用人和原状态。 */
@Service
@RequiredArgsConstructor
public class RentalStockServiceImpl implements RentalStockService {

    private static final int FREE = 1;
    private static final int HELD = 2;
    private static final int BOOKED = 3;

    private final RentalStockMapper mapper;

    /** 只允许变更保留同一订单已占用的日期，缺日、维修和他单一律拒绝。 */
    @Override
    public void check(long tenant, long store, long model, long vehicle, List<LocalDate> dates, Long ownOrder, boolean lock) {
        var rows = mapper.selectRange(tenant, store, model, vehicle, dates.get(0), dates.get(dates.size() - 1), lock);
        validateSlots(dates, rows, ownOrder);
    }

    /** 按 (vehicle_id ASC, stock_date ASC) 统一加锁旧区间与目标区间，消除向前/向后改期并发 AB-BA 死锁。 */
    @Override
    @Transactional(propagation = Propagation.MANDATORY, rollbackFor = Exception.class)
    public void lockForChange(long tenant, long orderId, long targetStore, long targetModel,
                              long targetVehicle, List<LocalDate> targetDates) {
        var allocation = mapper.currentSnapshot(tenant, orderId);
        require(allocation != null, "缺少订单当前报价");
        var oldQuote = JsonUtils.parseObject(allocation.snapshot(), RentalForms.Quote.class);
        var oldDates = RentalPricing.occupied(oldQuote.start(), oldQuote.end());
        LocalDate targetStart = targetDates.get(0);
        LocalDate targetEnd = targetDates.get(targetDates.size() - 1);
        LocalDate oldStart = oldDates.get(0);
        LocalDate oldEnd = oldDates.get(oldDates.size() - 1);

        if (allocation.vehicle() == targetVehicle) {
            LocalDate minStart = oldStart.isBefore(targetStart) ? oldStart : targetStart;
            LocalDate maxEnd = oldEnd.isAfter(targetEnd) ? oldEnd : targetEnd;
            var locked = mapper.selectRange(tenant, targetStore, targetModel, targetVehicle, minStart, maxEnd, true);
            Map<LocalDate, RentalStockMapper.Slot> byDate = locked.stream()
                    .collect(Collectors.toMap(RentalStockMapper.Slot::date, Function.identity()));
            List<RentalStockMapper.Slot> targetSlots = targetDates.stream().map(byDate::get)
                    .filter(java.util.Objects::nonNull).toList();
            validateSlots(targetDates, targetSlots, orderId);
            return;
        }

        if (allocation.vehicle() < targetVehicle) {
            mapper.selectRange(tenant, allocation.store(), allocation.model(), allocation.vehicle(), oldStart, oldEnd, true);
            var targetSlots = mapper.selectRange(tenant, targetStore, targetModel, targetVehicle, targetStart, targetEnd, true);
            validateSlots(targetDates, targetSlots, orderId);
        } else {
            var targetSlots = mapper.selectRange(tenant, targetStore, targetModel, targetVehicle, targetStart, targetEnd, true);
            validateSlots(targetDates, targetSlots, orderId);
            mapper.selectRange(tenant, allocation.store(), allocation.model(), allocation.vehicle(), oldStart, oldEnd, true);
        }
    }

    /** 审批已支付变更时按正序锁并预占增量目标日期，防止审批至付款/签约生效窗口被抢订。 */
    @Override
    @Transactional(propagation = Propagation.MANDATORY, rollbackFor = Exception.class)
    public void holdChange(long tenant, long orderId, long targetStore, long targetModel,
                           long targetVehicle, List<LocalDate> targetDates, int holdMinutes) {
        lockForChange(tenant, orderId, targetStore, targetModel, targetVehicle, targetDates);
        var rows = mapper.selectRange(tenant, targetStore, targetModel, targetVehicle,
                targetDates.get(0), targetDates.get(targetDates.size() - 1), true);
        long freeCount = rows.stream().filter(slot -> slot.status() == FREE).count();
        if (freeCount > 0) {
            int held = mapper.holdFreeDates(tenant, targetStore, targetModel, targetVehicle, orderId,
                    targetDates.get(0), targetDates.get(targetDates.size() - 1), holdMinutes);
            require(held == freeCount, "目标租期已被其他订单占用");
        }
    }

    /** 仅释放变更审批阶段预占的 HELD(2) 日期，不动已确认的 BOOKED(3) 日期。 */
    @Override
    @Transactional(propagation = Propagation.MANDATORY, rollbackFor = Exception.class)
    public void releaseChangeHold(long tenant, long orderId) {
        mapper.release(tenant, orderId, HELD);
    }

    /** 持有目标区间锁时条件占用，任一天失败回滚整个订单。 */
    @Override
    @Transactional(propagation = Propagation.MANDATORY, rollbackFor = Exception.class)
    public void reserve(long tenant, long orderId, List<LocalDate> dates) {
        require(mapper.reserve(tenant, orderId, dates.get(0), dates.get(dates.size() - 1)) == dates.size(), "锁车失败");
    }

    /** 按当前修订对应的历史报价校验，不能用变更后的新日期释放旧档期。 */
    @Override
    @Transactional(propagation = Propagation.MANDATORY, rollbackFor = Exception.class)
    public void release(long tenant, long orderId, boolean unpaid) {
        int count = heldDays(tenant, orderId, unpaid ? HELD : BOOKED);
        require(count > 0 && mapper.release(tenant, orderId, unpaid ? HELD : BOOKED) == count, "原库存不完整，请核对");
    }

    /** 确认付款。原档期已全部释放时返回 false，由资金域核对。 */
    @Override
    @Transactional(propagation = Propagation.MANDATORY, rollbackFor = Exception.class)
    public boolean confirm(long tenant, long orderId) {
        int count = heldDays(tenant, orderId, HELD);
        if (count == 0) {
            return false;
        }
        int changed = mapper.confirm(tenant, orderId);
        require(changed == count, "待确认库存不完整，请核对");
        return true;
    }

    /** 实际还车后按门店自然日释放当日之后未消费的 BOOKED(3) 日期，避免提前还车锁死未来档期。 */
    @Override
    @Transactional(propagation = Propagation.MANDATORY, rollbackFor = Exception.class)
    public void releaseFutureAfterReturn(long tenant, long store, long orderId) {
        String zone = mapper.selectStoreZone(tenant, store);
        LocalDate today = LocalDate.now(ZoneId.of(zone == null || zone.isBlank() ? "Asia/Shanghai" : zone));
        mapper.releaseFutureBooked(tenant, orderId, today);
    }

    /** 校验目标日期集合无缺日且全部可租或已归属本单。 */
    private void validateSlots(List<LocalDate> dates, List<RentalStockMapper.Slot> rows, Long ownOrder) {
        require(rows.size() == dates.size(), "租期内库存未完整开放");
        for (int i = 0; i < dates.size(); i++) {
            var slot = rows.get(i);
            boolean retained = ownOrder != null && ownOrder.equals(slot.owner())
                    && (slot.status() == HELD || slot.status() == BOOKED);
            require(dates.get(i).equals(slot.date()) && (slot.status() == FREE || retained), "租期内车辆已占用");
        }
    }

    /** 租期按原报价的门店自然日计算，跨午夜与计费天数不同。 */
    private int heldDays(long tenant, long orderId, int expected) {
        var allocation = mapper.currentSnapshot(tenant, orderId);
        require(allocation != null, "缺少订单当前报价");
        var quote = JsonUtils.parseObject(allocation.snapshot(), RentalForms.Quote.class);
        require(quote.vehicleId() == allocation.vehicle() && quote.modelId() == allocation.model(), "车辆与订单版本不符");
        var dates = RentalPricing.occupied(quote.start(), quote.end());
        var rows = mapper.selectRange(tenant, allocation.store(), allocation.model(), allocation.vehicle(),
                dates.get(0), dates.get(dates.size() - 1), true);
        if (rows.stream().noneMatch(slot -> Long.valueOf(orderId).equals(slot.owner()))) {
            return 0;
        }
        require(rows.size() == dates.size(), "原库存缺日");
        for (int i = 0; i < dates.size(); i++) {
            var slot = rows.get(i);
            require(dates.get(i).equals(slot.date()) && slot.status() == expected
                    && Long.valueOf(orderId).equals(slot.owner()), "原库存归属已变化");
        }
        return dates.size();
    }
}
