package cn.iocoder.yudao.module.haiyu.controller.admin.fleet.vo;

import io.swagger.v3.oas.annotations.media.Schema;

import java.time.LocalDate;

@Schema(description = "管理后台 - 车辆证照及到期预警 RespVO")
public record VehicleDocRespVO(
        @Schema(description = "证照 ID") Long id,
        @Schema(description = "车辆 ID") Long vehicleId,
        @Schema(description = "车牌号") String plateNo,
        @Schema(description = "车辆码") String vehicleCode,
        @Schema(description = "证照类型：1行驶证 2保险 3年检 4营运证") Integer docType,
        @Schema(description = "证照号") String docNo,
        @Schema(description = "文件 ID") Long fileId,
        @Schema(description = "签发日期") LocalDate issuedDate,
        @Schema(description = "到期日期") LocalDate expireDate,
        @Schema(description = "状态：1有效 2失效") Integer status,
        @Schema(description = "距离到期天数，负数表示已过期") Long daysLeft,
        @Schema(description = "预警级别：EXPIRED/WARNING/NORMAL") String alertLevel) {
}
