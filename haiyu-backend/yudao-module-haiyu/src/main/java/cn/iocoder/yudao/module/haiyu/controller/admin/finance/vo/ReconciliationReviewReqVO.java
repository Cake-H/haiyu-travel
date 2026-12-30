package cn.iocoder.yudao.module.haiyu.controller.admin.finance.vo;

import io.swagger.v3.oas.annotations.media.Schema;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Positive;
import jakarta.validation.constraints.Size;

@Schema(description = "管理后台 - 差异处置")
public record ReconciliationReviewReqVO(
        @Schema(description = "工单编号") @Positive long id,
        @Schema(description = "依据") @NotBlank @Size(max = 240) String reason) {
}
