package cn.iocoder.yudao.module.haiyu.api.fulfillment;

import java.time.LocalDateTime;
/** 合同归档后派单及后续任务流转。 */
public interface ContractDispatchApi {

    /** 只为签署材料已齐备且未生成任务的订单派单。 */
    void dispatch(long order);

    /** 按交接方向登记任务。 */
    void create(long tenant, long order, int type);

    /** 接单时复核合同和订单版本。 */
    void accepted(long tenant, long task, long staff);

    /** 以原状态为条件同时登记订单履约流水。 */
    void advance(long tenant, long order, int before, long staff, String reason);

    /** 原单已取消后同时关闭未完成任务与尚未使用的交接码。 */
    void cancelTasks(long tenant, long order);

    /** 变更生效后按新车辆和 UTC 时间更新未完成任务，旧码随之失效。 */
    void reschedule(long tenant, long order, long vehicle, LocalDateTime start, LocalDateTime end, int pickup);

}
