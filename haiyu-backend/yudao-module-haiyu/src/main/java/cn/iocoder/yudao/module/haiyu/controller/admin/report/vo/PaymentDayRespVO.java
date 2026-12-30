package cn.iocoder.yudao.module.haiyu.controller.admin.report.vo;

import io.swagger.v3.oas.annotations.media.Schema;
import lombok.AllArgsConstructor;
import lombok.Data;
import lombok.NoArgsConstructor;
import org.apache.fesod.sheet.annotation.ExcelIgnoreUnannotated;
import org.apache.fesod.sheet.annotation.ExcelProperty;

import java.math.BigDecimal;

@Schema(description = "管理后台 - 支付收退款日报 Response VO")
@Data
@AllArgsConstructor
@NoArgsConstructor
@ExcelIgnoreUnannotated
public class PaymentDayRespVO {
    @Schema(description = "支付库记账日期")
    @ExcelProperty("支付库记账日期")
    private String day;
    @Schema(description = "收款笔数")
    @ExcelProperty("收款笔数")
    private long paidCount;
    @Schema(description = "成功退款笔数")
    @ExcelProperty("成功退款笔数")
    private long refundCount;
    @Schema(description = "收款（元）")
    @ExcelProperty("收款（元）")
    private BigDecimal paid;
    @Schema(description = "成功退款（元）")
    @ExcelProperty("成功退款（元）")
    private BigDecimal refund;
    @Schema(description = "净收款（元）")
    @ExcelProperty("净收款（元）")
    private BigDecimal net;
}
