package cn.iocoder.yudao.module.haiyu.controller.admin.operations.vo;

import io.swagger.v3.oas.annotations.media.Schema;
import jakarta.validation.constraints.Max;
import jakarta.validation.constraints.Min;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Positive;

@Schema(description = "管理后台 - 处置服务工单 ReqVO")
public record TicketProcessReqVO(
        @Schema(description = "门店 ID") @Positive long storeId,
        @Schema(description = "工单 ID") @Positive long id,
        @Schema(description = "目标状态：2处理中 3已升级 4已结单") @NotNull @Min(2) @Max(4) Integer status,
        @Schema(description = "指派处理员工 ID，空则默认为当前操作员") @Positive Long assigneeStaffId) {
}
