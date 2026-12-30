package cn.iocoder.yudao.module.haiyu.controller.admin.review.vo;

import io.swagger.v3.oas.annotations.media.Schema;

@Schema(description = "待审核记录")
public record RentalReviewRespVO(
        @Schema(description = "审核对象编号")
        Long id,
        @Schema(description = "业务单号")
        String number,
        @Schema(description = "业务状态")
        Integer status,
        @Schema(description = "审核详情")
        String detail) {
}
