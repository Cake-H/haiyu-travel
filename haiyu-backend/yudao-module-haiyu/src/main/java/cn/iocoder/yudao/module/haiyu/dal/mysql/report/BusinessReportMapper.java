package cn.iocoder.yudao.module.haiyu.dal.mysql.report;

import org.apache.ibatis.annotations.Mapper;
import org.apache.ibatis.annotations.Param;

import java.math.BigDecimal;
import java.time.LocalDateTime;
import java.util.List;

/** 只读投影，范围和记账口径由报表服务校验。 */
@Mapper
public interface BusinessReportMapper {

    record OrderTotals(String day, long created, long completed, long cancelled, BigDecimal dueCent, long invalidCurrency) {
    }

    record PaymentTotals(String day, long paidCount, long refundCount, BigDecimal paidCent, BigDecimal refundCent) {
    }

    /** 按门店日汇总应付分和异常币种数量，聚合时核对授权组织和时区。 */
    List<OrderTotals> selectOrders(@Param("tenant") long tenant, @Param("store") long store,
                                 @Param("org") long org, @Param("zone") String zone,
                                @Param("start") LocalDateTime start, @Param("end") LocalDateTime end,
                                @Param("days") List<StoreBusinessDay> days);

    /** 成功记录缺失日期时不能归入任何日报。 */
    boolean hasUndatedPayments(@Param("tenant") long tenant);

    /** 本租户渠道成功日收退款总额，单位为分。 */
    List<PaymentTotals> selectPayments(@Param("tenant") long tenant,
                                    @Param("start") LocalDateTime start, @Param("end") LocalDateTime end);

    record FundTotals(String day, String currency, BigDecimal incomeCent, BigDecimal rentalDepositCent,
                      BigDecimal violationDepositCent, BigDecimal refundCent, BigDecimal sharingCent, long invalidEntries) {
    }

    /** 单店只读投影，金额为分，UTC 记账时间按门店日界归组。 */
    List<FundTotals> selectFunds(@Param("tenant") long tenant, @Param("store") long store,
                                 @Param("org") long org, @Param("zone") String zone,
                                 @Param("start") LocalDateTime start, @Param("end") LocalDateTime end,
                                 @Param("days") List<StoreBusinessDay> days);
}
