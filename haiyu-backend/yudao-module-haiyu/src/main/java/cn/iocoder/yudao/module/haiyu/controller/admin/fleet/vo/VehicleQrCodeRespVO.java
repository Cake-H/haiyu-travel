package cn.iocoder.yudao.module.haiyu.controller.admin.fleet.vo;

import io.swagger.v3.oas.annotations.media.Schema;

@Schema(description = "管理后台 - 车辆二维码信息 RespVO")
public record VehicleQrCodeRespVO(
        @Schema(description = "车辆 ID") Long vehicleId,
        @Schema(description = "车辆唯一编码") String vehicleCode,
        @Schema(description = "车牌号") String plateNo,
        @Schema(description = "脱敏车架号") String maskedVin,
        @Schema(description = "门店 ID") Long storeId,
        @Schema(description = "门店名称") String storeName,
        @Schema(description = "小程序扫码核验内容") String qrContent) {
}
