package cn.iocoder.yudao.module.haiyu.controller.admin.finance.vo;

import io.swagger.v3.oas.annotations.media.Schema;

@Schema(description = "管理后台 - 导入结果")
public record ReconciliationRespVO(
        @Schema(description = "批次编号") long batchId,
        @Schema(description = "导入行数") int imported,
        @Schema(description = "差异数") int differences) {
}
