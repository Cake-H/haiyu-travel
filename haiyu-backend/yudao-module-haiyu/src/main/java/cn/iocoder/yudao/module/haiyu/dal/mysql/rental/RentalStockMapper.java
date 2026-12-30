package cn.iocoder.yudao.module.haiyu.dal.mysql.rental;

import cn.iocoder.yudao.framework.mybatis.core.mapper.BaseMapperX;
import cn.iocoder.yudao.module.haiyu.dal.dataobject.operations.StoreStockDO;
import org.apache.ibatis.annotations.Mapper;
import org.apache.ibatis.annotations.Param;

import java.time.LocalDate;
import java.util.List;

@Mapper
public interface RentalStockMapper extends BaseMapperX<StoreStockDO> {

    record Slot(LocalDate date, int status, Long owner) {}

    List<Slot> selectRange(@Param("tenant") long tenant, @Param("store") long store, @Param("model") long model,
                           @Param("vehicle") long vehicle, @Param("start") LocalDate start,
                           @Param("end") LocalDate end, @Param("lock") boolean lock);

    record Allocation(long store, long model, long vehicle, String snapshot) {}

    Allocation currentSnapshot(@Param("tenant") long tenant, @Param("orderId") long orderId);

    int reserve(@Param("tenant") long tenant, @Param("orderId") long orderId,
                @Param("start") LocalDate start, @Param("end") LocalDate end);

    /** 为已批准的付费变更单预占增量目标日期（status=2, locked_until 有限期），防止审批至生效窗口被抢订。 */
    int holdFreeDates(@Param("tenant") long tenant, @Param("store") long store, @Param("model") long model,
                      @Param("vehicle") long vehicle, @Param("orderId") long orderId,
                      @Param("start") LocalDate start, @Param("end") LocalDate end,
                      @Param("holdMinutes") int holdMinutes);

    int release(@Param("tenant") long tenant, @Param("orderId") long orderId, @Param("expected") int expected);

    int confirm(@Param("tenant") long tenant, @Param("orderId") long orderId);

    /** 读取门店时区，用于还车后按门店自然日释放未来未用库存。 */
    String selectStoreZone(@Param("tenant") long tenant, @Param("store") long store);

    /** 还车验收完成后释放原订单在门店当日之后的剩余已订库存。 */
    int releaseFutureBooked(@Param("tenant") long tenant, @Param("orderId") long orderId,
                            @Param("afterDate") LocalDate afterDate);
}
