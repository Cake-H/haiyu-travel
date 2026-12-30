package cn.iocoder.yudao.module.haiyu.enums.customer;

import lombok.AllArgsConstructor;
import lombok.Getter;

/** 客服工单状态，对应 svc_ticket.status。 */
@Getter
@AllArgsConstructor
public enum TicketStatusEnum {

    UNASSIGNED(1),
    PROCESSING(2),
    ESCALATED(3),
    CLOSED(4);

    private final int status;
}
