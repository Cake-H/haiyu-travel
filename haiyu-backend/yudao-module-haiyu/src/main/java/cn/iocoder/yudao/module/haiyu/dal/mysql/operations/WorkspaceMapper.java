package cn.iocoder.yudao.module.haiyu.dal.mysql.operations;

import org.apache.ibatis.annotations.Mapper;

import java.time.LocalDate;
import java.time.LocalDateTime;
import java.util.List;

/** 仅接受按组织权限筛选过的同一租户、同一时区的门店。 */
@Mapper
public interface WorkspaceMapper {

    record Scope(long tenant, List<Long> ids, LocalDate day, LocalDateTime now,
                 LocalDateTime start, LocalDateTime end) {
    }

    record StoreCount(Long storeId, Long amount) {
    }

    /** 按授权门店统计营业门店当日可租车辆去重数。 */
    List<StoreCount> selectAvailable(Scope scope);

    /** 按授权门店统计门店日内建单数，含取消。 */
    List<StoreCount> selectCreated(Scope scope);

    /** 按授权门店统计门店日内预约待取数。 */
    List<StoreCount> selectPickup(Scope scope);

    /** 按授权门店统计门店日内到期待还数。 */
    List<StoreCount> selectReturns(Scope scope);

    /** 按授权门店统计当前整备车辆数。 */
    List<StoreCount> selectPreparation(Scope scope);

    /** 按授权门店统计未关闭工单存量。 */
    List<StoreCount> selectTickets(Scope scope);
}
