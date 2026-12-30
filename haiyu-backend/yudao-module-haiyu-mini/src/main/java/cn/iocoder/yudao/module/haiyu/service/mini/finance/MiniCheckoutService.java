package cn.iocoder.yudao.module.haiyu.service.mini.finance;

import cn.iocoder.yudao.framework.common.enums.UserTypeEnum;
import cn.iocoder.yudao.module.haiyu.api.customer.CustomerAccessApi;
import cn.iocoder.yudao.module.haiyu.api.integration.PaymentMerchantApi;
import cn.iocoder.yudao.module.pay.api.order.PayOrderApi;
import cn.iocoder.yudao.module.system.api.social.SocialUserApi;
import cn.iocoder.yudao.module.system.enums.social.SocialTypeEnum;
import lombok.RequiredArgsConstructor;
import org.springframework.boot.autoconfigure.condition.ConditionalOnExpression;
import org.springframework.stereotype.Service;

import static cn.iocoder.yudao.framework.common.exception.util.ServiceExceptionUtil.exception;
import static cn.iocoder.yudao.module.haiyu.enums.ErrorCodeConstants.FINANCE_REQUEST_INVALID;

/** 在核心资金事务外完成微信身份核对和原生 Pay 调起。 */
@Service
@RequiredArgsConstructor
@ConditionalOnExpression("${yudao.pay.transactions-enabled:false} || ${yudao.pay.history-notifications-enabled:false}")
public class MiniCheckoutService {

    private static final String APP_KEY = "haiyu-rental";

    private final CustomerAccessApi access;
    private final MiniPaymentService payment;
    private final PayOrderApi pay;
    private final SocialUserApi social;
    private final PaymentMerchantApi merchants;

    public record Checkout(String number, boolean supplement, Integer changeRevision, String changeNo) {
    }

    /** 无会员绑定、支付停发或商户归属不明时禁止发起收款。 */
    public String submit(Checkout form, String ip) {
        if ((form.changeRevision() != null) != (form.changeNo() != null) || (form.supplement() && form.changeNo() != null)) {
            throw exception(FINANCE_REQUEST_INVALID, "请核对收款类型和变更单");
        }
        var member = access.account();
        pay.validateMiniChannel(APP_KEY);
        var identity = social.getSocialUserByUserId(UserTypeEnum.MEMBER.getValue(), member.member(),
                SocialTypeEnum.WECHAT_MINI_PROGRAM.getType());
        if (identity == null || identity.getOpenid() == null) {
            throw exception(FINANCE_REQUEST_INVALID, "请使用微信手机号登录");
        }
        String merchant = merchants.requireMerchant(member.tenant());
        long id;
        if (form.changeRevision() != null) {
            id = payment.difference(member, form.number(), merchant, ip, form.changeRevision(), form.changeNo());
        } else if (form.supplement()) {
            id = payment.supplement(member, form.number(), merchant, ip);
        } else {
            id = payment.prepare(member, form.number(), merchant, ip);
        }
        return pay.submitMiniOrder(id, identity.getOpenid(), ip);
    }
}
