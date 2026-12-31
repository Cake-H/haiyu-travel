package cn.iocoder.yudao.module.haiyu.controller.admin.fleet.vo;

import io.swagger.v3.oas.annotations.media.Schema;
import lombok.AllArgsConstructor;
import lombok.Data;
import lombok.NoArgsConstructor;
import org.apache.fesod.sheet.annotation.ExcelIgnoreUnannotated;
import org.apache.fesod.sheet.annotation.ExcelProperty;

/** 车辆批量导入 Excel 模板与导入行模型。 */
@Schema(description = "管理后台 - 车辆 Excel 批量导入行 VO")
@Data
@AllArgsConstructor
@NoArgsConstructor
@ExcelIgnoreUnannotated
public class VehicleImportRowVO {

    @ExcelProperty("车型商品 SPU ID")
    private Long spuId;

    @ExcelProperty("车牌号")
    private String plateNo;

    @ExcelProperty("17位车架号VIN")
    private String vin;

    @ExcelProperty("座位数")
    private Integer seats;

    @ExcelProperty("变速箱(1手动2自动)")
    private Integer gearbox;

    @ExcelProperty("能源(1燃油2纯电3混动)")
    private Integer energy;

    @ExcelProperty("准驾车型(如C1)")
    private String licenseClass;
}
