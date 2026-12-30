package cn.iocoder.yudao.module.haiyu.enums.rental;

import lombok.Getter;
import lombok.RequiredArgsConstructor;

/** 对应 rent_order_status_log.actor_type，系统回执不冒用客户身份。 */
@Getter
@RequiredArgsConstructor
public enum RentalOrderActorEnum {

    STAFF(1), CUSTOMER(2), CHANNEL(3), SYSTEM(4);

    private final int code;
}
