package cn.iocoder.yudao.module.haiyu.controller.admin.finance.vo;

import java.math.BigInteger;
import io.swagger.v3.oas.annotations.media.Schema;

import java.time.LocalDate;

@Schema(description = "管理后台 - 差异工单")
public record ReconciliationWorkRespVO(
        @Schema(description = "差异编号") long id,
        @Schema(description = "门店") Long storeId,
        @Schema(description = "处理人") Long assignee,
        @Schema(description = "状态") int status,
        @Schema(description = "类别") int kind,
        @Schema(description = "差额分") long amount,
        @Schema(description = "渠道流水") String trade,
        @Schema(description = "订单号") String number,
        @Schema(description = "解释") String resolution,
        @Schema(description = "经营流水") Long ledger,
        @Schema(description = "平台分") Long platform,
        @Schema(description = "渠道分") long provider,
        @Schema(description = "到账分") Long bank,
        @Schema(description = "币种") String currency,
        @Schema(description = "账单批次") long batchId,
        @Schema(description = "数据行号，缺外部流水时为追加行号") int rowNo,
        @Schema(description = "渠道账号编号") long accountId,
        @Schema(description = "账单日") LocalDate day,
        @Schema(description = "账单类型") int billType,
        @Schema(description = "原支付分项行号") Integer lineNo,
        @Schema(description = "最新补件证据编号") Long evidenceId,
        @Schema(description = "补件订单号") String latestOrder,
        @Schema(description = "补件渠道分") Long latestProvider,
        @Schema(description = "补件到账分") Long latestBank,
        @Schema(description = "补件币种") String latestCurrency,
        @Schema(description = "迟到经营分") Long latePlatform,
        @Schema(description = "补件渠道减经营账，分") BigInteger latestProviderDifference,
        @Schema(description = "补件到账减经营账，分") BigInteger latestBankDifference) {
}
