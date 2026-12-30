package cn.iocoder.yudao.module.haiyu.api.rental;

import cn.iocoder.yudao.module.haiyu.api.fulfillment.DeliveryFeeApi.Destination;
import cn.iocoder.yudao.module.haiyu.api.rental.dto.RentalForms.Extra;
import cn.iocoder.yudao.module.haiyu.api.rental.dto.RentalForms.Quote;
import jakarta.validation.Valid;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Pattern;
import jakarta.validation.constraints.Positive;
import jakarta.validation.constraints.Size;

import java.time.LocalDateTime;
import java.util.List;

/** 报价所有权取自当前会员，提交时再次校验资质、配送和库存。 */
public interface RentalReservationApi {

    record Option(long id, String name, long price, boolean daily, String description) {}

    record Selection(List<Option> options, byte[] contact, Long employee) {}

    record Estimate(@Positive long storeId, @Positive long vehicleId, @NotNull LocalDateTime start,
                           @NotNull LocalDateTime end, @Positive Long couponId, @Valid Destination destination,
                           @Size(max = 20) List<@NotNull @Positive Long> options, @Size(max = 40) String contact,
                           @Pattern(regexp = "1[0-9]{10}") String customerPhone) {
    }

    record Offer(
            long quoteId,
            Quote quote,
            long deliveryCent,
            long payableCent,
            String terms,
            List<Extra> extras) {
    }

    record Voucher(long id, String name) {}

    List<Voucher> vouchers();

    List<Option> options(long storeId);

    Offer estimate(Estimate form);

    String submit(long quoteId, String terms);

    void cancel(String number, String reason);

    List<Extra> extras(List<Option> options, int days);

    void validateDates(long tenant, long customer, Quote quote);
}
