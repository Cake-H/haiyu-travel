package cn.iocoder.yudao.module.haiyu.controller.admin.operations.vo;

import io.swagger.v3.oas.annotations.media.Schema;
import lombok.Data;

import java.math.BigDecimal;

@Schema(description = "门店车辆台账")
@Data
public class StoreVehicleRespVO {

    @Schema(description = "主键")
    private Long id;

    @Schema(description = "车辆编码")
    private String vehicleCode;

    @Schema(description = "车牌")
    private String plateNo;

    @Schema(description = "里程")
    private BigDecimal mileageKm;

    @Schema(description = "车辆状态")
    private Integer status;
}
