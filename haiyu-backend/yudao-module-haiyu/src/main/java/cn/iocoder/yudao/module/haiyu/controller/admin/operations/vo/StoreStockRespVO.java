package cn.iocoder.yudao.module.haiyu.controller.admin.operations.vo;

import io.swagger.v3.oas.annotations.media.Schema;
import lombok.Data;

@Schema(description = "门店库存台账")
@Data
public class StoreStockRespVO {

    @Schema(description = "主键")
    private Long id;

    @Schema(description = "车辆编号")
    private Long vehicleId;

    @Schema(description = "车型编号")
    private Long modelId;

    @Schema(description = "库存状态")
    private Integer status;
}
