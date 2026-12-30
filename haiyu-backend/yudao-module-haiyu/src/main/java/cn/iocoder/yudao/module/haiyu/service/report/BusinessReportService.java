package cn.iocoder.yudao.module.haiyu.service.report;

import cn.iocoder.yudao.module.haiyu.controller.admin.report.vo.PaymentDayRespVO;
import cn.iocoder.yudao.module.haiyu.controller.admin.report.vo.StoreFundDayRespVO;
import cn.iocoder.yudao.module.haiyu.controller.admin.report.vo.StoreOrderDayRespVO;

import java.time.LocalDate;
import java.util.List;

/** 门店按营业日汇总；资金沿用支付库记账日期。 */
public interface BusinessReportService {

    /** 汇总门店当地营业日内的订单情况。 */
    List<StoreOrderDayRespVO> orders(long storeId, LocalDate start, LocalDate end);

    /** 按支付记账口径汇总资金，避免与订单营业日混算。 */
    List<PaymentDayRespVO> payments(LocalDate start, LocalDate end);

    /** 按门店营业日和币种汇总经营流水，退款已包含在各科目净额内。 */
    List<StoreFundDayRespVO> funds(long storeId, LocalDate start, LocalDate end);

    /** AJ 元数据和取数共用套餐检查，支付日报还要求全租户数据范围。 */
    boolean canReadPayments();

    /** 订单数据集的套餐资格，实际门店由查询入口另行核对。 */
    boolean canReadOrders();

    /** 额外核验下载动作套餐资格，复用资金查询范围和分币种口径。 */
    List<StoreFundDayRespVO> exportFunds(long storeId, LocalDate start, LocalDate end);
}
