package cn.iocoder.yudao.module.haiyu.service.mini.finance;

import cn.iocoder.yudao.module.haiyu.api.customer.CustomerAccessApi;
import cn.iocoder.yudao.module.haiyu.api.finance.RentalPaymentApi;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;

import static cn.iocoder.yudao.framework.common.exception.util.ServiceExceptionUtil.exception;
import static cn.iocoder.yudao.module.haiyu.enums.ErrorCodeConstants.FINANCE_REQUEST_INVALID;

/** 小程序发起收款时复核当前登录身份，可信通知和查单不依赖会员会话。 */
@Service
@RequiredArgsConstructor
public class MiniPaymentService {

    private final RentalPaymentApi payments;
    private final CustomerAccessApi access;

    /** 比对登录账号与发起收款时的企业及会员，拒绝跨身份提交。 */
    private void check(CustomerAccessApi.Account expected) {
        var current = access.account();
        if (current.tenant() != expected.tenant() || current.member() != expected.member()) {
            throw exception(FINANCE_REQUEST_INVALID, "会员身份已变化");
        }
    }

    /** 为本人未支付订单申请首笔收款。 */
    public long prepare(CustomerAccessApi.Account member, String number, String merchant, String ip) {
        check(member);
        return payments.prepare(number, merchant, ip);
    }

    /** 只为本人已经确认的结算差额申请补款。 */
    public long supplement(CustomerAccessApi.Account member, String number, String merchant, String ip) {
        check(member);
        return payments.supplement(number, merchant, ip);
    }

    /** 把变更号与原订单版本一同交给核心模块复核。 */
    public long difference(CustomerAccessApi.Account member, String number, String merchant, String ip,
                           int revision, String changeNo) {
        check(member);
        return payments.difference(number, merchant, ip, revision, changeNo);
    }

    /** 将支付通知和定时查单汇合到同一个资金核验入口。 */
    public void sync(long payId, String number) {
        payments.sync(payId, number);
    }
}
