package cn.iocoder.yudao.module.haiyu.controller.admin.review.vo;

import io.swagger.v3.oas.annotations.media.Schema;
import jakarta.validation.Valid;
import jakarta.validation.constraints.NotEmpty;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Positive;
import jakarta.validation.constraints.Size;

import java.util.List;

@Schema(description = "阶梯取消规则")
public record RentalCancellationReqVO(
        @Schema(description = "门店编号")
        @Positive long storeId,
        @Schema(description = "取消费档位")
        @NotEmpty @Size(max = 20) List<@NotNull @Valid RentalTierReqVO> tiers) {
}
