package cn.iocoder.yudao.module.haiyu.controller.admin.review.vo;

import io.swagger.v3.oas.annotations.media.Schema;

@Schema(description = "车型合同模板")
public record RentalTemplateRespVO(
        @Schema(description = "车型编号")
        Long id,
        @Schema(description = "车型名称")
        String name,
        @Schema(description = "渠道模板编号")
        String ref,
        @Schema(description = "合同条款")
        String terms) {
}
