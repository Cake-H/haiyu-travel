package cn.iocoder.yudao.module.haiyu.service.rental;

import cn.iocoder.yudao.module.haiyu.api.rental.dto.RentalForms.CouponRule;
import cn.iocoder.yudao.module.haiyu.api.rental.dto.RentalForms.Request;
import cn.iocoder.yudao.module.haiyu.dal.mysql.rental.RentalPriceMapper.Car;
import cn.iocoder.yudao.module.promotion.api.coupon.dto.CouponRespDTO;

import java.util.List;

/** 租赁优惠只抵扣租金，券生命周期由原生促销模块管理。 */
public interface RentalCouponService {

    /** 限定已授权门店后列出会员未使用的券。 */
    List<CouponRespDTO> available(long store, long member);

    /** 确认归属、有效期和商品范围，订单变更沿用原券规则。 */
    CouponRule resolve(Request request, Car car, Long order, CouponRule previous);

    /** 在订单事务内核销原生优惠券。 */
    void use(long member, long coupon, long order);

    /** 仅归还该会员在本订单核销的券。 */
    void release(long member, long coupon, long order);
}
