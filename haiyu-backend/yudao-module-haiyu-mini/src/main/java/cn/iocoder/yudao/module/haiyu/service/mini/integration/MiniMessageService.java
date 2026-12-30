package cn.iocoder.yudao.module.haiyu.service.mini.integration;

import cn.iocoder.yudao.framework.common.core.KeyValue;
import cn.iocoder.yudao.framework.common.enums.UserTypeEnum;
import cn.iocoder.yudao.module.haiyu.api.customer.CustomerAccessApi;
import cn.iocoder.yudao.module.haiyu.api.integration.MessageReceiptApi;
import cn.iocoder.yudao.module.haiyu.enums.integration.MessageState;
import cn.iocoder.yudao.module.haiyu.service.provider.ProviderRuntime;
import cn.iocoder.yudao.module.haiyu.service.provider.TenantSmsClientFactory;
import cn.iocoder.yudao.module.system.api.social.dto.SocialWxaSubscribeMessageSendReqDTO;
import cn.iocoder.yudao.module.system.framework.sms.core.client.SmsClient;
import cn.iocoder.yudao.module.system.framework.sms.core.client.dto.SmsSendRespDTO;
import cn.iocoder.yudao.module.system.api.social.SocialClientApi;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.stereotype.Service;

import java.util.List;
import java.util.Map;

import static cn.iocoder.yudao.module.haiyu.service.rental.RentalCatalog.require;

/** 预检失败不占用幂等号。客户端返回的布尔值仅表示已确认送达。 */
@Slf4j
@Service
@RequiredArgsConstructor
public class MiniMessageService {

    private static final String NOTICE = "NOTICE";
    private static final String SMS = "SMS";

    private final ProviderRuntime runtime;
    private final CustomerAccessApi access;
    private final MessageReceiptApi receipts;
    private final SocialClientApi social;

    /** 核对原订单后返回各渠道投递状态。 */
    public Map<String, String> delivery(String number) {
        access.account();
        return receipts.delivery(number);
    }

    /** 区分渠道受理和实际送达，发送过程中到达的异步回执优先。 */
    public boolean send(String number, boolean subscribe, boolean sms) {
        var user = access.account();
        long order = receipts.requireOrder(number);
        var existing = receipts.delivery(number);
        if (subscribe && ready(existing.get(NOTICE))) {
            submit(user, order, number, NOTICE);
        }
        if (sms && ready(existing.get(SMS))) {
            submit(user, order, number, SMS);
        }
        var states = receipts.delivery(number);
        return (subscribe || sms) && (!subscribe || MessageState.SUCCESS.name().equals(states.get(NOTICE)))
                && (!sms || MessageState.SUCCESS.name().equals(states.get(SMS)));
    }

    /** 只允许可提交状态进入发送流程。 */
    private boolean ready(String state) {
        return state == null || MessageState.READY.name().equals(state);
    }

    /** 占位成功后提交渠道，超时保留未知状态以等待可信回执。 */
    private void submit(CustomerAccessApi.Account user, long order, String number, String type) {
        boolean claimed = false;
        boolean submitting = false;
        try {
            var channel = runtime.inspect(type);
            var route = channel.route();
            String secret = channel.data().field("receiptSecret");
            require(route.tenant() == user.tenant() && secret != null && secret.length() >= 32,
                    "请先核对消息回执配置");
            String recipient = NOTICE.equals(type) ? openId(user.member(), channel) : access.phone(user.member());

            // 同一订单的订阅消息与短信独立占位，竞争失败的一方不得继续调用渠道。
            if (!receipts.claim(number, type, route.id(), route.version())) {
                return;
            }
            claimed = true;
            require(route.equals(runtime.use(type).route()), "发送账号已变化");
            if (NOTICE.equals(type)) {
                var req = new SocialWxaSubscribeMessageSendReqDTO();
                req.setUserId(user.member());
                req.setUserType(UserTypeEnum.MEMBER.getValue());
                req.setPage("pages/order/index?number=" + number);
                req.setMessages(Map.of(channel.data().field("orderField"), number));
                submitting = true;
                social.sendBoundSubscribeMessage(req, channel.data().templateId(), recipient);
                receipts.record(number, type, MessageState.ACCEPTED, null);
            } else {
                SmsClient client = createClient(channel);
                submitting = true;
                SmsSendRespDTO result = client.sendSms(order, recipient, channel.data().templateId(),
                        List.of(new KeyValue<>("orderNo", number)));
                recordSms(number, result);
            }
        } catch (Throwable ex) {
            // 芋道 SmsClient 声明 throws Throwable，虚拟机错误必须继续上抛。
            if (ex instanceof Error error) {
                throw error;
            }
            if (ex instanceof InterruptedException) {
                Thread.currentThread().interrupt();
            }
            if (claimed) {
                // 请求发出后即使发生超时也可能已经送达，此时保留未知状态等待回执。
                receipts.record(number, type, submitting ? MessageState.UNKNOWN : MessageState.REJECTED, null);
            }
            // SDK 异常可能带有手机号或请求内容，日志不保留原始报文。
            log.warn("租户 {} 订单 {} 消息 {} 未确认，已占位 {}，已尝试提交 {}，异常类型 {}",
                    user.tenant(), order, type, claimed, submitting, ex.getClass().getSimpleName());
        }
    }

    /** 按当前企业查找会员微信接收标识。 */
    private String openId(long member, ProviderRuntime.Access channel) {
        String openId = runtime.openId(member);
        require(openId != null && !openId.isBlank()
                && channel.data().apiKey().equals(runtime.require("MINI").external()), "微信绑定不匹配");
        return openId;
    }

    /** 按本次绑定的凭据从复用工厂获取渠道客户端，避免每次发送重复构建连接池。 */
    SmsClient createClient(ProviderRuntime.Access channel) {
        return TenantSmsClientFactory.getOrCreate(
                channel.route().provider(),
                channel.route().id(),
                channel.data().apiKey(),
                channel.data().apiSecret(),
                channel.data().field("signature"));
    }

    /** 区分短信拒绝、无流水及已受理结果，不能直接记为送达。 */
    private void recordSms(String number, SmsSendRespDTO result) {
        if (result == null || result.getSuccess() == null) {
            receipts.record(number, SMS, MessageState.UNKNOWN, null);
        } else if (!result.getSuccess()) {
            receipts.record(number, SMS, MessageState.REJECTED, null);
        } else if (result.getSerialNo() == null || result.getSerialNo().isBlank() || result.getSerialNo().length() > 96) {
            receipts.record(number, SMS, MessageState.UNKNOWN, null);
        } else {
            receipts.record(number, SMS, MessageState.ACCEPTED, result.getSerialNo());
        }
    }

}
