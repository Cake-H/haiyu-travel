package cn.iocoder.yudao.module.haiyu.service.rental;

import cn.iocoder.yudao.module.haiyu.api.customer.CustomerAccessApi;

import java.math.BigDecimal;

/** 车队统一管理车辆归属、停运及交接状态。 */
public interface FleetVehicleService {

    /** 仅在首次交接确认时更新车辆里程、状态和还车整备计划。 */
    void confirm(long tenant, long store, long vehicle, long order, long handover, long staff,
                 BigDecimal mileage, boolean pickup);

    /** 验证当前账号在门店拥有车队作业权限。 */
    CustomerAccessApi.Staff staff(long store);

    /** 按租户和所属门店锁定车辆后读取状态。 */
    int lock(long tenant, long store, long vehicle);

    /** 按预期状态迁移车辆并追加轨迹。 */
    void move(long tenant, long store, long vehicle, long actor, int before, int after,
                      String source, long id, String reason);

    /** 将维修或停运期限内的车辆库存置为不可租。 */
    void block(long tenant, long store, long vehicle, long source, int type);

    /** 恢复符合条件的车辆库存，保留已被其他业务占用的日期。 */
    void release(long tenant, long vehicle, int type, long id);
}
