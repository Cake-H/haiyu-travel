package cn.iocoder.yudao.module.haiyu.service.rental;

import cn.iocoder.yudao.module.haiyu.api.customer.CustomerAccessApi;
import cn.iocoder.yudao.module.haiyu.dal.mysql.rental.FleetOperationMapper;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.math.BigDecimal;

import static cn.iocoder.yudao.module.haiyu.service.rental.RentalCatalog.require;

/** 故障维修与调拨共用同一车辆锁和停运占位逻辑，调用方必须已开启事务。 */
@Service
@RequiredArgsConstructor
@Transactional(propagation = org.springframework.transaction.annotation.Propagation.MANDATORY, rollbackFor = Exception.class)
public class FleetVehicleServiceImpl implements FleetVehicleService {

    private static final int AVAILABLE = 1;
    private static final int RENTED = 2;
    private static final int INSPECTION = 3;

    private final FleetOperationMapper mapper;
    private final CustomerAccessApi access;

    /** 验证当前账号在门店拥有车队作业权限。 */
    @Override
    public CustomerAccessApi.Staff staff(long store) {
        var operator = access.requireStaff(store);
        require(operator.fleet(), "无车队作业权限");
        return operator;
    }

    /** 按租户和所属门店锁定车辆后读取状态。 */
    @Override
    public int lock(long tenant, long store, long vehicle) {
        var rows = mapper.lockVehicle(tenant, store, vehicle);
        require(rows.size() == 1, "车辆不属于本店");
        return rows.get(0);
    }

    /** 按预期状态迁移车辆并追加轨迹。 */
    @Override
    public void move(long tenant, long store, long vehicle, long actor, int before, int after,
                      String source, long id, String reason) {
        require(mapper.moveVehicle(after, tenant, store, vehicle, before) == 1, "车辆状态已变化");
        require(mapper.insertVehicleLog(tenant, vehicle, store, actor, before, after, reason, source, id) == 1, "车辆流水写入失败");
    }

    /** 将维修或停运期限内的车辆库存置为不可租。 */
    @Override
    public void block(long tenant, long store, long vehicle, long source, int type) {
        var blockKey = new FleetOperationMapper.GeneratedKey();
        var day = mapper.stockDay(tenant, store);
        int expected = mapper.lockFreeStock(tenant, store, vehicle, day).size();
        require(mapper.insertBlock(tenant, vehicle, store, type, source, blockKey, day) == 1
                && blockKey.getId() != null, "库存占位登记失败");
        long block = blockKey.getId();
        require(mapper.blockStock(block, tenant, store, vehicle, day) == expected, "停运库存已变化");
    }

    /** 恢复符合条件的车辆库存，保留已被其他业务占用的日期。 */
    @Override
    public void release(long tenant, long vehicle, int type, long id) {
        mapper.releaseStock(tenant, vehicle, type, id);
        require(mapper.closeBlock(tenant, vehicle, type, id) == 1, "停运记录已变化");
    }

    /** 里程不可倒退，接车和还车分别按预期车辆状态更新。 */
    @Override
    public void confirm(long tenant, long store, long vehicle, long order, long handover, long staff,
                        BigDecimal mileage, boolean pickup) {
        int before = pickup ? AVAILABLE : RENTED;
        int after = pickup ? RENTED : INSPECTION;
        require(mapper.updateVehicle(after, mileage, tenant, store, vehicle, before) == 1, "车辆状态或里程异常，请核对");
        require(mapper.insertVehicleLog(tenant, vehicle, store, staff, before, after,
                pickup ? "取车交接" : "还车验收", "HANDOVER", handover) == 1, "车辆轨迹登记失败");
        if (!pickup) {
            require(mapper.insertInspection(tenant, vehicle, store, order) == 1, "整备计划登记失败");
        }
    }

}
