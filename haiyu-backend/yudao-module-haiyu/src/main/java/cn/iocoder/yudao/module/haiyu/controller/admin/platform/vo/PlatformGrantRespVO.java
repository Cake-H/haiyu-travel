package cn.iocoder.yudao.module.haiyu.controller.admin.platform.vo;

import io.swagger.v3.oas.annotations.media.Schema;

@Schema(description = "企业服务授权及当日用量")
public record PlatformGrantRespVO(String provider, boolean enabled, int dailyLimit, int usedToday) {
}
