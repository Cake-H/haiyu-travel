package cn.iocoder.yudao.module.haiyu.controller.admin.store.vo;

import io.swagger.v3.oas.annotations.media.Schema;
import jakarta.validation.constraints.Max;
import jakarta.validation.constraints.Min;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Pattern;
import jakarta.validation.constraints.PositiveOrZero;

@Schema(description = "管理后台 - 门店配送规则 VO")
public record StoreDeliveryRuleVO(
        @Schema(description = "规则编号，新增可空") Long id,
        @Schema(description = "规则编码") @NotBlank @Pattern(regexp = "[A-Za-z0-9_-]{1,32}") String ruleCode,
        @Schema(description = "服务类型：1送车 2取车 3送取通用") @NotNull @Min(1) @Max(3) Integer serviceType,
        @Schema(description = "最小距离（米，含）") @NotNull @Min(0) Integer minDistanceMeter,
        @Schema(description = "最大距离（米，不含）") @Min(1) Integer maxDistanceMeter,
        @Schema(description = "配送费（分）") @NotNull @PositiveOrZero Long feeCent,
        @Schema(description = "免配送费订单金额门槛（分）") @PositiveOrZero Long freeOrderAmountCent,
        @Schema(description = "优先级") @NotNull @Min(0) @Max(65535) Integer priority,
        @Schema(description = "是否启用") @NotNull Boolean enabled) {
}
