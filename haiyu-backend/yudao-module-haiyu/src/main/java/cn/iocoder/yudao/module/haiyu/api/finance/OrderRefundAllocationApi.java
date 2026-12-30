package cn.iocoder.yudao.module.haiyu.api.finance;

import cn.iocoder.yudao.module.haiyu.api.rental.RentalOrderQueryApi;

/** 仅从已鉴权并锁定的订单提取退款归属。 */
public interface OrderRefundAllocationApi {

    void request(RentalOrderQueryApi.Locked order, Long change, Long settlement, Long staff,
                        long rent, long deposits);

    /** 变更已由租赁域锁定，仅释放未提交的退款和现金押金预留。 */
    void cancelChangeRefunds(long tenant, long changeId);
}
