package cn.iocoder.yudao.module.haiyu.enums.rental;

import lombok.Getter;
import lombok.RequiredArgsConstructor;

import static cn.iocoder.yudao.framework.common.exception.util.ServiceExceptionUtil.invalidParamException;

/** 状态 5 保持历史编码，进入待结算前另验还车时间和稽核证据。 */
@Getter
@RequiredArgsConstructor
public enum RentalOrderStatusEnum {

    UNPAID(1), AWAITING_SIGNATURE(2), AWAITING_PICKUP(3), RENTING(4), RETURN_REVIEW(5),
    AWAITING_SETTLEMENT(6), COMPLETED(7), CANCELLED(8);

    private final int status;

    /** 仅适用于接单、取车、还车和核算四个已验证业务动作。 */
    public static RentalOrderStatusEnum fulfillmentTarget(int before) {
        if (before == AWAITING_SIGNATURE.status) {
            return AWAITING_PICKUP;
        }
        if (before == AWAITING_PICKUP.status) {
            return RENTING;
        }
        if (before == RENTING.status) {
            return RETURN_REVIEW;
        }
        if (before == RETURN_REVIEW.status) {
            return AWAITING_SETTLEMENT;
        }
        throw invalidParamException("订单状态不允许履约");
    }
}
