package cn.iocoder.yudao.module.haiyu.enums.finance;

import lombok.Getter;
import lombok.RequiredArgsConstructor;

/** 差异类别，金额符号按外部减经营账。 */
@Getter
@RequiredArgsConstructor
public enum ReconciliationKindEnum {

    MISSING_LEDGER(1), MISSING_STATEMENT(2), AMOUNT(3), BANK(4), ATTRIBUTION(5), CURRENCY(6), DUPLICATE(7), TOTAL(8);

    private final int code;
}
