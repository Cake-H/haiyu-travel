package cn.iocoder.yudao.module.haiyu.controller.admin.report;

import cn.iocoder.yudao.framework.apilog.core.annotation.ApiAccessLog;
import cn.iocoder.yudao.framework.common.pojo.CommonResult;
import cn.iocoder.yudao.framework.excel.core.util.ExcelUtils;
import cn.iocoder.yudao.module.haiyu.controller.admin.report.vo.PaymentDayRespVO;
import cn.iocoder.yudao.module.haiyu.controller.admin.report.vo.StoreFundDayRespVO;
import cn.iocoder.yudao.module.haiyu.controller.admin.report.vo.StoreOrderDayRespVO;
import cn.iocoder.yudao.module.haiyu.service.report.BusinessReportService;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.tags.Tag;
import jakarta.servlet.http.HttpServletResponse;
import jakarta.validation.constraints.Positive;
import lombok.RequiredArgsConstructor;
import org.springframework.format.annotation.DateTimeFormat;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.validation.annotation.Validated;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

import java.io.IOException;
import java.time.LocalDate;
import java.util.List;

import static cn.iocoder.yudao.framework.apilog.core.enums.OperateTypeEnum.EXPORT;
import static cn.iocoder.yudao.framework.common.pojo.CommonResult.success;
import static org.springframework.format.annotation.DateTimeFormat.ISO.DATE;

/** 管理后台 - 经营报表。 */
@Tag(name = "管理后台 - 经营报表")
@RestController
@RequestMapping("/haiyu/reports")
@Validated
@RequiredArgsConstructor
public class BusinessReportController {

    private final BusinessReportService reports;

    /** 门店订单日报。 */
    @Operation(summary = "门店订单日报")
    @GetMapping("/orders")
    @PreAuthorize("@ss.hasPermission('haiyu:report:orders') and @ss.hasPermission('haiyu:store:query')")
    public CommonResult<List<StoreOrderDayRespVO>> orders(@RequestParam @Positive long storeId,
            @RequestParam @DateTimeFormat(iso = DATE) LocalDate start,
            @RequestParam @DateTimeFormat(iso = DATE) LocalDate end) {
        return success(reports.orders(storeId, start, end));
    }

    /** 导出订单日报。 */
    @Operation(summary = "导出订单日报")
    @GetMapping("/orders/export")
    @PreAuthorize("@ss.hasPermission('haiyu:report:orders') and @ss.hasPermission('haiyu:store:query')")
    @ApiAccessLog(operateType = EXPORT)
    public void exportOrders(@RequestParam @Positive long storeId,
            @RequestParam @DateTimeFormat(iso = DATE) LocalDate start,
            @RequestParam @DateTimeFormat(iso = DATE) LocalDate end,
            HttpServletResponse response) throws IOException {
        ExcelUtils.write(response, "门店订单日报.xlsx", "门店订单", StoreOrderDayRespVO.class,
                reports.orders(storeId, start, end));
    }

    /** 支付日报。 */
    @Operation(summary = "支付日报")
    @GetMapping("/payments")
    @PreAuthorize("@ss.hasPermission('haiyu:report:payment') and @ss.hasPermission('pay:order:query')"
            + " and @ss.hasPermission('pay:refund:query')")
    public CommonResult<List<PaymentDayRespVO>> payments(@RequestParam @DateTimeFormat(iso = DATE) LocalDate start,
            @RequestParam @DateTimeFormat(iso = DATE) LocalDate end) {
        return success(reports.payments(start, end));
    }

    /** 导出支付日报。 */
    @Operation(summary = "导出支付日报")
    @GetMapping("/payments/export")
    @PreAuthorize("@ss.hasPermission('haiyu:report:payment') and @ss.hasPermission('pay:order:query')"
            + " and @ss.hasPermission('pay:refund:query')")
    @ApiAccessLog(operateType = EXPORT)
    public void exportPayments(@RequestParam @DateTimeFormat(iso = DATE) LocalDate start,
            @RequestParam @DateTimeFormat(iso = DATE) LocalDate end,
            HttpServletResponse response) throws IOException {
        ExcelUtils.write(response, "支付收退款日报.xlsx", "支付收退款", PaymentDayRespVO.class,
                reports.payments(start, end));
    }

    /** 按授权门店和当地营业日读取经营账。 */
    @Operation(summary = "门店资金日报")
    @GetMapping("/funds")
    @PreAuthorize("@ss.hasPermission('haiyu:report:funds') and @ss.hasPermission('haiyu:store:query')")
    public CommonResult<List<StoreFundDayRespVO>> funds(@RequestParam @Positive long storeId,
            @RequestParam @DateTimeFormat(iso = DATE) LocalDate start,
            @RequestParam @DateTimeFormat(iso = DATE) LocalDate end) {
        return success(reports.funds(storeId, start, end));
    }

    /** 导出时再次核验门店范围，另需资金导出权限。 */
    @Operation(summary = "导出门店资金日报")
    @GetMapping("/funds/export")
    @PreAuthorize("@ss.hasPermission('haiyu:report:funds') and @ss.hasPermission('haiyu:store:query')"
            + " and @ss.hasPermission('haiyu:report:funds-export')")
    @ApiAccessLog(operateType = EXPORT)
    public void exportFunds(@RequestParam @Positive long storeId,
            @RequestParam @DateTimeFormat(iso = DATE) LocalDate start,
            @RequestParam @DateTimeFormat(iso = DATE) LocalDate end,
            HttpServletResponse response) throws IOException {
        ExcelUtils.write(response, "门店资金日报.xlsx", "门店资金", StoreFundDayRespVO.class,
                reports.exportFunds(storeId, start, end));
    }
}
