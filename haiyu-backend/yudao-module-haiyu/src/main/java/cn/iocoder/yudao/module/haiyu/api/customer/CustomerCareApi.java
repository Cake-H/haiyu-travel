package cn.iocoder.yudao.module.haiyu.api.customer;

import jakarta.validation.constraints.Max;
import jakarta.validation.constraints.Min;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Pattern;
import jakarta.validation.constraints.Positive;
import jakarta.validation.constraints.Size;

import java.util.List;

/** 管理客户工单、订单评价、回访及违章记录。 */
public interface CustomerCareApi {

    record Lookup(@Positive long storeId, @NotNull @Pattern(regexp = "1[0-9]{10}") String phone) {}

    record Customer(String nickname, String mobile, boolean qualified, boolean restricted,
                           List<String> orders, int violations, int damage, int invoices, int tickets) {}

    record Review(@NotBlank String number, @Min(1) @Max(5) int service, @Min(1) @Max(5) int vehicle,
                         @Min(1) @Max(5) int store, @Size(max = 500) String content, @Size(max = 80) String tags,
                         @Positive Long photo) {}

    record Follow(@Positive long storeId, @NotBlank String number, @Min(1) @Max(5) int score,
                         @Min(0) @Max(10) int nps, @NotBlank @Size(max = 500) String note) {}

    record Violation(@Positive long storeId, @NotBlank String number, @NotNull java.time.LocalDateTime time,
                            @NotNull java.time.LocalDateTime deadline, @NotBlank @Size(max = 200) String location,
                            @NotBlank @Size(max = 400) String note, @Min(0) @Max(10000000) long fine, @Positive long photo) {}

    record Penalty(String number, String time, String deadline, String location, String note,
                          long fine, long deduction, int status) {}

    record Issue(@Positive long storeId, @Size(max = 40) String number, @Min(1) @Max(3) int type,
                        @NotBlank @Size(max = 1000) String text, @Positive Long photo, boolean fromHelp) {}

    record Ticket(long id, String number, String subject, String text, int type, int status, boolean late,
                         Long assignee, boolean dispatch, String orderNo) {}

    record Log(int actor, int action, String text, String time) {}

    record Reply(@Positive long ticketId, @Positive Long storeId, @Min(1) @Max(4) int action,
                        @Positive Long employee, @NotBlank @Size(max = 1000) String text) {}

    Customer customer(Lookup form);

    void review(Review form);

    void follow(Follow form);

    void violation(Violation form);

    List<Penalty> violations(String number, Long storeId);

    long create(Issue form);

    List<Ticket> tickets(Long storeId);

    List<Log> history(long ticketId, Long storeId);

    void reply(Reply form);

    /** 由首次还车验收事务安排次日回访。 */
    void scheduleFollowUp(long tenant, long order);

    /** 资金域落账或冲正时同步原违章状态。 */
    void recordDeduction(long tenant, long order, long violation, long amount, boolean reverse);

}
