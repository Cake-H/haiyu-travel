package cn.iocoder.yudao.module.haiyu.service.rental;

import cn.iocoder.yudao.module.haiyu.api.customer.CustomerAccessApi;
import cn.iocoder.yudao.module.haiyu.api.fulfillment.DeliveryFeeApi.Destination;
import cn.iocoder.yudao.module.haiyu.api.fulfillment.DeliveryFeeApi;
import cn.iocoder.yudao.module.haiyu.api.rental.RentalOrderQueryApi;
import cn.iocoder.yudao.module.haiyu.dal.mysql.rental.RentalOrderQueryMapper;
import cn.iocoder.yudao.module.haiyu.dal.mysql.report.StoreBusinessDay;
import lombok.RequiredArgsConstructor;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.time.LocalDateTime;
import java.time.ZoneId;
import java.util.List;

import static cn.iocoder.yudao.module.haiyu.api.rental.RentalOrderQueryApi.local;
import static cn.iocoder.yudao.module.haiyu.service.rental.RentalCatalog.require;

/** 客户按本人查询，门店作业员只查分配给自己的订单。 */
@Service
@RequiredArgsConstructor
@Transactional(readOnly = true)
public class RentalOrderQueryServiceImpl implements RentalOrderQueryApi {

    private final CustomerAccessApi access;
    private final DeliveryFeeApi delivery;
    private final RentalOrderQueryMapper mapper;
    private final cn.iocoder.yudao.module.haiyu.api.rental.OrderAccessApi orderAccess;
    @Value("${yudao.pay.transactions-enabled:false}")
    private boolean transactionsEnabled;

    /** 按调用身份筛选客户订单或门店订单。 */
    @Override
    public List<Order> list(Long store, String number, Integer status, int page) {
        return search(store, number, status, page, null, 0);
    }

    /** 合并手机号、车牌、时段与员工分派条件，筛选不能扩大授权。 */
    @Override
    public List<Order> search(Long store, String number, Integer status, int page, String filter, int period) {
        var account = access.account();
        var staff = store == null ? null : access.requireStaff(store);

        // 普通员工按分派记录筛选，调度员按门店筛选，客户走本人订单条件。
        Long employee = staff == null || staff.dispatcher() ? null : staff.id();
        String query = filter == null ? "" : filter.trim();
        boolean mobile = query.matches("1[0-9]{10}");
        Long customer = mobile && store != null ? access.customer(store, query).member() : null;
        boolean plate = !mobile && !query.isBlank();
        LocalDateTime from = null;
        LocalDateTime until = null;
        if (store != null && period > 0) {
            ZoneId zone = ZoneId.of(mapper.selectZone(account.tenant(), store));
            var today = java.time.LocalDate.now(zone);
            var day = period == 7 ? today.with(java.time.DayOfWeek.MONDAY) : today;
            // 使用 StoreBusinessDay 按当地午夜兼容夏令时计算 UTC 边界，避免 DST 切换日抛出异常。
            from = StoreBusinessDay.of(day, zone).start();
            until = StoreBusinessDay.of(day.plusDays(period), zone).start();
        }
        return mapper.selectOrders(account.tenant(), number, status, customer, plate, query, period, until, from, store,
                account.member(), employee, (page - 1L) * 30).stream()
                .map(row -> new Order(row.id(), row.number(), row.name(),
                row.store(), row.address(), row.phone(), row.guide(),
                local(row.start(), row.zone()),
                local(row.end(), row.zone()), row.payable(), row.deposit(),
                row.status(), row.exception(), row.seconds(),
                store == null && row.canCancel() == 1 && row.status() == 1,
                row.pickup() == 2, row.storeId())).toList();
    }

    /** 修改订单前锁定记录，后续判断应使用锁内读取的状态。 */
    @Override
    @Transactional(rollbackFor = Exception.class)
    public Locked lock(Long store, String number) {
        access.account();
        var row = orderAccess.lock(store, number);
        return new Locked(row.tenant(), row.id(), row.customer(), row.store(), row.vehicle(), row.status(),
                row.revision(), row.payable(), row.deposit(), row.quote());
    }

    /** 只读读取本人或授权门店可见订单核心状态，不持有主单行锁。 */
    @Override
    @Transactional(readOnly = true)
    public Locked find(Long store, String number) {
        access.account();
        var row = orderAccess.find(store, number);
        return new Locked(row.tenant(), row.id(), row.customer(), row.store(), row.vehicle(), row.status(),
                row.revision(), row.payable(), row.deposit(), row.quote());
    }

    /** 读取订单费用及状态轨迹，仅在允许的场景展示配送位置。 */
    @Override
    public Detail detail(Long store, String number) {
        var orders = list(store, number, null, 1);
        require(orders.size() == 1, "订单不存在或无权查看");
        Order order = orders.get(0);
        long tenant = access.account().tenant();
        var lines = mapper.selectLines(tenant, order.id()).stream()
                .map(row -> new Line(row.label(), row.day(),
                row.direction() == 2 ? -row.amount() : row.amount())).toList();
        var events = mapper.selectEvents(order.storeId(), tenant, order.id()).stream()
                .map(row -> new Event(row.status(), local(row.time(),
                row.zone()))).toList();
        Destination point = null;
        if (order.delivery() && (store == null || order.status() == 3)) {
            var points = mapper.selectAddress(tenant, order.id()).stream()
                .map(row -> delivery.open(tenant, row.quote(), row.address())).toList();
            point = points.isEmpty() ? null : points.get(0);
        }
        Boolean qualified = null;
        String plate = null;
        if (store != null) {
            var rows = mapper.selectDriver(tenant, order.id(), store);
            if (!rows.isEmpty()) {
                var customer = rows.get(0);
                qualified = access.qualified(new CustomerAccessApi.Account(tenant, customer.member(), "", ""));
                plate = customer.plate();
            }
        }
        return new Detail(order, lines, events, point, transactionsEnabled && order.cancellable()
                && order.seconds() > 0, Math.addExact(order.payable(), order.deposit()), qualified, plate);
    }

    /** 复查会员状态后从核心模块只读读取可见订单的变更及回执进度。 */
    @Override
    @Transactional(readOnly = true)
    public List<cn.iocoder.yudao.module.haiyu.api.rental.OrderAccessApi.Change> history(Long store, String number) {
        access.account();
        return orderAccess.history(store, number);
    }
}
