package cn.iocoder.yudao.module.haiyu.controller.admin.platform.vo;

import io.swagger.v3.oas.annotations.media.Schema;

@Schema(description = "供应商汇总")
public record ProviderSummaryRespVO(String service, String provider, long tenants, long accounts, long enabled) {
}
