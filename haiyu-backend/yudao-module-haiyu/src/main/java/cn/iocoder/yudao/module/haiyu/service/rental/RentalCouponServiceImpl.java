package cn.iocoder.yudao.module.haiyu.service.rental;

import cn.iocoder.yudao.framework.common.enums.UserTypeEnum;
import cn.iocoder.yudao.framework.security.core.service.SecurityFrameworkService;
import cn.iocoder.yudao.framework.security.core.util.SecurityFrameworkUtils;
import cn.iocoder.yudao.module.haiyu.api.rental.dto.RentalForms.CouponRule;
import cn.iocoder.yudao.module.haiyu.api.rental.dto.RentalForms.Request;
import cn.iocoder.yudao.module.haiyu.dal.mysql.rental.RentalPriceMapper.Car;
import cn.iocoder.yudao.module.haiyu.service.store.StoreService;
import cn.iocoder.yudao.module.promotion.api.coupon.CouponApi;
import cn.iocoder.yudao.module.promotion.api.coupon.dto.CouponRespDTO;
import cn.iocoder.yudao.module.promotion.api.coupon.dto.CouponUseReqDTO;
import cn.iocoder.yudao.module.promotion.enums.common.PromotionProductScopeEnum;
import cn.iocoder.yudao.module.promotion.enums.coupon.CouponStatusEnum;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Propagation;
import org.springframework.transaction.annotation.Transactional;

import java.time.LocalDateTime;
import java.util.List;
import java.util.Objects;

import static cn.iocoder.yudao.framework.common.exception.enums.GlobalErrorCodeConstants.FORBIDDEN;
import static cn.iocoder.yudao.framework.common.exception.util.ServiceExceptionUtil.exception;
import static cn.iocoder.yudao.framework.common.exception.util.ServiceExceptionUtil.invalidParamException;
import static cn.iocoder.yudao.module.haiyu.service.rental.RentalCatalog.require;

@Service
@RequiredArgsConstructor
public class RentalCouponServiceImpl implements RentalCouponService {

    private final StoreService stores;
    private final SecurityFrameworkService security;
    private final CouponApi coupons;

    /** 后台查询先校验门店数据范围。 */
    @Override
    public List<CouponRespDTO> available(long store, long member) {
        stores.getStore(store);
        return coupons.getCouponListByUserId(member, CouponStatusEnum.UNUSED.getStatus());
    }

    /** 使用时核对当前会员，变更及归还时另核对原订单。 */
    private CouponRespDTO find(long member, long id, Long order) {
        var status = order == null ? CouponStatusEnum.UNUSED : CouponStatusEnum.USED;
        return coupons.getCouponListByUserId(member, status.getStatus()).stream()
                .filter(c -> Objects.equals(c.getId(), id) && Objects.equals(c.getUserId(), member)
                        && status.getStatus().equals(c.getStatus())
                        && (order == null || order.equals(c.getUseOrderId())))
                .findFirst().orElseThrow(() -> invalidParamException("请核对优惠券归属和使用状态"));
    }

    /** 新单校验当前规则，原单核验使用凭据后复用快照。 */
    @Override
    public CouponRule resolve(Request request, Car car, Long order, CouponRule previous) {
        var principal = SecurityFrameworkUtils.getLoginUser();
        boolean self = principal != null && UserTypeEnum.MEMBER.getValue().equals(principal.getUserType())
                && Objects.equals(request.memberId(), principal.getId());
        if (order == null && !self && !security.hasPermission("promotion:coupon:query")) {
            throw exception(FORBIDDEN);
        }
        var coupon = find(request.memberId(), request.couponId(), order);
        if (order != null && previous != null) {
            require(previous.id() == request.couponId(), "原单优惠凭据不一致");
            return previous;
        }
        LocalDateTime now = LocalDateTime.now();
        require(order != null || (!now.isBefore(coupon.getValidStartTime()) && !now.isAfter(coupon.getValidEndTime())),
                "券不在有效期内");
        boolean all = PromotionProductScopeEnum.ALL.getScope().equals(coupon.getProductScope());
        boolean spu = PromotionProductScopeEnum.SPU.getScope().equals(coupon.getProductScope());
        boolean category = PromotionProductScopeEnum.CATEGORY.getScope().equals(coupon.getProductScope());
        require(all || ((spu || category) && coupon.getProductScopeValues() != null
                && coupon.getProductScopeValues().contains(spu ? car.spuId() : car.categoryId())), "优惠券不适用该车型");
        return new CouponRule(coupon.getId(), coupon.getTemplateId(), coupon.getUsePrice(), coupon.getDiscountType(),
                coupon.getDiscountPercent(), coupon.getDiscountPrice(), coupon.getDiscountLimitPrice());
    }

    /** 核销与库存占用同时提交。 */
    @Override
    @Transactional(propagation = Propagation.MANDATORY, rollbackFor = Exception.class)
    public void use(long member, long coupon, long order) {
        var request = new CouponUseReqDTO();
        request.setId(coupon);
        request.setUserId(member);
        request.setOrderId(order);
        coupons.useCoupon(request);
    }

    /** 取消事务失败时原生券状态一并回滚。 */
    @Override
    @Transactional(propagation = Propagation.MANDATORY, rollbackFor = Exception.class)
    public void release(long member, long coupon, long order) {
        find(member, coupon, order);
        coupons.returnUsedCoupon(coupon);
    }
}
