package cn.iocoder.yudao.module.haiyu.dal.mysql.fulfillment;

import cn.iocoder.yudao.framework.mybatis.core.mapper.BaseMapperX;
import cn.iocoder.yudao.module.haiyu.dal.dataobject.fulfillment.FulfillmentTaskDO;
import org.apache.ibatis.annotations.Mapper;
import org.apache.ibatis.annotations.Param;

import java.time.LocalDateTime;
import java.util.List;

@Mapper
public interface FulfillmentTaskMapper extends BaseMapperX<FulfillmentTaskDO> {

    record TaskRow(Long id, String number, Integer type, Integer status, LocalDateTime plan, String zone,
            Long assignee) {
    }

    record Assignment(Integer status, Long assignee) {
    }

    record Vehicle(Long id, String plate, Integer status, String model, String mileage) {
    }

    List<FulfillmentTaskMapper.TaskRow> selectTasks(@Param("tenant") Long tenant, @Param("store") Long store,
            @Param("dispatcher") Boolean dispatcher, @Param("staff") Long staff);

    List<FulfillmentTaskMapper.Assignment> lockAssignment(@Param("tenant") Long tenant, @Param("store") Long store,
            @Param("task") Long task);

    int assign(@Param("employee") Long employee, @Param("tenant") Long tenant, @Param("store") Long store,
            @Param("task") Long task);

    int insertAssignment(@Param("tenant") Long tenant, @Param("task") Long task, @Param("staff") Long staff,
            @Param("previous") Long previous, @Param("employee") Long employee, @Param("status") Integer status,
            @Param("reason") String reason);

    List<Integer> lockAcceptable(@Param("tenant") Long tenant, @Param("store") Long store, @Param("task") Long task,
            @Param("dispatcher") Boolean dispatcher, @Param("staff") Long staff);

    int accept(@Param("staff") Long staff, @Param("tenant") Long tenant, @Param("store") Long store,
            @Param("task") Long task);

    int insertAcceptance(@Param("tenant") Long tenant, @Param("task") Long task, @Param("staff") Long staff,
            @Param("previous") Long previous, @Param("before") Integer before);

    List<FulfillmentTaskMapper.Vehicle> selectVehicles(@Param("tenant") Long tenant, @Param("store") Long store);

    List<Long> lockOrder(@Param("tenant") Long tenant, @Param("orderId") Long orderId, @Param("store") Long store);

    List<Long> selectIncident(@Param("tenant") Long tenant, @Param("orderId") Long orderId,
            @Param("type") Integer type, @Param("note") String note);

    int insertIncident(@Param("number") String number, @Param("type") Integer type, @Param("staff") Long staff,
            @Param("note") String note, @Param("tenant") Long tenant, @Param("orderId") Long orderId);

    int resolveIncident(@Param("reason") String reason, @Param("charge") Long charge, @Param("staff") Long staff,
            @Param("tenant") Long tenant, @Param("store") Long store, @Param("incident") Long incident);

    /** 查询异常记录所属订单 ID，用于闭环后评估是否清除订单异常标记。 */
    Long selectIncidentOrder(@Param("tenant") Long tenant, @Param("store") Long store, @Param("incident") Long incident);

    /** 统计订单尚未闭环的异常数量。 */
    int countOpenIncidents(@Param("tenant") Long tenant, @Param("orderId") Long orderId);
}
