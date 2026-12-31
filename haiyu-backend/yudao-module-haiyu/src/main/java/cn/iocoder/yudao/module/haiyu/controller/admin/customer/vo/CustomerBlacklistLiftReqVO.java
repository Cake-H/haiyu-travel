package cn.iocoder.yudao.module.haiyu.controller.admin.customer.vo;

import io.swagger.v3.oas.annotations.media.Schema;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Positive;
import jakarta.validation.constraints.Size;

@Schema(description = "管理后台 - 解除客户黑名单 ReqVO")
public record CustomerBlacklistLiftReqVO(
        @Schema(description = "黑名单记录 ID") @Positive long id,
        @Schema(description = "解除说明") @NotBlank @Size(max = 200) String reason) {
}
