package cn.iocoder.yudao.module.haiyu.api.rental;

import java.math.BigDecimal;
import java.time.LocalDateTime;
import java.util.List;

/** 游客可见的营业网点、已上架商品和全租期库存。 */
public interface RentalOfferApi {

    record Media(int type, String url, String hotspots) {}

    record Store(long id, String name, String city, String address, String phone, String guide,
                        BigDecimal latitude, BigDecimal longitude, boolean delivery, String zone, String hours) {}

    record Car(long id, String name, String brand, int seats, int gearbox, int energy,
                      String license, String picture, String gallery, long daily, long deposit, boolean available, String groupName) {
    }

    List<Media> media(long storeId, long vehicleId);

    List<Store> stores();

    Store active(long id);

    void validateTime(Store store, LocalDateTime start, LocalDateTime end, boolean delivery);

    void checkHours(long store, LocalDateTime at, int type);

    List<Car> cars(long storeId, LocalDateTime start, LocalDateTime end);

    List<Car> cars(long storeId, LocalDateTime start, LocalDateTime end, boolean delivery);
}
