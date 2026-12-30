package cn.iocoder.yudao.module.haiyu.enums.rental;

import lombok.Getter;
import lombok.RequiredArgsConstructor;

/** rent_order_change.status，撤回和拒绝沿用同一终态。 */
@Getter
@RequiredArgsConstructor
public enum RentalChangeStatusEnum {

    PENDING_CONFIRMATION(1), APPROVED(2), EFFECTIVE(3), DECLINED(4);

    private final int status;
}
