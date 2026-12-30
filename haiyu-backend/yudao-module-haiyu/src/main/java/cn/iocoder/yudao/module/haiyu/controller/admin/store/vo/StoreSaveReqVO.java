package cn.iocoder.yudao.module.haiyu.controller.admin.store.vo;

import io.swagger.v3.oas.annotations.media.Schema;
import jakarta.validation.constraints.DecimalMax;
import jakarta.validation.constraints.DecimalMin;
import jakarta.validation.constraints.Digits;
import jakarta.validation.constraints.Max;
import jakarta.validation.constraints.Min;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Pattern;
import jakarta.validation.constraints.Positive;
import jakarta.validation.constraints.Size;
import lombok.Data;

import java.math.BigDecimal;

@Schema(description = "管理后台 - 保存门店请求")
@Data
public class StoreSaveReqVO {

    @NotNull
    @Positive
    @Schema(description = "组织部门编号")
    private Long orgId;

    @NotBlank
    @Pattern(regexp = "[A-Za-z0-9_-]{1,32}")
    @Schema(description = "门店编码")
    private String storeCode;

    @NotBlank
    @Size(max = 120)
    @Schema(description = "门店名称")
    private String storeName;

    @NotBlank
    @Pattern(regexp = "[0-9]{6}")
    @Schema(description = "城市编码")
    private String cityCode;

    @NotBlank
    @Size(max = 64)
    @Schema(description = "IANA 时区")
    private String timeZone;

    @NotBlank
    @Size(max = 255)
    @Schema(description = "门店地址")
    private String address;

    @Pattern(regexp = "[0-9+() -]{0,32}")
    @Schema(description = "门店电话")
    private String telephone;

    @NotNull
    @DecimalMin("-90")
    @DecimalMax("90")
    @Digits(integer = 2, fraction = 6)
    @Schema(description = "纬度")
    private BigDecimal latitude;

    @NotNull
    @DecimalMin("-180")
    @DecimalMax("180")
    @Digits(integer = 3, fraction = 6)
    @Schema(description = "经度")
    private BigDecimal longitude;

    @NotNull
    @Schema(description = "支持送车")
    private Boolean isDeliverySupported;

    @Size(max = 500)
    @Schema(description = "取车指引")
    private String pickupGuide;

    @NotNull
    @Min(1)
    @Max(2)
    @Schema(description = "门店状态，1 营业，2 停用，3 已合并")
    private Integer status;

}
