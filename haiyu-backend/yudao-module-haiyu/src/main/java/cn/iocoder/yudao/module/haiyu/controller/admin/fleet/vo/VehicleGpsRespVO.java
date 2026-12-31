package cn.iocoder.yudao.module.haiyu.controller.admin.fleet.vo;

import io.swagger.v3.oas.annotations.media.Schema;

import java.math.BigDecimal;
import java.time.LocalDateTime;

@Schema(description = "管理后台 - 车辆 GPS 绑定与定位 RespVO")
public record VehicleGpsRespVO(
        @Schema(description = "车辆 ID") Long vehicleId,
        @Schema(description = "车辆编码") String vehicleCode,
        @Schema(description = "车牌号") String plateNo,
        @Schema(description = "车辆状态") Integer vehicleStatus,
        @Schema(description = "设备 ID") Long deviceId,
        @Schema(description = "物联账号 ID") Long providerAccountId,
        @Schema(description = "GPS 序列号") String serialNo,
        @Schema(description = "是否在线") Boolean online,
        @Schema(description = "末次心跳 UTC") LocalDateTime lastHeartbeatAt,
        @Schema(description = "展示纬度") BigDecimal latitude,
        @Schema(description = "展示经度") BigDecimal longitude,
        @Schema(description = "最新定位时间 UTC") LocalDateTime locatedAt,
        @Schema(description = "定位状态：1正常 2过期 3异常") Integer locationStatus) {
}
