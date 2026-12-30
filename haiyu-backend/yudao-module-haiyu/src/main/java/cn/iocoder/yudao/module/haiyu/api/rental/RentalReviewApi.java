package cn.iocoder.yudao.module.haiyu.api.rental;

import jakarta.validation.constraints.*;

import java.io.IOException;
import java.util.List;

/** 后台处理订单变更、事故及退款审核。 */
public interface RentalReviewApi {

    record Review(@Positive long storeId, @Positive long id, @NotBlank @Size(max = 240) String reason,
                         @PositiveOrZero @Max(100000000) long charge) {}

    record Rate(@Positive long storeId, @PositiveOrZero @Max(10000000) long hourly,
                       @PositiveOrZero @Max(100000000) long cap, @PositiveOrZero @Max(1000000) long energy,
                       @PositiveOrZero @Max(1000000) long includedKm, @PositiveOrZero @Max(1000000) long excessKm) {}

    record Tier(@NotNull @Min(0) @Max(87600) Integer hours, @NotNull @Min(0) @Max(10000) Integer basisPoints) {}

    record Cancellation(@Positive long storeId, @NotEmpty @Size(max = 20)
            List<@NotNull @jakarta.validation.Valid Tier> tiers) {}

    record Template(@Positive long storeId, @Positive long modelId, @NotBlank @Size(max = 64) String reference,
                           @NotBlank @Size(max = 8000) String text) {}

    record Configuration(String rates, List<TemplateRow> models, String tiers) {}

    enum Kind { HANDOVER, INCIDENT, INVOICE, CHANGE, REFUND }

    void cancellation(Cancellation form);

    Configuration configuration(long store);

    List<ReviewRow> list(long store, Kind kind, long after);

    byte[] photo(long store, long id, int slot) throws IOException;

    void operate(Review form, Kind kind);

    void decline(Review form);

    void apply(Review form);

    void rates(Rate form);

    void template(Template form);
    public record TemplateRow(Long id, String name, String ref, String terms) {
    }

    public record ReviewRow(Long id, String number, Integer status, String detail) {
    }

    void returnHandover(Review form);
}
