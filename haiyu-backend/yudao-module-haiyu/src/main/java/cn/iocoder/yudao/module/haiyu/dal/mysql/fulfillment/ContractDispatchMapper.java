package cn.iocoder.yudao.module.haiyu.dal.mysql.fulfillment;

import cn.iocoder.yudao.framework.mybatis.core.mapper.BaseMapperX;
import cn.iocoder.yudao.module.haiyu.dal.dataobject.operations.StoreOrderDO;
import org.apache.ibatis.annotations.Mapper;
import org.apache.ibatis.annotations.Param;

import java.time.LocalDateTime;
import java.util.List;

@Mapper
public interface ContractDispatchMapper extends BaseMapperX<StoreOrderDO> {

    /** 核对已归档合同和变更协议后锁定待派订单。 */
    List<Integer> lockSigned(
            @Param("tenant") long tenant,
            @Param("orderId") long orderId);

    /** 按订单检查是否已生成交接任务。 */
    Integer countTasks(
            @Param("tenant") long tenant,
            @Param("orderId") long orderId);

    /** 按订单和交接方向创建待派任务。 */
    int insertTask(
            @Param("number") String number,
            @Param("type") int type,
            @Param("tenant") long tenant,
            @Param("orderId") long orderId);

    /** 锁定接单任务所属的订单。 */
    List<Long> lockAccepted(
            @Param("tenant") long tenant,
            @Param("taskId") long taskId);

    /** 核实签署凭证与当前订单版本相符。 */
    Integer countArchived(
            @Param("tenant") long tenant,
            @Param("orderId") long orderId);

    /** 仅推进处于原状态的订单。 */

    /** 为本次履约状态变化写入顺序流水。 */

    int cancelTasks(@Param("tenant") Long tenant, @Param("orderId") Long orderId);

    int reschedule(@Param("vehicle") long vehicle, @Param("start") LocalDateTime start, @Param("end") LocalDateTime end,
            @Param("pickup") Integer pickup, @Param("tenant") Long tenant, @Param("orderId") Long orderId);

    int invalidateCodes(@Param("tenant") Long tenant, @Param("orderId") Long orderId);
}
