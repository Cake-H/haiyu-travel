package cn.iocoder.yudao.module.haiyu.service.rental;

import cn.iocoder.yudao.module.haiyu.api.rental.dto.RentalForms.Action;
import cn.iocoder.yudao.module.haiyu.api.rental.dto.RentalForms.Extra;
import cn.iocoder.yudao.module.haiyu.api.rental.dto.RentalForms.Quote;
import cn.iocoder.yudao.module.haiyu.dal.dataobject.store.StoreDO;

import java.util.List;

/** 管理已授权报价的订单、计费明细与取消事务。 */
public interface RentalBookingService {

    /** 后台按已授权门店及报价开单，重试返回原订单号。 */
    String book(Action request);

    /** 调用方已锁定本人或代客报价，附加费用单位为分。 */
    String reserve(StoreDO store, long quoteId, Quote quote, Long owner, boolean delivery, long deliveryCent,
                   Long employee, List<Extra> extras);

    /** 在原单变更事务内追加对应版本的应收明细。 */
    void addLines(long tenant, long order, Quote quote, long deliveryCent, int revision);

    /** 后台取消预订，先校验门店数据范围。 */
    void cancel(Action form);

    /** 调度任务仅关闭已到期的待付款订单。 */
    void expire(long tenant, long store, long id);

    /** 在订单行锁内确认可取消状态并释放关联占用。 */
    void close(long tenant, long store, long id, Long actor, int actorType, String reason);

    /** 退改审核通过后归还本单使用的券。 */
    void returnCoupons(long tenant, long id);
}
