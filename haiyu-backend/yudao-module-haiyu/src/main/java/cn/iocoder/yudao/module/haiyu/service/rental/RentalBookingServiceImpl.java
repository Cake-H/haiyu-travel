package cn.iocoder.yudao.module.haiyu.service.rental;

import static cn.iocoder.yudao.framework.common.exception.util.ServiceExceptionUtil.invalidParamException;
import lombok.extern.slf4j.Slf4j;
import cn.iocoder.yudao.framework.common.util.json.JsonUtils;
import cn.iocoder.yudao.framework.security.core.util.SecurityFrameworkUtils;
import cn.iocoder.yudao.module.haiyu.api.customer.CustomerIdentityApi;
import cn.iocoder.yudao.module.haiyu.api.customer.CustomerPrivacyApi;
import cn.iocoder.yudao.module.haiyu.api.finance.SettlementPostingApi;
import cn.iocoder.yudao.module.haiyu.api.rental.RentalOfferApi;
import cn.iocoder.yudao.module.haiyu.dal.dataobject.store.StoreDO;
import cn.iocoder.yudao.module.haiyu.dal.mysql.rental.RentalBookingMapper;
import cn.iocoder.yudao.module.haiyu.service.customer.AssistedCustomerService;
import cn.iocoder.yudao.module.haiyu.service.store.StoreService;
import cn.iocoder.yudao.module.member.api.user.MemberUserApi;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.time.ZoneId;
import java.util.List;
import java.util.UUID;

import static cn.iocoder.yudao.module.haiyu.api.rental.dto.RentalForms.*;
import static cn.iocoder.yudao.module.haiyu.enums.rental.RentalOrderActorEnum.*;
import static cn.iocoder.yudao.module.haiyu.enums.rental.RentalOrderStatusEnum.*;
import static cn.iocoder.yudao.module.haiyu.service.rental.RentalCatalog.require;

/** 管理报价转订单、库存占用与订单取消。 */
@Service
@Slf4j
@RequiredArgsConstructor
public class RentalBookingServiceImpl implements RentalBookingService {

    private static final int DEFAULT_HOLD_MINUTES = 30;
    private static final int INITIAL_STATUS = 0;
    private static final int ORIGIN_MEMBER = 1;
    private static final int ORIGIN_STORE = 2;
    private static final int STORE_PICKUP = 1;
    private static final int HOME_DELIVERY = 2;
    private static final int FIRST_EXTRA_LINE = 1000;
    private static final int DAILY_RENT = 1;
    private static final int SERVICE_FEE = 2;
    private static final int DELIVERY_FEE = 3;
    private static final int DISCOUNT = 8;
    private static final int CHARGE = 1;
    private static final int DEDUCTION = 2;

    private final RentalStockService stockService;
    private final RentalOrderStateService stateService;
    private final RentalCatalog catalog;
    private final RentalPricing pricing;
    private final StoreService stores;
    private final RentalCouponService coupons;
    private final RentalBookingMapper mapper;
    private final SettlementPostingApi posting;
    private final AssistedCustomerService customers;
    private final RentalOfferApi offerApi;
    private final CustomerIdentityApi identityApi;
    private final CustomerPrivacyApi privacyApi;
    private final MemberUserApi memberApi;

    /** 下单时重新检查报价和库存，不能用预览时的可用量作为最终依据。 */
    @Override
    @Transactional(rollbackFor = Exception.class, isolation = org.springframework.transaction.annotation.Isolation.READ_COMMITTED)
    public String book(Action request) {
        var store = catalog.activeStore(request.storeId());
        long tenant = store.getTenantId();
        List<String> snapshots = mapper.lockQuote(tenant, store.getId(), request.id());
        require(!snapshots.isEmpty(), "报价不存在");
        Quote quote = JsonUtils.parseObject(snapshots.get(0), Quote.class);
        List<String> existing = mapper.lockExisting(tenant, request.id(), store.getId(), quote.memberId());

        // 报价已转单时返回原订单号，重复提交不再占用库存和优惠券。
        if (!existing.isEmpty()) {
            if (existing.size() != 1 || existing.get(0) == null || existing.get(0).isBlank()) {
                log.warn("报价转单占位异常，租户 {} 报价 {}", tenant, request.id());
                throw invalidParamException("报价转单记录异常，请联系门店核对");
            }
            return existing.get(0);
        }
        require(mapper.isValid(tenant, request.id()), "报价已过期，请重新试算");
        var offerStore = offerApi.active(store.getId());
        offerApi.validateTime(offerStore, quote.start(), quote.end(), false);
        long customer = customers.resolve(store.getId(), quote.memberId());
        identityApi.checkDriver(customer, quote.modelId(), quote.start().toLocalDate(), quote.end().toLocalDate());
        return doReserve(store, request.id(), quote, null, false, 0, null, List.of());
    }

    /** 已锁定并校验报价，库存、优惠和押金随订单一并提交。 */
    @Override
    @Transactional(rollbackFor = Exception.class)
    public String reserve(StoreDO store, long quoteId, Quote quote, Long owner, boolean delivery, long deliveryCent,
                          Long employee, List<Extra> extras) {
        return doReserve(store, quoteId, quote, owner, delivery, deliveryCent, employee, extras);
    }

    /** 订单落库与库存/优惠/押金原子提交内部实现，消除同类 @Transactional 自调用。 */
    private String doReserve(StoreDO store, long quoteId, Quote quote, Long owner, boolean delivery, long deliveryCent,
                             Long employee, List<Extra> extras) {
        long tenant = store.getTenantId();
        boolean mobile = owner != null;
        Request input = new Request(store.getId(), quote.vehicleId(), quote.memberId(), quote.start(), quote.end(), quote.couponId());
        require(quote.equals(pricing.calculate(store, input, true).withDelivery(quote.delivery())), "费率已变化，请重新试算");
        long customer = mobile ? owner : customers.resolve(store.getId(), quote.memberId());
        long deposits = Math.addExact(quote.deposit(), quote.violation());
        long payable = Math.addExact(quote.payable(), deliveryCent);
        for (Extra extra : extras) {
            payable = Math.addExact(payable, extra.amount());
        }
        int status = payable == 0 && deposits == 0 ? AWAITING_SIGNATURE.getStatus() : UNPAID.getStatus();
        String number = "R" + UUID.randomUUID().toString().replace("-", "");
        ZoneId zone = ZoneId.of(store.getTimeZone());
        var orderKey = new RentalBookingMapper.GeneratedKey();
        Integer configured = mapper.selectHoldMinutes(tenant, store.getId());
        int holdMinutes = configured == null ? DEFAULT_HOLD_MINUTES : configured;
        require(holdMinutes > 0, "请核对订单占用时长");
        require(mapper.insertOrder(holdMinutes, tenant, number, customer, store.getId(), quote.modelId(), quote.vehicleId(),
                mobile && employee == null ? ORIGIN_MEMBER : ORIGIN_STORE, delivery ? HOME_DELIVERY : STORE_PICKUP,
                RentalPricing.utc(quote.start(), zone),
                RentalPricing.utc(quote.end(), zone), status, payable, deposits, quoteId, orderKey) == 1
                && orderKey.getId() != null, "创建订单失败");
        long order = orderKey.getId();
        var dates = RentalPricing.occupied(quote.start(), quote.end());
        stockService.reserve(tenant, order, dates);
        if (quote.couponId() != null) {
            coupons.use(quote.memberId(), quote.couponId(), order);
        }
        addLines(tenant, order, quote, deliveryCent, 1);
        int line = FIRST_EXTRA_LINE;
        for (Extra extra : extras) {
            require(mapper.insertExtra(tenant, order, ++line, extra.id(), extra.amount(), extra.name()) == 1, "写入订单费用明细失败");
        }
        posting.openDeposits(tenant, store.getId(), order, quote.deposit(), quote.violation());
        boolean self = mobile && employee == null;
        Long actor = employee != null ? employee : mobile ? customer : SecurityFrameworkUtils.getLoginUserId();
        if (!mobile) {
            var member = memberApi.getUser(quote.memberId());
            String phone = member != null && member.getMobile() != null ? member.getMobile().trim() : "";
            require(!phone.isBlank(), "会员手机号缺失，无法创建代客订单");
            String normalized = phone.startsWith("+") ? phone : "+86" + phone;
            byte[] contactCipher = privacyApi.seal(tenant, "contact:" + quoteId, phone + "|");
            byte[] contactDigest = privacyApi.index(tenant, "phone", normalized);
            require(mapper.insertInitialRevision(tenant, order, quoteId, actor, contactCipher, contactDigest,
                    quote.vehicleId(), payable, deposits) == 1, "保存代客订单初始版本失败");
        }
        stateService.record(tenant, order, INITIAL_STATUS, status, actor,
                self ? CUSTOMER.getCode() : STAFF.getCode(), self ? "小程序自助预订" : "门店代客预订");
        return number;
    }

    /** 按报价版本写入费用明细和优惠抵扣。 */
    @Override
    public void addLines(long tenant, long order, Quote q, long deliveryCent, int revision) {
        int line = 0;
        for (Day day : q.days()) {
            require(mapper.insertFee(tenant, order, revision, ++line, DAILY_RENT, CHARGE, day.date(), null, day.price(), "日租金") == 1, "写入订单费用明细失败");
            if (day.free()) {
                require(mapper.insertFee(tenant, order, revision, ++line, DISCOUNT, DEDUCTION, day.date(), null, day.price(), "免租") == 1, "写入订单费用明细失败");
            }
        }
        if (q.service() > 0) {
            require(mapper.insertFee(tenant, order, revision, ++line, SERVICE_FEE, CHARGE, null, null, q.service(), "基础服务费") == 1, "写入订单费用明细失败");
        }
        if (deliveryCent > 0) {
            require(mapper.insertFee(tenant, order, revision, ++line, DELIVERY_FEE, CHARGE, null, null, deliveryCent, "送车上门") == 1, "写入订单费用明细失败");
        }
        if (q.coupon() > 0) {
            require(mapper.insertFee(tenant, order, revision, ++line, DISCOUNT, DEDUCTION, null, q.couponId(), q.coupon(), "会员优惠券") == 1, "写入订单费用明细失败");
        }
    }

    /** 核对取消条件并释放未生效订单占用。 */
    @Override
    @Transactional(rollbackFor = Exception.class)
    public void cancel(Action form) {
        long tenant = stores.getStore(form.storeId()).getTenantId();
        doClose(tenant, form.storeId(), form.id(), SecurityFrameworkUtils.getLoginUserId(), STAFF.getCode(), "门店取消预订");
    }

    /** 处理到期未支付订单，防止提前释放在途资源。 */
    @Override
    @Transactional(rollbackFor = Exception.class)
    public void expire(long tenant, long store, long id) {
        doClose(tenant, store, id, null, SYSTEM.getCode(), "超时未付款");
    }

    /** 关闭订单并同步处理库存、优惠及押金。 */
    @Override
    @Transactional(rollbackFor = Exception.class)
    public void close(long tenant, long store, long id, Long actor, int actorType, String reason) {
        doClose(tenant, store, id, actor, actorType, reason);
    }

    /** 订单关闭与库存/押金/优惠释放内部实现，消除同类 @Transactional 自调用。 */
    private void doClose(long tenant, long store, long id, Long actor, int actorType, String reason) {
        var states = mapper.lockCancelable(tenant, store, id, actorType, actor);
        require(!states.isEmpty(), "预订不存在");
        int state = states.get(0);
        if (state == CANCELLED.getStatus() || (actor == null && state != UNPAID.getStatus())) {
            return;
        }
        require(state == UNPAID.getStatus() || state == AWAITING_SIGNATURE.getStatus(), "当前订单已进入履约，请走退改流程");
        int version = stateService.lockVersion(tenant, id, state);
        int changed = mapper.cancel(tenant, id, state, actor == null ? 0 : 1, version);
        require(changed == 1, "订单已签约、已发起收款或押金已处理，请先核对");
        stockService.release(tenant, id, state == UNPAID.getStatus());
        posting.cancelDeposits(tenant, id);
        returnCoupons(tenant, id);
        stateService.record(tenant, id, state, CANCELLED.getStatus(), actor, actorType, reason);
    }

    /** 取消订单时归还已占用的优惠券，避免优惠权益滞留；已软删客户安全跳过防止拆箱 NPE。 */
    @Override
    public void returnCoupons(long tenant, long id) {
        for (var coupon : mapper.selectCoupons(tenant, id)) {
            if (coupon.member() != null) {
                coupons.release(coupon.member(), coupon.id(), id);
            }
        }
    }
}
