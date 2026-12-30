package cn.iocoder.yudao.module.haiyu.controller.app.mini.vo;

import io.swagger.v3.oas.annotations.media.Schema;
import jakarta.validation.constraints.DecimalMax;
import jakarta.validation.constraints.DecimalMin;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Size;

import java.math.BigDecimal;

@Schema(description = "变更配送地址")
public record MiniChangeDestinationReqVO(
        @Schema(description = "地址")
        @NotBlank @Size(max = 220) String address,
        @Schema(description = "纬度")
        @NotNull @DecimalMin("-90") @DecimalMax("90") BigDecimal latitude,
        @Schema(description = "经度")
        @NotNull @DecimalMin("-180") @DecimalMax("180") BigDecimal longitude) {
}
