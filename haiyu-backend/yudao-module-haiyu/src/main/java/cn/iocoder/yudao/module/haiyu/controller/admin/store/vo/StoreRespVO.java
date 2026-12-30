package cn.iocoder.yudao.module.haiyu.controller.admin.store.vo;

import io.swagger.v3.oas.annotations.media.Schema;
import lombok.Data;

import java.math.BigDecimal;

@Schema(description = "管理后台 - 门店详情")
@Data
public class StoreRespVO {

    @Schema(description = "门店编号")
    private Long id;
    @Schema(description = "组织部门编号")
    private Long orgId;
    @Schema(description = "门店编码")
    private String storeCode;
    @Schema(description = "门店名称")
    private String storeName;
    @Schema(description = "城市编码")
    private String cityCode;
    @Schema(description = "IANA 时区")
    private String timeZone;
    @Schema(description = "门店地址")
    private String address;
    @Schema(description = "门店电话")
    private String telephone;
    @Schema(description = "纬度")
    private BigDecimal latitude;
    @Schema(description = "经度")
    private BigDecimal longitude;
    @Schema(description = "支持送车")
    private Boolean isDeliverySupported;
    @Schema(description = "取车指引")
    private String pickupGuide;
    @Schema(description = "门店状态，1 营业，2 停用，3 已合并")
    private Integer status;

}
