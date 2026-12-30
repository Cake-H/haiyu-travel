package cn.iocoder.yudao.module.haiyu.controller.admin.platform.vo;

import io.swagger.v3.oas.annotations.media.Schema;

import java.util.List;

@Schema(description = "平台企业概览")
public record PlatformOverviewRespVO(long enterprises, long active, long expiring, List<ProviderSummaryRespVO> providers) {
}
