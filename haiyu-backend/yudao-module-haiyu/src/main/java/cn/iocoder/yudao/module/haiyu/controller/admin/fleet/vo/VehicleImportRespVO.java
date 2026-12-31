package cn.iocoder.yudao.module.haiyu.controller.admin.fleet.vo;

import io.swagger.v3.oas.annotations.media.Schema;

import java.util.List;

@Schema(description = "管理后台 - 车辆批量导入结果 RespVO")
public record VehicleImportRespVO(
        @Schema(description = "总行数") int total,
        @Schema(description = "成功入库数") int created,
        @Schema(description = "失败明细") List<FailureRow> failures) {

    public record FailureRow(
            @Schema(description = "Excel 行号（含表头从 2 开始）") int rowNo,
            @Schema(description = "车牌号") String plateNo,
            @Schema(description = "失败原因") String reason) {
    }
}
