package cn.iocoder.yudao.module.haiyu.controller.admin.operations.vo;

import io.swagger.v3.oas.annotations.media.Schema;

import java.time.LocalDateTime;

@Schema(description = "管理后台 - 门店交通违章 RespVO")
public record StoreViolationRespVO(
        Long id, String violationNo, String externalRef, Long vehicleId, String plateNo,
        Long orderId, Long customerId, LocalDateTime occurredAt, LocalDateTime deadlineAt,
        String locationDescription, String violationDescription, Long evidenceFileId,
        Long fineCent, Long deductCent, Integer status, LocalDateTime gmtCreate) {
}
