package cn.iocoder.yudao.module.haiyu.api.fulfillment;

import cn.iocoder.yudao.module.haiyu.api.rental.RentalOfferApi.Store;
import jakarta.validation.constraints.DecimalMax;
import jakarta.validation.constraints.DecimalMin;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Size;

import java.math.BigDecimal;

/** 只接受已配置的径向距离档，区域多边形必须另接地图服务。 */
public interface DeliveryFeeApi {

    record Destination(@NotBlank @Size(max = 220) String address,
                              @NotNull @DecimalMin("-90") @DecimalMax("90") BigDecimal latitude,
                              @NotNull @DecimalMin("-180") @DecimalMax("180") BigDecimal longitude) {
    }

    record Rule(long id, String version, long fee, Long freeThreshold) {

        public long amount(long subtotal) {
            return freeThreshold != null && subtotal >= freeThreshold ? 0 : fee;
        }
    }

    Rule match(long tenant, Store store, Destination point);

    byte[] seal(long tenant, long quote, Destination point);

    Destination open(long tenant, long quote, byte[] encoded);
}
