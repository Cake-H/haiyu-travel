package cn.iocoder.yudao.module.haiyu.controller.admin.operations.vo;

import io.swagger.v3.oas.annotations.media.Schema;

import java.time.LocalDateTime;

@Schema(description = "管理后台 - 门店服务工单 RespVO")
public record StoreTicketRespVO(
        Long id, String ticketNo, Long customerId, Long orderId, Long assigneeStaffId,
        Integer ticketType, Integer sourceType, Integer priority, String subject,
        String description, LocalDateTime deadlineAt, LocalDateTime closedAt,
        Integer status, LocalDateTime gmtCreate) {
}
