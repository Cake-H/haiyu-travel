package cn.iocoder.yudao.module.haiyu.controller.admin.fleet.vo;

import io.swagger.v3.oas.annotations.media.Schema;
import jakarta.validation.constraints.Max;
import jakarta.validation.constraints.Min;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Positive;
import jakarta.validation.constraints.Size;

import java.time.LocalDate;

@Schema(description = "管理后台 - 保存车辆证照 ReqVO")
public record VehicleDocSaveReqVO(
        @Schema(description = "证照编号，新增为空") Long id,
        @Schema(description = "门店 ID") @Positive long storeId,
        @Schema(description = "车辆 ID") @Positive long vehicleId,
        @Schema(description = "证照类型：1行驶证 2保险 3年检 4营运证") @NotNull @Min(1) @Max(4) Integer docType,
        @Schema(description = "证照号") @Size(max = 80) String docNo,
        @Schema(description = "证照文件 ID") @Positive Long fileId,
        @Schema(description = "签发日期") LocalDate issuedDate,
        @Schema(description = "到期日期") @NotNull LocalDate expireDate,
        @Schema(description = "状态：1有效 2失效") @NotNull @Min(1) @Max(2) Integer status) {
}
