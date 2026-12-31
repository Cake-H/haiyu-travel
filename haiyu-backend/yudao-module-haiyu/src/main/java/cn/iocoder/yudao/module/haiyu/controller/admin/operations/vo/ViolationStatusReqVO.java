package cn.iocoder.yudao.module.haiyu.controller.admin.operations.vo;

import io.swagger.v3.oas.annotations.media.Schema;
import jakarta.validation.constraints.Max;
import jakarta.validation.constraints.Min;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Positive;

@Schema(description = "管理后台 - 更新违章处理状态 ReqVO")
public record ViolationStatusReqVO(
        @Schema(description = "门店 ID") @Positive long storeId,
        @Schema(description = "违章 ID") @Positive long id,
        @Schema(description = "目标状态：2待处理 3处理中 4已处理 5撤销") @NotNull @Min(2) @Max(5) Integer status,
        @Schema(description = "补充匹配订单 ID") @Positive Long orderId) {
}
