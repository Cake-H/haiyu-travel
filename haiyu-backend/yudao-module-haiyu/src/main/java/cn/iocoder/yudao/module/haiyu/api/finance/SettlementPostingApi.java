package cn.iocoder.yudao.module.haiyu.api.finance;

/** 结算确认、差额到账与押金释放。由持有订单锁的业务事务调用。 */
public interface SettlementPostingApi {

    void paid(long tenant, long orderId, long revision, long amount);

    void complete(long tenant, long orderId);

    void requestRelease(long tenant, long orderId);

    /** 按原报价分别登记租车与违章押金，金额单位为分。 */
    void openDeposits(long tenant, long store, long order, long rental, long violation);

    /** 撤销未收取的押金，并申请解冻已授权的信用押金。 */
    void cancelDeposits(long tenant, long order);

}
