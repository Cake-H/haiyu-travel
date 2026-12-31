package cn.iocoder.yudao.module.haiyu.controller.admin.operations.vo;

import io.swagger.v3.oas.annotations.media.Schema;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Positive;
import jakarta.validation.constraints.PositiveOrZero;
import jakarta.validation.constraints.Size;

import java.time.LocalDateTime;

@Schema(description = "管理后台 - 登记交通违章 ReqVO")
public record ViolationCreateReqVO(
        @Schema(description = "门店 ID") @Positive long storeId,
        @Schema(description = "车辆 ID") @Positive long vehicleId,
        @Schema(description = "匹配订单 ID，可空") @Positive Long orderId,
        @Schema(description = "交管凭证号") @Size(max = 128) String externalRef,
        @Schema(description = "违章发生时间 UTC") @NotNull LocalDateTime occurredAt,
        @Schema(description = "处理截止时间 UTC") LocalDateTime deadlineAt,
        @Schema(description = "违章地点") @NotBlank @Size(max = 255) String locationDescription,
        @Schema(description = "违章事项描述") @NotBlank @Size(max = 500) String violationDescription,
        @Schema(description = "违章凭证文件 ID") @Positive Long evidenceFileId,
        @Schema(description = "罚款金额（分）") @NotNull @PositiveOrZero Long fineCent) {
}
