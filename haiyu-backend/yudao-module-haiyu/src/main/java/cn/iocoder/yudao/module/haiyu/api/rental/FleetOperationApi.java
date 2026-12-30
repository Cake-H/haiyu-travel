package cn.iocoder.yudao.module.haiyu.api.rental;

import jakarta.validation.constraints.Max;
import jakarta.validation.constraints.Min;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Pattern;
import jakarta.validation.constraints.Positive;
import jakarta.validation.constraints.Size;

import java.util.List;

/** 车辆停运、维修及钥匙领还。 */
public interface FleetOperationApi {

    record Vehicle(@Positive long storeId, @Positive long vehicleId) {}

    record RecordForm(
            @Positive long storeId,
            @Positive long vehicleId,
            @NotBlank @Size(max = 64) String nonce,

                             @Pattern(regexp = "SERVICE|ENGINE|TIRE|ELECTRIC|BODY|OTHER") @NotNull String category,
                             @NotBlank @Size(max = 400) String notes, boolean suspend, @Positive long photo,
                             boolean clean, boolean energy, boolean safe) {}

    record Key(@Positive long storeId, @Positive long vehicleId, @NotBlank @Size(max = 40) String code,
                      boolean issue, @Min(0) @Max(10000000) long deposit) {}

    record Fault(long id, String category, int status, String notes, boolean suspended, long minutes) {}

    record Maintenance(@Positive long storeId, @Positive long vehicleId, @Positive long id) {}

    List<Fault> faults(long store, long vehicle);

    void maintain(Maintenance form);

    void register(RecordForm form);

    void restore(Vehicle form);

    void key(Key form);
}
