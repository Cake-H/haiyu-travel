package cn.iocoder.yudao.module.haiyu.controller.admin.finance.vo;

import io.swagger.v3.oas.annotations.media.Schema;
import jakarta.validation.constraints.Max;
import jakarta.validation.constraints.Min;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Positive;

import java.time.LocalDate;

@Schema(description = "管理后台 - 渠道日账单")
public record ReconciliationImportReqVO(
        @Schema(description = "对账账号") @Positive long accountId,
        @Schema(description = "已结束的 UTC 账单日") @NotNull LocalDate day,
        @Schema(description = "1交易 2清算 3银行") @Min(1) @Max(3) int type) {
}
