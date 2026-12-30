package cn.iocoder.yudao.module.haiyu.api.finance;

import java.math.BigDecimal;
import java.util.List;

/** 还车结算契约，所有金额均为分。 */
public interface RentalSettlementApi {

    record Calculation(String number, long storeId) {}
    record Confirmation(String number, int revision) {}
    record Dispute(String number, long actionId,
                          String reason) {}
    record Evidence(String number, int type, String mileage, int energy, String time, int status) {}
    @com.fasterxml.jackson.annotation.JsonIgnoreProperties("returnRate")
    record Amount(int revision, long rent, long overdue, long energy, long mileage, long damage, long paid,
                         long due, long difference, int hours, int lost, BigDecimal distance) {}
    record Deposit(int type, long amount, int status) {}
    record Action(long id, long amount, int status, String reason, boolean disputed) {}
    record Summary(List<Evidence> evidence, List<Deposit> deposits, List<Action> charges, Amount amount,
                          int status, List<Deposit> refunds) {}

    Summary summary(String number, Long storeId);

    Amount calculate(Calculation form);

    void confirm(Confirmation form);

    void dispute(Dispute form);
}
