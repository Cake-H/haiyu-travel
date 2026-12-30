package cn.iocoder.yudao.module.haiyu.controller.admin.report.vo;

import io.swagger.v3.oas.annotations.media.Schema;
import lombok.AllArgsConstructor;
import lombok.Data;
import lombok.NoArgsConstructor;
import org.apache.fesod.sheet.annotation.ExcelIgnoreUnannotated;
import org.apache.fesod.sheet.annotation.ExcelProperty;

import java.math.BigDecimal;

@Schema(description = "管理后台 - 门店资金日报 Response VO")
@Data
@AllArgsConstructor
@NoArgsConstructor
@ExcelIgnoreUnannotated
public class StoreFundDayRespVO {

    @Schema(description = "门店营业日")
    @ExcelProperty("门店营业日")
    private String day;

    @Schema(description = "币种")
    @ExcelProperty("币种")
    private String currency;

    @Schema(description = "租赁及增值服务净流入（元）")
    @ExcelProperty("租赁及增值服务净流入（元）")
    private BigDecimal income;

    @Schema(description = "租车押金净流入（元）")
    @ExcelProperty("租车押金净流入（元）")
    private BigDecimal rentalDeposit;

    @Schema(description = "违章押金净流入（元）")
    @ExcelProperty("违章押金净流入（元）")
    private BigDecimal violationDeposit;

    @Schema(description = "其中退款流出（元）")
    @ExcelProperty("其中退款流出（元）")
    private BigDecimal refund;

    @Schema(description = "渠道分账净流入（元）")
    @ExcelProperty("渠道分账净流入（元）")
    private BigDecimal sharing;
}
