package cn.iocoder.yudao.module.haiyu.service.finance;

import cn.iocoder.yudao.framework.tenant.core.context.TenantContextHolder;
import cn.iocoder.yudao.module.haiyu.api.finance.RefundIntentApi;
import cn.iocoder.yudao.module.haiyu.api.finance.RentalRefundApi;
import cn.iocoder.yudao.module.haiyu.api.finance.SettlementPostingApi;
import cn.iocoder.yudao.module.haiyu.api.finance.dto.RefundIntentDTO;
import cn.iocoder.yudao.module.pay.api.refund.PayRefundApi;
import cn.iocoder.yudao.module.pay.api.refund.dto.PayRefundCreateReqDTO;
import cn.iocoder.yudao.module.pay.enums.refund.PayRefundStatusEnum;
import cn.iocoder.yudao.module.pay.framework.pay.config.PayProperties;
import lombok.RequiredArgsConstructor;
import org.springframework.boot.autoconfigure.condition.ConditionalOnExpression;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Isolation;
import org.springframework.transaction.annotation.Propagation;
import org.springframework.transaction.annotation.Transactional;

import static cn.iocoder.yudao.framework.common.exception.util.ServiceExceptionUtil.exception;
import static cn.iocoder.yudao.module.haiyu.enums.ErrorCodeConstants.FINANCE_REQUEST_INVALID;
import static cn.iocoder.yudao.module.haiyu.enums.ErrorCodeConstants.REFUND_EVIDENCE_INVALID;
import static cn.iocoder.yudao.module.haiyu.enums.ErrorCodeConstants.REFUND_PENDING;

/** Pay 独立提交，渠道调用绝不持有本地资金锁。 */
@Service
@RequiredArgsConstructor
@ConditionalOnExpression("${yudao.pay.transactions-enabled:false} || ${yudao.pay.history-notifications-enabled:false}"
        + " || ${yudao.pay.history-reconciliation-enabled:false}")
public class RentalRefundServiceImpl implements RentalRefundApi {

    private final PayProperties properties;

    private final RefundIntentApi intents;
    private final PayRefundApi refunds;
    private final SettlementPostingApi settlement;

    /** 提交已审批的退款意图，渠道未确认时保留可供查单的业务标识。 */
    @Override
    @Transactional(propagation = Propagation.NOT_SUPPORTED)
    public long submitApproved(long storeId, long refundId, String reason, String ip) {
        if (!properties.isTransactionsEnabled()) {
            throw exception(FINANCE_REQUEST_INVALID, "新退款已停用");
        }
        RefundIntentDTO item = intents.prepare(storeId, refundId, reason);

        // 已关联支付退款单时沿用原编号，避免重试再次发起渠道退款。
        if (item.payRefundId() != null) {
            return item.payRefundId();
        }
        PayRefundCreateReqDTO req = new PayRefundCreateReqDTO();
        req.setAppKey(RentalPaymentServiceImpl.APP);
        req.setMerchantOrderId(item.paymentNumber());
        req.setMerchantRefundId(item.number());
        req.setPrice(item.amountCent());
        req.setReason(item.reason());
        req.setUserIp(ip);
        Long payId = refunds.createRefund(req);
        if (payId == null) {
            throw exception(REFUND_PENDING);
        }
        intents.associate(item.number(), payId);
        return payId;
    }

    /** 以支付模块的退款记录核对最终状态，区分明确失败和结果未知。 */
    @Override
    @Transactional(isolation = Isolation.READ_COMMITTED, rollbackFor = Exception.class)
    public void reconcile(long payId, String number) {
        var verified = refunds.getRefund(payId);
        if (verified == null || !Long.valueOf(payId).equals(verified.getId())
                || !number.equals(verified.getMerchantRefundId()) || verified.getMerchantOrderId() == null
                || verified.getRefundPrice() == null || !RentalPaymentServiceImpl.CHANNEL.equals(verified.getChannelCode())) {
            throw exception(REFUND_EVIDENCE_INVALID);
        }
        if (PayRefundStatusEnum.isFailure(verified.getStatus())) {
            intents.fail(number, payId, verified.getMerchantOrderId(), verified.getRefundPrice());
            return;
        }
        if (!PayRefundStatusEnum.isSuccess(verified.getStatus()) || verified.getSuccessTime() == null) {
            throw exception(REFUND_PENDING);
        }
        var at = WechatPaymentTime.successUtc(verified.getSuccessTime());
        intents.confirm(number, payId, verified.getMerchantOrderId(), verified.getRefundPrice(), at)
                .ifPresent(result -> settlement.paid(TenantContextHolder.getRequiredTenantId(),
                        result.orderId(), result.revisionId(), result.differenceCent()));
    }

}
