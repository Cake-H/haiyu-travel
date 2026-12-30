package cn.iocoder.yudao.module.haiyu.api.rental;

import cn.iocoder.yudao.module.haiyu.api.fulfillment.DeliveryFeeApi;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Pattern;
import jakarta.validation.constraints.Positive;
import jakarta.validation.constraints.Size;

import java.time.LocalDateTime;
import java.util.List;

/** 处理订单变更试算、申请与后续生效。 */
public interface RentalChangeApi {

    record Proposal(@NotBlank @Size(max = 40) String number, @Positive Long storeId,
                           @NotNull @Pattern(regexp = "DATES|ADDRESS|EXTEND|SWAP|EARLY|CANCEL") String action,
                           LocalDateTime start, LocalDateTime end, @jakarta.validation.Valid DeliveryFeeApi.Destination destination,
                           @Size(max = 300) String reason, Integer revision, Long difference, @Positive Long vehicleId) {

        public Proposal(String number, Long storeId, String action, LocalDateTime start, LocalDateTime end,
                        DeliveryFeeApi.Destination destination, String reason, Integer revision, Long difference) {
            this(number, storeId, action, start, end, destination, reason, revision, difference, null);
        }
    }

    record Result(
            int revision,
            long total,
            long difference,
            long penalty,
            int status,
            String action,
            boolean paid,
            String changeNo,
            String agreement) {
        public Result(int revision, long total, long difference, long penalty, int status, String action) {
            this(revision, total, difference, penalty, status, action, false, null, null);
        }
    }

    List<Result> history(String number, Long storeId);

    Result preview(Proposal form);

    Result submit(Proposal form);

    void effective(long changeId);

    /** 审批通过已支付变更单时预占增量目标日期，防止付款签约窗口被其他订单抢订。 */
    void holdTargetStock(long tenant, long changeId);

    void decline(long tenant, long id, int expected);

    record Withdrawal(@NotBlank @Size(max = 40) String number, @Positive Long storeId,
                      @NotBlank @Size(max = 40) String changeNo) {}

    /** 仅申请人能撤回仍待确认且无外部资金动作的申请。 */
    void withdraw(Withdrawal form);
}
