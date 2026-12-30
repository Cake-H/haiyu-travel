package cn.iocoder.yudao.module.haiyu.api.rental;

import cn.iocoder.yudao.module.haiyu.api.fulfillment.DeliveryFeeApi.Destination;

import java.time.LocalDateTime;
import java.time.ZoneId;
import java.time.ZoneOffset;
import java.time.format.DateTimeFormatter;
import java.util.List;

/** 客户按本人查询，门店作业员只查分配给自己的订单。 */
public interface RentalOrderQueryApi {

    record Order(long id, String number, String name, String store, String address, String phone, String guide,
                        String start, String end, long payable, long deposit, int status, boolean exception,
                        long seconds, boolean cancellable, boolean delivery, long storeId) {
    }

    record Line(String label, String day, long amount) {
    }

    record Event(int status, String time) {
    }

    record Detail(Order order, List<Line> lines, List<Event> events, Destination point,
                         boolean paymentEnabled, long paymentTotal, Boolean qualified, String plate) {
    }

    record Locked(long tenant, long id, long customer, long store, long vehicle, int status, int revision,
                  long payable, long deposit, long quote) {}

    List<Order> list(Long store, String number, Integer status, int page);

    List<Order> search(Long store, String number, Integer status, int page, String filter, int period);

    Locked lock(Long store, String number);

    /** 只读核对本人或授权员工对订单的可见性，不持有数据库行锁。 */
    Locked find(Long store, String number);

    Detail detail(Long store, String number);

    List<cn.iocoder.yudao.module.haiyu.api.rental.OrderAccessApi.Change> history(Long store, String number);

    DateTimeFormatter TIME = DateTimeFormatter.ofPattern("yyyy-MM-dd HH:mm");

    /** 将统一存储的时间转换为门店时区供展示。 */
    public static String local(LocalDateTime utc, String zone) {
        return utc.atOffset(ZoneOffset.UTC).atZoneSameInstant(ZoneId.of(zone)).format(TIME);
    }
}
