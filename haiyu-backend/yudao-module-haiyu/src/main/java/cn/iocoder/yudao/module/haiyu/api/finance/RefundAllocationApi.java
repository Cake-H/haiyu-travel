package cn.iocoder.yudao.module.haiyu.api.finance;

/** 在调用方锁定的订单内按原收款分配退款。 */
public interface RefundAllocationApi {

    record OrderRef(long tenant, long id, long store) {
    }

    /** 每次只能关联变更或结算中的一个来源，金额按分传递。 */
    void request(OrderRef order, Long change, Long settlement, Long staff, long rent, long deposits);
}
