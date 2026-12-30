package cn.iocoder.yudao.module.haiyu.controller.admin.review.vo;

import io.swagger.v3.oas.annotations.media.Schema;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Positive;
import jakarta.validation.constraints.Size;

@Schema(description = "车型签约模板")
public record RentalTemplateReqVO(
        @Schema(description = "门店编号")
        @Positive long storeId,
        @Schema(description = "车型编号")
        @Positive long modelId,
        @Schema(description = "渠道模板编号")
        @NotBlank @Size(max = 64) String reference,
        @Schema(description = "合同条款")
        @NotBlank @Size(max = 8000) String text) {
}
