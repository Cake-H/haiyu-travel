package cn.iocoder.yudao.module.haiyu.service.rental;

/** 所有动作均加入调用方的订单事务，不单独提交状态或事件。 */
public interface RentalOrderStateService {

    /** 校验预期状态并取得当前写版本。 */
    int lockVersion(long tenant, long orderId, int expected);

    /** 调用方已完成主单条件写入，接着登记流水和事件。 */
    void record(long tenant, long orderId, int before, int after, Long actor, int actorType, String reason);

    /** 确认原租赁收款。 */
    void paid(long tenant, long orderId, long amount);

    /** 核验履约动作及历史还车证据。 */
    void advance(long tenant, long orderId, int before, long staff, String reason);

    /** 核算补退后结束订单。 */
    void complete(long tenant, long orderId, Long customer, boolean additional);

    /** 事件登记不改变订单所处的履约环节。 */
    void incident(long tenant, long orderId, long staff);

    /** 全部履约异常闭环后恢复主单正常标记并写入审计事件。 */
    void clearException(long tenant, long orderId, long staff);

    /** 回调依据本地收款映射先锁主单，再锁分项。 */
    int lockStatus(long tenant, long orderId);

    /** 已释放库存的到账只登记核对事件，不恢复履约。 */
    void latePayment(long tenant, long orderId, int status);

    /** 变更补差或结算补缴的迟到到账保留原状态、标记异常并登记退款复核事件。 */
    void lateAuxPayment(long tenant, long orderId, int status);

    /** 按冻结前锁定的待支付版本抵扣租车押金（分），流水和事件随冻结事务提交。 */
    void deductCreditDeposit(long tenant, long orderId, int version, long amount);
}
