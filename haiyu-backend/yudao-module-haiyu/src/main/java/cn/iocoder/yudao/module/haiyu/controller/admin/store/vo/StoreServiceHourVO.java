package cn.iocoder.yudao.module.haiyu.controller.admin.store.vo;

import io.swagger.v3.oas.annotations.media.Schema;
import jakarta.validation.constraints.Max;
import jakarta.validation.constraints.Min;
import jakarta.validation.constraints.NotNull;

@Schema(description = "管理后台 - 门店营业与服务时段 VO")
public record StoreServiceHourVO(
        @Schema(description = "主键编号") Long id,
        @Schema(description = "时段类型：1营业 2取车 3还车 4配送") @NotNull @Min(1) @Max(4) Integer serviceType,
        @Schema(description = "周几：1-7") @NotNull @Min(1) @Max(7) Integer weekdayNo,
        @Schema(description = "起始分钟 0-1439") @NotNull @Min(0) @Max(1439) Integer startMinute,
        @Schema(description = "结束分钟 1-1440") @NotNull @Min(1) @Max(1440) Integer endMinute) {
}
