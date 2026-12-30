package cn.iocoder.yudao.module.haiyu.service.rental;

import cn.iocoder.yudao.module.haiyu.dal.mysql.rental.RentalExpiryMapper.ExpiredOrder;

/** 将任务领取、订单处理与失败退避隔离在不同事务。 */
public interface RentalExpiryService {

    /** 原子领取到期记录，竞争失败返回空。 */
    String claim(long tenant, long order);

    /** 只在持有当前租约时执行，订单、库存与任务完成同事务提交。 */
    void execute(long tenant, ExpiredOrder row, String token);

    /** 订单回滚后仅更新当前租约，超过上限保留人工核对记录。 */
    void retry(long tenant, long order, String token);
}
