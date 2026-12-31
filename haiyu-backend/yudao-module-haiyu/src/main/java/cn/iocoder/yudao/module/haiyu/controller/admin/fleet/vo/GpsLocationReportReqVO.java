package cn.iocoder.yudao.module.haiyu.controller.admin.fleet.vo;

import io.swagger.v3.oas.annotations.media.Schema;
import jakarta.validation.constraints.DecimalMax;
import jakarta.validation.constraints.DecimalMin;
import jakarta.validation.constraints.Max;
import jakarta.validation.constraints.Min;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Positive;

import java.math.BigDecimal;

@Schema(description = "管理后台 - 上报或校准车辆定位 ReqVO")
public record GpsLocationReportReqVO(
        @Schema(description = "门店 ID") @Positive long storeId,
        @Schema(description = "车辆 ID") @Positive long vehicleId,
        @Schema(description = "纬度") @NotNull @DecimalMin("-90.0") @DecimalMax("90.0") BigDecimal latitude,
        @Schema(description = "经度") @NotNull @DecimalMin("-180.0") @DecimalMax("180.0") BigDecimal longitude,
        @Schema(description = "定位状态：1正常 2过期 3异常") @Min(1) @Max(3) Integer locationStatus) {
}
