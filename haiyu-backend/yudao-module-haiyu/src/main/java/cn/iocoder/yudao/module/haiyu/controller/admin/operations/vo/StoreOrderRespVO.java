package cn.iocoder.yudao.module.haiyu.controller.admin.operations.vo;

import io.swagger.v3.oas.annotations.media.Schema;
import lombok.Data;

import java.math.BigDecimal;

@Schema(description = "门店订单台账")
@Data
public class StoreOrderRespVO {

    @Schema(description = "主键")
    private Long id;

    @Schema(description = "订单号")
    private String orderNo;

    @Schema(description = "应付元")
    private BigDecimal payableYuan;

    @Schema(description = "押金元")
    private BigDecimal depositYuan;

    @Schema(description = "报价编号")
    private Long quoteId;

    @Schema(description = "车辆编号")
    private Long vehicleId;

    @Schema(description = "起租时间")
    private String rentStart;

    @Schema(description = "归还时间")
    private String rentEnd;

    @Schema(description = "订单状态")
    private Integer status;
}
