package cn.iocoder.yudao.module.haiyu.controller.admin.review.vo;

import io.swagger.v3.oas.annotations.media.Schema;
import java.util.List;

@Schema(description = "门店审核配置")
public record RentalConfigurationRespVO(
        @Schema(description = "核算费率")
        String rates,
        @Schema(description = "车型合同模板")
        List<RentalTemplateRespVO> models,
        @Schema(description = "取消费档位")
        String tiers) {
}
