package cn.iocoder.yudao.module.haiyu.controller.admin.operations.vo;

import io.swagger.v3.oas.annotations.media.Schema;

import java.time.LocalDateTime;

@Schema(description = "管理后台 - 门店异常台账 RespVO")
public record StoreIncidentRespVO(
        Long id, String incidentNo, Long orderId, Long vehicleId, Long customerId,
        Integer incidentType, Long assigneeStaffId, LocalDateTime occurredAt,
        LocalDateTime deadlineAt, LocalDateTime closedAt, String liabilityNote,
        Long chargeCent, String description, Integer status, LocalDateTime gmtCreate) {
}
