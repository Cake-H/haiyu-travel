package cn.iocoder.yudao.module.haiyu.controller.admin.fleet.vo;

import io.swagger.v3.oas.annotations.media.Schema;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Pattern;
import jakarta.validation.constraints.Positive;

@Schema(description = "管理后台 - 绑定 GPS 设备 ReqVO")
public record GpsBindReqVO(
        @Schema(description = "门店 ID") @Positive long storeId,
        @Schema(description = "车辆 ID") @Positive long vehicleId,
        @Schema(description = "物联供应商账号 ID") @Positive long providerAccountId,
        @Schema(description = "GPS/T-BOX 序列号") @NotBlank @Pattern(regexp = "[A-Za-z0-9_-]{3,96}") String serialNo) {
}
