package cn.iocoder.yudao.module.haiyu.enums.finance;

import lombok.AllArgsConstructor;
import lombok.Getter;

@Getter
@AllArgsConstructor
public enum RefundStatusEnum {

    PENDING(1), APPROVED(2), PROCESSING(3), SUCCEEDED(4), FAILED(5), CLOSED(6);

    private final Integer status;

}
