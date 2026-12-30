package cn.iocoder.yudao.module.haiyu.controller.admin.report.vo;

import io.swagger.v3.oas.annotations.media.Schema;
import lombok.AllArgsConstructor;
import lombok.Data;
import lombok.NoArgsConstructor;
import org.apache.fesod.sheet.annotation.ExcelIgnoreUnannotated;
import org.apache.fesod.sheet.annotation.ExcelProperty;

import java.math.BigDecimal;

@Schema(description = "管理后台 - 门店订单日报 Response VO")
@Data
@AllArgsConstructor
@NoArgsConstructor
@ExcelIgnoreUnannotated
public class StoreOrderDayRespVO {
    @Schema(description = "建单日期（门店当地）")
    @ExcelProperty("建单日期（门店当地）")
    private String day;
    @Schema(description = "建单数")
    @ExcelProperty("建单数")
    private long created;
    @Schema(description = "其中当前已完成")
    @ExcelProperty("其中当前已完成")
    private long completed;
    @Schema(description = "其中当前已取消")
    @ExcelProperty("其中当前已取消")
    private long cancelled;
    @Schema(description = "未取消订单应付（元）")
    @ExcelProperty("未取消订单应付（元）")
    private BigDecimal due;
}
