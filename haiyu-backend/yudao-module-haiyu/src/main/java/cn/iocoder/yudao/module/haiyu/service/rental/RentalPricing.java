package cn.iocoder.yudao.module.haiyu.service.rental;

import cn.iocoder.yudao.framework.common.enums.CommonStatusEnum;
import cn.iocoder.yudao.framework.common.util.json.JsonUtils;
import cn.iocoder.yudao.module.haiyu.dal.dataobject.store.StoreDO;
import cn.iocoder.yudao.module.haiyu.dal.mysql.rental.RentalPriceMapper.Car;
import cn.iocoder.yudao.module.haiyu.dal.mysql.rental.RentalPriceMapper.Rate;
import cn.iocoder.yudao.module.haiyu.dal.mysql.rental.RentalPriceMapper;
import cn.iocoder.yudao.module.member.api.user.MemberUserApi;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.time.*;
import java.util.List;
import java.util.UUID;

import static cn.iocoder.yudao.module.haiyu.api.rental.dto.RentalForms.*;
import static cn.iocoder.yudao.module.haiyu.service.rental.RentalCatalog.require;

/** 按门店时间和计价规则生成报价。 */
@Service
@RequiredArgsConstructor
public class RentalPricing {

    private static final int MYSQL_MAX_YEAR = 9999;
    private static final int MAX_RENT_DAYS = 366;

    private final RentalStockService stockService;
    private final RentalCatalog catalog;
    private final MemberUserApi members;
    private final RentalCouponService coupons;
    private final RentalPriceMapper mapper;

    /** 计算库存占用日期，与租金计费天数分开处理。 */
    public static List<LocalDate> occupied(LocalDateTime start, LocalDateTime end) {
        return start.toLocalDate().datesUntil(end.minusNanos(1).toLocalDate().plusDays(1)).toList();
    }

    /** 按租期折算计费天数，库存占用另算。 */
    public static int billedDays(LocalDateTime start, LocalDateTime end) {
        require(end.isAfter(start), "还车时间必须晚于取车时间");
        // 按门店当地时间计算，完整 24 小时只计一天，跨日占用另算。
        return Math.toIntExact(Duration.between(start, end).minusNanos(1).toDays() + 1);
    }

    /** 校验车辆能否覆盖整个请求租期。 */
    private Car availableCar(Request req, long tenant, boolean reserve, Long ownOrder) {
        List<Car> found = mapper.selectCar(tenant, req.storeId(), req.vehicleId(), ownOrder, reserve);
        require(!found.isEmpty(), "请确认车辆属于本店、可租且商品已上架");
        return found.get(0);
    }

    /** 试算各项费用并生成可供提交的报价。 */
    @Transactional(rollbackFor = Exception.class)
    public Preview preview(Request req) {
        StoreDO store = catalog.activeStore(req.storeId());
        Quote quote = calculate(store, req, false);
        return saveQuote(store, req, quote, null, 0);
    }

    /** 保存报价快照，供提交订单时核对费用。 */
    public Preview saveQuote(StoreDO store, Request req, Quote quote, Long customerId, long deliveryCent) {
        ZoneId zone = ZoneId.of(store.getTimeZone());
        String snapshot = JsonUtils.toJsonString(quote);
        var quoteKey = new RentalPriceMapper.GeneratedKey();
        require(mapper.insertQuote(store.getTenantId(), UUID.randomUUID().toString(), snapshot, req.storeId(), quote.modelId(),
                utc(req.start(), zone), utc(req.end(), zone), Math.addExact(quote.payable(), deliveryCent),
                Math.addExact(quote.deposit(), quote.violation()), customerId, quoteKey) == 1 && quoteKey.getId() != null, "保存报价失败");
        return new Preview(quoteKey.getId(), quote);
    }

    /** 将门店当地时间转换为统一存储时间。 */
    public static LocalDateTime utc(LocalDateTime local, ZoneId zone) {
        require(zone.getRules().getValidOffsets(local).size() == 1, "该时间存在时区切换，请调整取还时间");
        return local.atZone(zone).withZoneSameInstant(ZoneOffset.UTC).toLocalDateTime();
    }

    /** 按租期、车型、附加服务与优惠计算报价。 */
    public Quote calculate(StoreDO store, Request req, boolean reserve) {
        return calculate(store, req, reserve, null, null);
    }

    /** 按租期、车型、附加服务与优惠计算报价。 */
    public Quote calculate(StoreDO store, Request req, boolean reserve, Long ownOrder, Quote original) {
        long tenant = store.getTenantId();
        ZoneId zone = ZoneId.of(store.getTimeZone());
        require((ownOrder != null || req.start().isAfter(LocalDateTime.now(zone))) && req.end().isAfter(req.start())
                && req.end().getYear() < MYSQL_MAX_YEAR && !req.end().isAfter(req.start().plusDays(MAX_RENT_DAYS)), "请选择未来 1 至 366 个计费日内的取还时间");
        var member = members.getUser(req.memberId());
        require(member != null && CommonStatusEnum.isEnable(member.getStatus()), "会员不存在或已停用");
        Car car = availableCar(req, tenant, reserve, ownOrder);
        List<LocalDate> dates = occupied(req.start(), req.end());
        int billed = billedDays(req.start(), req.end());
        stockService.check(tenant, req.storeId(), car.modelId(), req.vehicleId(), dates, ownOrder, reserve);
        List<LocalDate> billedDates = dates.subList(0, billed);
        List<Rate> rates = mapper.selectRates(tenant, req.storeId(), car.modelId(),
                billedDates.get(0), billedDates.get(billed - 1));
        CouponRule coupon = req.couponId() == null ? null
                : coupons.resolve(req, car, ownOrder, original == null ? null : original.couponRule());
        CancellationRule cancellation = original == null
                ? mapper.selectCancellation(tenant, req.storeId()) : original.cancellation();
        return RentalPriceCalculator.calculate(req, car.modelId(), billedDates, rates, original, coupon, cancellation);
    }
}
