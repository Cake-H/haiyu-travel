package cn.iocoder.yudao.module.haiyu.controller.admin.customer.vo;

import io.swagger.v3.oas.annotations.media.Schema;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Pattern;
import jakarta.validation.constraints.Positive;
import jakarta.validation.constraints.Size;

import java.time.LocalDateTime;

@Schema(description = "管理后台 - 新增客户黑名单 ReqVO")
public record CustomerBlacklistCreateReqVO(
        @Schema(description = "客户 ID") @Positive long customerId,
        @Schema(description = "限制原因编码，如 ARREARS/VIOLATION/DAMAGE/FRAUD/MANUAL")
        @NotBlank @Pattern(regexp = "[A-Z0-9_]{2,32}") String reasonCode,
        @Schema(description = "来源类型：ORDER/VIOLATION/INCIDENT/MANUAL")
        @Pattern(regexp = "[A-Z0-9_]{2,32}") String sourceType,
        @Schema(description = "来源单据 ID") @Positive Long sourceId,
        @Schema(description = "限制到期时间（UTC，空表示长期）") LocalDateTime expireAt,
        @Schema(description = "内部风控理由") @NotBlank @Size(max = 400) String reason) {
}
