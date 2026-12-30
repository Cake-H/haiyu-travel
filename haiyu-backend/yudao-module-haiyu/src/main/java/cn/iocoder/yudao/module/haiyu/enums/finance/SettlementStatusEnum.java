package cn.iocoder.yudao.module.haiyu.enums.finance;

import lombok.Getter;
import lombok.RequiredArgsConstructor;

/** 结算单状态，保持历史编码。 */
@Getter
@RequiredArgsConstructor
public enum SettlementStatusEnum {

    PENDING(1), DIFFERENCE(2), SETTLED(3), CANCELLED(4);

    private final int status;
}
