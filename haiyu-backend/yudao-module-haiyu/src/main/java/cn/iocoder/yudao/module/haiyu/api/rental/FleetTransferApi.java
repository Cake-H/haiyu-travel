package cn.iocoder.yudao.module.haiyu.api.rental;

import jakarta.validation.constraints.Max;
import jakarta.validation.constraints.Min;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Positive;
import jakarta.validation.constraints.Size;

import java.util.List;

/** 跨门店调拨申请、复核与交车。 */
public interface FleetTransferApi {

    record Application(@Positive long storeId, @Positive long vehicleId, @Positive long destination,
                              @NotBlank @Size(max = 400) String reason,
                              @NotNull java.time.LocalDateTime start, @NotNull java.time.LocalDateTime end) {}

    record Transfer(long id, long vehicle, String plate, long source, long destination, int status,
                           String reason, String start, String end) {}

    record Decision(@Positive long storeId, @Positive long transferId, @Min(2) @Max(5) int next) {}

    List<Transfer> pending(long storeId);

    void apply(Application form);

    void process(Decision form);
}
