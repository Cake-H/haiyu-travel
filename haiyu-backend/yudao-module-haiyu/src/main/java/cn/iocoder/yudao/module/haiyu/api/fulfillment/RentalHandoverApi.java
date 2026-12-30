package cn.iocoder.yudao.module.haiyu.api.fulfillment;

import jakarta.validation.constraints.*;

import java.io.IOException;
import java.math.BigDecimal;
import java.util.List;

/** 交接码绑定订单、门店、客户、任务与方向。核销、证据、车辆和订单在同一事务落库。 */
public interface RentalHandoverApi {

    record Form(@Positive long storeId, @Positive long taskId,
                       @NotBlank @Pattern(regexp = "[a-f0-9]{32}") String token,
                       @NotNull @Digits(integer = 9, fraction = 3) @PositiveOrZero BigDecimal mileage,
                       @NotNull @Min(0) @Max(100) Integer energy, @NotBlank @Size(max = 300) String checklist,
                       @NotNull @Size(min = 6, max = 6) List<@NotNull @Positive Long> photos) {
    }

    String issue(String number);

    String qr(String token) throws IOException, com.google.zxing.WriterException;

    void confirm(Form form);

    /** 原客户为被退回的任务重新确认。 */
    String issueCorrection(String number, long task);
}
