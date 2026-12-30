package cn.iocoder.yudao.module.haiyu.service.rental;

import cn.iocoder.yudao.module.haiyu.dal.mysql.rental.RentalPriceMapper.Rate;
import cn.iocoder.yudao.module.promotion.enums.common.PromotionDiscountTypeEnum;

import java.time.LocalDate;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;

import static cn.iocoder.yudao.module.haiyu.api.rental.dto.RentalForms.*;
import static cn.iocoder.yudao.module.haiyu.service.rental.RentalCatalog.require;

/** 金额均为分。日历价格已含节假日系数，不重复乘算。 */
final class RentalPriceCalculator {

    private static final int PERCENT_BASE = 100;

    private RentalPriceCalculator() {
    }

    /** 保留旧日价格、押金和退改规则，新增日期使用已发布的日历。 */
    static Quote calculate(Request request, long model, List<LocalDate> dates, List<Rate> rates,
                           Quote original, CouponRule coupon, CancellationRule cancellation) {
        require(original == null || original.modelId() == model, "请选择本店同车型车辆");
        Map<LocalDate, Day> calendar = new HashMap<>();
        for (Rate rate : rates) {
            DailyRule rule = new DailyRule(rate.planId(), rate.revision(), rate.holidayFactor(),
                    rate.service(), rate.minDays(), rate.freeDays());
            Day current = new Day(rate.date(), rate.price(), false, rule);
            require(calendar.put(rate.date(), current) == null, "同一计费日存在多条价格");
        }
        long service = restore(calendar, dates, original);
        List<Day> days = new ArrayList<>(dates.size());
        int waived = 0;
        long rent = 0;
        long free = 0;
        for (LocalDate date : dates) {
            Day day = calendar.get(date);
            require(day != null, "计费日未全部发布价格");
            DailyRule rule = day.rule();
            if (rule != null) {
                service = Math.addExact(service, rule.service());
                if (days.isEmpty() && dates.size() >= rule.minDays()) {
                    waived = rule.freeDays();
                }
            }
            boolean exempt = rule == null ? day.free() : days.size() < waived;
            rent = Math.addExact(rent, day.price());
            if (exempt) {
                free = Math.addExact(free, day.price());
            }
            days.add(new Day(date, day.price(), exempt, rule));
        }
        long netRent = rent - free;
        long discount = 0;
        if (coupon != null) {
            // 新订严格校验满减门槛；已下单后的缩短租期/提前还车若净租金低于门槛，优惠券失效归零而不阻断履约变更。
            if (original == null) {
                discount = discount(coupon, netRent);
            } else if (netRent > 0 && netRent >= coupon.minimum()) {
                discount = discount(coupon, netRent);
            }
        }
        if (original != null && original.couponId() != null && original.couponRule() == null
                && netRent == original.rent() - original.free()) {
            discount = original.coupon();
        }
        long deposit = original == null ? rates.get(0).deposit() : original.deposit();
        long violation = original == null ? rates.get(0).violation() : original.violation();
        return new Quote(request.vehicleId(), model, request.memberId(), request.couponId(), List.copyOf(days),
                rent, free, discount, service, deposit, violation, Math.addExact(rent - free - discount, service),
                request.start(), request.end(), cancellation, null, coupon);
    }

    /** 旧版只保存服务费合计。保留全部旧日时沿用合计，不能拆分的部分退租需复核。 */
    private static long restore(Map<LocalDate, Day> calendar, List<LocalDate> dates, Quote original) {
        if (original == null) {
            return 0;
        }
        long legacyService = original.service();
        int legacy = 0;
        int retained = 0;
        for (Day day : original.days()) {
            calendar.put(day.date(), day);
            if (day.rule() == null) {
                legacy++;
                if (dates.contains(day.date())) {
                    retained++;
                }
            } else {
                legacyService = Math.subtractExact(legacyService, day.rule().service());
            }
        }
        require(legacyService >= 0 && (legacyService == 0 || retained == 0 || retained == legacy),
                "历史服务费缺少逐日明细，请联系门店复核");
        return retained == 0 ? 0 : legacyService;
    }

    /** 原生折扣按折后价向下取整，抵扣不得超过净租金。 */
    static long discount(CouponRule rule, long rent) {
        require(rent > 0 && rent >= rule.minimum(), "未达租金门槛");
        long discount;
        if (PromotionDiscountTypeEnum.PRICE.getType().equals(rule.type())) {
            discount = rule.amount();
        } else {
            require(PromotionDiscountTypeEnum.PERCENT.getType().equals(rule.type()), "优惠类型无效");
            discount = rent - Math.multiplyExact(rent, rule.percent()) / PERCENT_BASE;
            if (rule.limit() != null) {
                discount = Math.min(discount, rule.limit());
            }
        }
        require(discount > 0, "该券没有可抵扣的租金");
        return Math.min(discount, rent);
    }
}
