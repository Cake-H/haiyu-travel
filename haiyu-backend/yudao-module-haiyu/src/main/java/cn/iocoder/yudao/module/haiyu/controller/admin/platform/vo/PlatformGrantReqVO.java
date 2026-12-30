package cn.iocoder.yudao.module.haiyu.controller.admin.platform.vo;

import cn.iocoder.yudao.module.haiyu.service.provider.ProviderAccountService.Provider;
import io.swagger.v3.oas.annotations.media.Schema;
import jakarta.validation.constraints.Max;
import jakarta.validation.constraints.Min;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Positive;

@Schema(description = "平台服务授权请求")
public record PlatformGrantReqVO(@NotNull @Positive Long tenantId, @NotNull Provider provider,
                        @NotNull Boolean enabled, @NotNull @Min(1) @Max(10000) Integer dailyLimit) {
}
