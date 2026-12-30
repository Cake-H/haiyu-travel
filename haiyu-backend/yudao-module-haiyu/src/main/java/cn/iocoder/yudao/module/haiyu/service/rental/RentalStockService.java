package cn.iocoder.yudao.module.haiyu.service.rental;

import java.time.LocalDate;
import java.util.List;

/** 门店自然日库存，不以缓存或试算代替提交校验。 */
public interface RentalStockService {

    /** 试算只读，提交在车辆锁内按日期顺序锁定整个目标区间。 */
    void check(long tenant, long store, long model, long vehicle, List<LocalDate> dates, Long ownOrder, boolean lock);

    /** 按 (vehicle_id ASC, stock_date ASC) 统一顺序锁定旧区间与目标区间并校验目标可占，防止改期 AB-BA 死锁。 */
    void lockForChange(long tenant, long orderId, long targetStore, long targetModel,
                       long targetVehicle, List<LocalDate> targetDates);

    /** 审批已支付变更时按正序锁并预占增量空闲日期（HELD），防止付款签约窗口被其他订单抢占。 */
    void holdChange(long tenant, long orderId, long targetStore, long targetModel,
                    long targetVehicle, List<LocalDate> targetDates, int holdMinutes);

    /** 释放变更审批阶段预占的 HELD(2) 库存，不影响原订单已确认的 BOOKED(3) 日期。 */
    void releaseChangeHold(long tenant, long orderId);

    /** 新单或改期前调用 check 锁定目标区间。 */
    void reserve(long tenant, long orderId, List<LocalDate> dates);

    /** 只释放本单当前报价完整持有的日期。 */
    void release(long tenant, long orderId, boolean unpaid);

    /** 确认付款。原档期已全部释放时返回 false，由资金域核对。 */
    boolean confirm(long tenant, long orderId);

    /** 实际还车验收后按门店当地自然日释放原订单后续日期的已订库存，避免提前还车导致余期长期锁死。 */
    void releaseFutureAfterReturn(long tenant, long store, long orderId);
}
