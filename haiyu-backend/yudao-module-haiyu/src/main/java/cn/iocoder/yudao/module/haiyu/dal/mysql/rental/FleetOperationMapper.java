package cn.iocoder.yudao.module.haiyu.dal.mysql.rental;

import cn.iocoder.yudao.framework.mybatis.core.mapper.BaseMapperX;
import cn.iocoder.yudao.module.haiyu.dal.dataobject.operations.StoreVehicleDO;
import org.apache.ibatis.annotations.Mapper;
import org.apache.ibatis.annotations.Param;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.time.LocalDateTime;
import java.time.ZoneId;
import java.util.List;

@Mapper
public interface FleetOperationMapper extends BaseMapperX<StoreVehicleDO> {

    @lombok.Getter
    @lombok.Setter
    class GeneratedKey {
        private Long id;
    }

    record Fault(Long id, String category, Integer status, String notes, Boolean suspended, Long minutes) {
    }

    record Transfer(Long id, Long vehicle, String plate, Long source, Long destination, Integer status,
            String reason, String start, String end) {
    }

    record TransferRow(Long vehicle, Long source, Long destination, Long applicant, Long status) {
    }

    List<Integer> lockVehicle(@Param("tenant") Long tenant, @Param("store") Long store,
            @Param("vehicle") Long vehicle);

    /** 只读校验车辆归属门店，避免查询接口持有排他行锁。 */
    int countVehicle(@Param("tenant") Long tenant, @Param("store") Long store,
            @Param("vehicle") Long vehicle);

    List<FleetOperationMapper.Fault> selectFaults(@Param("tenant") Long tenant, @Param("store") Long store,
            @Param("vehicle") Long vehicle);

    int maintain(@Param("employee") Long employee, @Param("tenant") Long tenant, @Param("store") Long store,
            @Param("vehicle") Long vehicle, @Param("fault") Long fault, @Param("dispatcher") Boolean dispatcher);

    List<Long> selectInspection(@Param("tenant") Long tenant, @Param("digest") String digest);

    List<Long> lockInspection(@Param("tenant") Long tenant, @Param("store") Long store,
            @Param("vehicle") Long vehicle);

    int completeInspection(@Param("actor") Long actor, @Param("notes") String notes, @Param("digest") String digest,
            @Param("tenant") Long tenant, @Param("inspection") Long inspection);

    List<Long> selectFault(@Param("tenant") Long tenant, @Param("digest") String digest);

    int insertFault(@Param("tenant") Long tenant, @Param("vehicle") Long vehicle, @Param("store") Long store,
            @Param("actor") Long actor, @Param("category") String category, @Param("severity") Integer severity,
            @Param("notes") String notes, @Param("suspend") Boolean suspend, @Param("digest") String digest,
            @Param("key") GeneratedKey key);

    int moveVehicle(@Param("after") Integer after, @Param("tenant") Long tenant, @Param("store") Long store,
            @Param("vehicle") Long vehicle, @Param("before") Integer before);

    int insertVehicleLog(@Param("tenant") Long tenant, @Param("vehicle") Long vehicle, @Param("store") Long store,
            @Param("actor") Long actor, @Param("before") Integer before, @Param("after") Integer after,
            @Param("reason") String reason, @Param("source") String source, @Param("sourceId") Long sourceId);

    int insertBlock(@Param("tenant") Long tenant, @Param("vehicle") Long vehicle, @Param("store") Long store,
            @Param("type") Integer type, @Param("source") Long source, @Param("key") GeneratedKey key, @Param("day") LocalDate day);

    int blockStock(@Param("blockId") Long blockId, @Param("tenant") Long tenant, @Param("store") Long store,
            @Param("vehicle") Long vehicle, @Param("day") LocalDate day);

    int releaseStock(@Param("tenant") Long tenant, @Param("vehicle") Long vehicle, @Param("type") Integer type,
            @Param("source") Long source);

    int closeBlock(@Param("tenant") Long tenant, @Param("vehicle") Long vehicle, @Param("type") Integer type,
            @Param("source") Long source);

    List<Long> lockRepair(@Param("tenant") Long tenant, @Param("store") Long store, @Param("vehicle") Long vehicle);

    int finishRepair(@Param("employee") Long employee, @Param("tenant") Long tenant, @Param("fault") Long fault);

    List<Long> selectPendingInspection(@Param("tenant") Long tenant, @Param("vehicle") Long vehicle);

    List<Long> lockKey(@Param("tenant") Long tenant, @Param("vehicle") Long vehicle, @Param("code") String code,
            @Param("status") Integer status);

    int insertUsage(@Param("tenant") Long tenant, @Param("keyId") Long keyId, @Param("store") Long store,
            @Param("actor") Long actor, @Param("deposit") Long deposit);

    int returnKey(@Param("actor") Long actor, @Param("tenant") Long tenant, @Param("keyId") Long keyId,
            @Param("store") Long store, @Param("dispatcher") Boolean dispatcher);

    int updateKey(@Param("status") Integer status, @Param("tenant") Long tenant, @Param("keyId") Long keyId);

    List<FleetOperationMapper.Transfer> selectPending(@Param("tenant") Long tenant, @Param("store") Long store);

    List<Long> lockTransfers(@Param("tenant") Long tenant, @Param("vehicle") Long vehicle);

    int insertTransfer(@Param("number") String number, @Param("vehicle") Long vehicle, @Param("store") Long store,
            @Param("destination") Long destination, @Param("actor") Long actor, @Param("start") LocalDateTime start,
            @Param("end") LocalDateTime end, @Param("reason") String reason, @Param("tenant") Long tenant);

    List<FleetOperationMapper.TransferRow> lockTransfer(@Param("tenant") Long tenant,
            @Param("transfer") Long transfer);

    int reviewTransfer(@Param("next") Integer next, @Param("actor") Long actor, @Param("tenant") Long tenant,
            @Param("transfer") Long transfer);

    List<Long> lockOccupied(@Param("tenant") Long tenant, @Param("vehicle") Long vehicle, @Param("day") LocalDate day);

    List<Long> lockIssuedKeys(@Param("tenant") Long tenant, @Param("vehicle") Long vehicle);

    int depart(@Param("tenant") Long tenant, @Param("transfer") Long transfer);

    int updateStore(@Param("destination") Long destination, @Param("tenant") Long tenant,
            @Param("vehicle") Long vehicle, @Param("source") long source);

    List<Long> lockActiveBookings(@Param("tenant") long tenant, @Param("vehicle") long vehicle);

    int transferStock(@Param("destination") Long destination, @Param("tenant") Long tenant,
            @Param("vehicle") Long vehicle, @Param("store") Long store, @Param("day") LocalDate day);

    /** 调拨入库后补齐调入店已发布价格日历中尚未建档的未来可用库存行。 */
    int initializeDestinationStock(@Param("tenant") Long tenant, @Param("destination") Long destination,
            @Param("vehicle") Long vehicle, @Param("day") LocalDate day);

    int receive(@Param("actor") Long actor, @Param("tenant") Long tenant, @Param("transfer") Long transfer);

    int updateVehicle(@Param("after") Integer after, @Param("mileage") BigDecimal mileage,
            @Param("tenant") Long tenant, @Param("store") Long store, @Param("vehicle") Long vehicle,
            @Param("before") Integer before);

    int insertInspection(@Param("tenant") Long tenant, @Param("vehicle") Long vehicle, @Param("store") Long store,
            @Param("orderId") Long orderId);

    /** 读取当前租户门店的库存日界，缺失时禁止变更库存。 */
    String selectStoreZone(@Param("tenant") long tenant, @Param("store") long store);

    /** 占位及调拨共享按日期锁定的可用行集合，允许尚未铺设库存。 */
    List<Long> lockFreeStock(@Param("tenant") long tenant, @Param("store") long store,
                             @Param("vehicle") long vehicle, @Param("day") LocalDate day);

    /** 门店自然日与计价日采用同一时区。 */
    default LocalDate stockDay(long tenant, long store) {
        return LocalDate.now(ZoneId.of(selectStoreZone(tenant, store)));
    }

}
