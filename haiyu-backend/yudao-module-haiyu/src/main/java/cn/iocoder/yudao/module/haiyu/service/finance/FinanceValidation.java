package cn.iocoder.yudao.module.haiyu.service.finance;

import lombok.AccessLevel;
import lombok.NoArgsConstructor;

import static cn.iocoder.yudao.framework.common.exception.util.ServiceExceptionUtil.exception;
import static cn.iocoder.yudao.module.haiyu.enums.ErrorCodeConstants.FINANCE_REQUEST_INVALID;

/** 保留既有财务接口的参数错误契约。新增资金风险使用各自的业务错误码。 */
@NoArgsConstructor(access = AccessLevel.PRIVATE)
final class FinanceValidation {

    /** 仅使用业务提示，不拼接原始凭证或外部回执。 */
    static void require(boolean valid, String message) {
        if (!valid) {
            throw exception(FINANCE_REQUEST_INVALID, message);
        }
    }

}
