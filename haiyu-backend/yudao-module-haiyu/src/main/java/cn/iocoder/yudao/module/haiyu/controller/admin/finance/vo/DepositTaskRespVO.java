package cn.iocoder.yudao.module.haiyu.controller.admin.finance.vo;

import io.swagger.v3.oas.annotations.media.Schema;

@Schema(description = "管理后台 - 押金处理任务")
public record DepositTaskRespVO(
        @Schema(description = "动作") long id,
        @Schema(description = "订单") long orderId,
        @Schema(description = "订单号") String number,
        @Schema(description = "扣款分") long amount,
        @Schema(description = "来源类型") int kind,
        @Schema(description = "来源单据") long source,
        @Schema(description = "动作状态") int status,
        @Schema(description = "申诉") String dispute,
        @Schema(description = "申诉状态") Integer disputeStatus,
        @Schema(description = "申请人") long applicant) {
}
