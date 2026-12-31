package cn.iocoder.yudao.module.haiyu.controller.admin.customer.vo;

import io.swagger.v3.oas.annotations.media.Schema;

import java.time.LocalDateTime;

@Schema(description = "管理后台 - 客户黑名单 RespVO")
public record CustomerBlacklistRespVO(
        @Schema(description = "记录 ID") Long id,
        @Schema(description = "客户 ID") Long customerId,
        @Schema(description = "客户编号") String customerNo,
        @Schema(description = "限制原因编码") String reasonCode,
        @Schema(description = "来源类型") String sourceType,
        @Schema(description = "来源单据 ID") Long sourceId,
        @Schema(description = "限制开始 UTC") LocalDateTime effectiveAt,
        @Schema(description = "限制到期 UTC") LocalDateTime expireAt,
        @Schema(description = "解除时间 UTC") LocalDateTime liftedAt,
        @Schema(description = "登记员工 ID") Long staffId,
        @Schema(description = "内部风控理由") String reason,
        @Schema(description = "是否有效") Boolean active,
        @Schema(description = "创建时间 UTC") LocalDateTime gmtCreate) {
}
