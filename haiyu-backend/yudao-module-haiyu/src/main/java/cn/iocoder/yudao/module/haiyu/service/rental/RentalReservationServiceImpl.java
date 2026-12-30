package cn.iocoder.yudao.module.haiyu.service.rental;

import static cn.iocoder.yudao.framework.common.exception.util.ServiceExceptionUtil.invalidParamException;
import lombok.extern.slf4j.Slf4j;
import cn.iocoder.yudao.framework.common.util.json.JsonUtils;
import cn.iocoder.yudao.module.haiyu.api.customer.CustomerAccessApi.Account;
import cn.iocoder.yudao.module.haiyu.api.customer.CustomerAccessApi;
import cn.iocoder.yudao.module.haiyu.api.customer.CustomerIdentityApi;
import cn.iocoder.yudao.module.haiyu.api.customer.CustomerPrivacyApi;
import cn.iocoder.yudao.module.haiyu.api.customer.CustomerProfileApi;
import cn.iocoder.yudao.module.haiyu.api.fulfillment.DeliveryFeeApi.Destination;
import cn.iocoder.yudao.module.haiyu.api.fulfillment.DeliveryFeeApi;
import cn.iocoder.yudao.module.haiyu.api.rental.RentalOfferApi;
import cn.iocoder.yudao.module.haiyu.api.rental.RentalReservationApi;
import cn.iocoder.yudao.module.haiyu.api.rental.dto.RentalForms.Extra;
import cn.iocoder.yudao.module.haiyu.api.rental.dto.RentalForms.Quote;
import cn.iocoder.yudao.module.haiyu.api.rental.dto.RentalForms.Request;
import cn.iocoder.yudao.module.haiyu.convert.rental.RentalStoreConvert;
import cn.iocoder.yudao.module.haiyu.dal.mysql.rental.RentalReservationMapper;
import cn.iocoder.yudao.module.promotion.api.coupon.CouponApi;
import cn.iocoder.yudao.module.promotion.enums.coupon.CouponStatusEnum;
import lombok.RequiredArgsConstructor;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Isolation;
import org.springframework.transaction.annotation.Transactional;

import java.util.List;

import static cn.iocoder.yudao.module.haiyu.service.rental.RentalCatalog.require;

/** 报价所有权取自当前会员，提交时再次校验资质、配送和库存。 */
@Service
@Slf4j
@RequiredArgsConstructor
public class RentalReservationServiceImpl implements RentalReservationApi {

    private static final String TERMS = "booking-v1";
    private static final String RESTRICTED = "暂不满足租车条件，请联系客服";
    private final CustomerAccessApi access;
    private final RentalOfferApi catalog;
    private final DeliveryFeeApi delivery;
    private final RentalPricing pricing;
    private final RentalBookingService bookings;
    private final RentalReservationMapper mapper;
    private final CustomerPrivacyApi privacy;
    private final CustomerProfileApi profiles;
    private final CustomerIdentityApi identity;
    @Autowired(required = false)
    private CouponApi coupons;

    /** 查询当前登录会员可使用的租车优惠券，收口在领域服务层避免 Controller 直调外部营销接口。 */
    @Override
    public List<Voucher> vouchers() {
        long memberId = access.account().member();
        if (coupons == null) {
            return List.of();
        }
        return coupons.getCouponListByUserId(memberId, CouponStatusEnum.UNUSED.getStatus())
                .stream().map(c -> new Voucher(c.getId(), c.getName())).toList();
    }

    /** 查询当前门店可选择的预订服务。 */
    @Override
    public List<Option> options(long storeId) {
        catalog.active(storeId);
        return mapper.selectOptions(access.account().tenant(), storeId).stream()
                .map(row -> new Option(row.id(), row.name(), row.price(),
                row.feeType() == 2, row.description())).toList();
    }

    /** 核对附加服务在当前门店是否可用。 */
    @Override
    public List<Extra> extras(List<Option> options, int days) {
        return options.stream().map(o -> new Extra(o.id(), o.name(),
                Math.multiplyExact(o.price(), o.daily() ? days : 1))).toList();
    }

    private record Locked(long customer, long store, Quote quote, boolean valid, long fee, byte[] address) {
    }

    /** 按本人或代客身份校验预订条件，计算费用并保存报价。 */
    @Override
    @Transactional(rollbackFor = Exception.class)
    public Offer estimate(Estimate form) {
        Account user = access.account();
        Long employee = null;
        if (form.customerPhone() != null) {
            require(form.couponId() == null, "优惠券需会员本人使用");
            employee = access.requireStaff(form.storeId()).id();
            user = access.customer(form.storeId(), form.customerPhone());
        }
        var store = catalog.active(form.storeId());
        catalog.validateTime(store, form.start(), form.end(), form.destination() != null);
        require(!user.mobile().isBlank(), "请先绑定手机号");
        long customer = profiles.resolve(store.id(), user.member());
        var request = new Request(store.id(), form.vehicleId(), user.member(), form.start(), form.end(),
                form.couponId());
        Quote quote = pricing.calculate(RentalStoreConvert.toStore(store, user.tenant()), request, false);
        var rule = delivery.match(user.tenant(), store, form.destination());
        quote = quote.withDelivery(rule);
        long fee = rule == null ? 0 : rule.amount(quote.payable());
        var ids = form.options() == null ? List.<Long>of() : form.options();
        var chosen = options(store.id()).stream().filter(o -> ids.contains(o.id())).toList();
        require(chosen.size() == ids.size(), "增值服务已调整，请重新选择");
        var lines = extras(chosen, quote.days().size());
        long extra = lines.stream().mapToLong(Extra::amount).reduce(0L, Math::addExact);
        long charges = Math.addExact(fee, extra);
        long id = pricing.saveQuote(RentalStoreConvert.toStore(store, user.tenant()), request, quote, customer, charges).quoteId();
        String phone = access.phone(user.member());
        String name = form.contact() == null ? "" : form.contact().trim();
        require(mapper.insertSelection(user.tenant(), id, employee, JsonUtils.toJsonString(chosen),
                privacy.seal(user.tenant(), "contact:" + id, phone + "|" + name)) == 1, "保存预订选项失败");
        require(mapper.insertReservation(user.tenant(), id, customer,
                delivery.seal(user.tenant(), id, form.destination()), fee) == 1, "保存预订信息失败");
        return new Offer(id, quote, fee, Math.addExact(quote.payable(), charges), TERMS, lines);
    }

    /** 从当前会员的报价恢复预订条件，重新核验可用性后再创建订单。 */
    @Override
    @Transactional(isolation = Isolation.READ_COMMITTED, rollbackFor = Exception.class)
    public String submit(long quoteId, String terms) {
        Account user = access.account();
        long tenant = user.tenant();
        var selection = mapper.lockSelection(tenant, quoteId).stream()
                .map(row -> new Selection(JsonUtils.parseArray(row.options(), Option.class),
                row.contact(), row.employee())).toList();
        require(selection.size() == 1, "请重新试算报价");
        var selected = selection.get(0);
        String phone = privacy.open(tenant, "contact:" + quoteId, selected.contact()).substring(0, 11);

        // 代客报价须由原开单员工提交，同时复核该员工当前仍有门店权限。
        if (selected.employee() != null) {
            Long storeId = mapper.selectStore(tenant, quoteId);
            require(storeId != null, "报价不存在");
            require(access.requireStaff(storeId).id() == selected.employee(), "开单人已变更");
            user = access.customer(storeId, phone);
        }
        require(phone.equals(access.phone(user.member())), "联系人已变更，请重新试算");
        var rows = mapper.lockQuote(tenant, quoteId, user.member()).stream()
                .map(row -> new Locked(row.customer(), row.store(),
                JsonUtils.parseObject(row.snapshot(), Quote.class), row.valid(),
                row.fee(), row.address())).toList();
        require(rows.size() == 1 && rows.get(0).quote().memberId() == user.member(), "报价不存在");
        Locked locked = rows.get(0);
        var numbers = mapper.selectNumbers(locked.store(), tenant, quoteId, locked.customer(), selected.employee() != null);
        if (!numbers.isEmpty()) {
            if (numbers.size() != 1 || numbers.get(0) == null || numbers.get(0).isBlank()) {
                log.warn("报价转单占位异常，租户 {} 报价 {}", tenant, quoteId);
                throw invalidParamException("报价转单记录异常，请联系门店核对");
            }
            return numbers.get(0);
        }
        require(locked.valid(), "报价已过期，请重新试算");
        require(TERMS.equals(terms), "请阅读并确认当前版本的预订须知");
        var store = catalog.active(locked.store());
        Quote quote = locked.quote();
        Destination point = delivery.open(tenant, quoteId, locked.address());
        catalog.validateTime(store, quote.start(), quote.end(), point != null);
        var rule = delivery.match(tenant, store, point);
        require(java.util.Objects.equals(quote.delivery(), rule)
                && locked.fee() == (rule == null ? 0 : rule.amount(quote.payable())), "配送费已变化，请重新试算");
        validateDriver(user, locked);
        require(mapper.acceptTerms(terms, tenant, quoteId) == 1, "预订条款确认失败");
        require(options(store.id()).containsAll(selected.options()), "增值服务价格已变化，请重新试算");

        // 使用锁内核实的客户与报价占用库存，避免并发下单使用过期信息。
        String number = bookings.reserve(RentalStoreConvert.toStore(store, tenant), quoteId, quote, locked.customer(), point != null,
                locked.fee(), selected.employee(), extras(selected.options(), quote.days().size()));
        require(mapper.insertRevision(selected.employee(), selected.contact(), privacy.index(tenant, "phone", "+86" + phone),
                locked.address(), terms, JsonUtils.toJsonString(selected.options()), tenant, number) == 1, "保存订单初始版本失败");
        return number;
    }

    /** 核对驾驶资质及车型准驾范围。 */
    private void validateDriver(Account user, Locked locked) {
        require(!user.mobile().isBlank(), RESTRICTED);
        validateDates(user.tenant(), locked.customer(), locked.quote());
    }

    /** 校验租期和证件有效期等日期约束。 */
    @Override
    public void validateDates(long tenant, long customer, Quote quote) {
        require(cn.iocoder.yudao.framework.tenant.core.context.TenantContextHolder.getRequiredTenantId() == tenant, RESTRICTED);
        identity.checkDriver(customer, quote.modelId(), quote.start().toLocalDate(), quote.end().toLocalDate());
    }

    /** 按原订单归属和当前状态执行取消。 */
    @Override
    @Transactional(rollbackFor = Exception.class)
    public void cancel(String number, String reason) {
        Account user = access.account();
        var orders = mapper.selectOwned(user.tenant(), user.member(), number);
        require(orders.size() == 1, "订单不存在");
        var order = orders.get(0);
        bookings.close(user.tenant(), order.store(), order.id(), order.customer(), 2, reason);
    }
}
