package cn.iocoder.yudao.module.haiyu.service.integration;

import cn.iocoder.yudao.framework.tenant.core.context.TenantContextHolder;
import org.apache.rocketmq.client.producer.SendStatus;
import org.apache.rocketmq.spring.core.RocketMQTemplate;
import org.apache.rocketmq.spring.support.RocketMQHeaders;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.boot.autoconfigure.condition.ConditionalOnClass;
import org.springframework.boot.autoconfigure.condition.ConditionalOnProperty;
import org.springframework.messaging.support.MessageBuilder;
import org.springframework.stereotype.Component;

import java.util.Map;

import static cn.iocoder.yudao.framework.common.exception.enums.GlobalErrorCodeConstants.FORBIDDEN;
import static cn.iocoder.yudao.framework.common.exception.util.ServiceExceptionUtil.exception;

/** 通过 RocketMQ 发布租户内的渠道回执事件。 */
@Component
@ConditionalOnClass(name = "org.apache.rocketmq.spring.core.RocketMQTemplate")
@ConditionalOnProperty(prefix = "haiyu.outbox", name = "publish-enabled", havingValue = "true")
public class RocketReceiptEventPublisher implements ReceiptEventPublisher {

    private final RocketMQTemplate template;
    private final String topic;

    public RocketReceiptEventPublisher(RocketMQTemplate template, @Value("${haiyu.outbox.topic}") String topic) {
        this.template = template;
        this.topic = topic;
    }

    /** 只有消息代理确认成功才允许更新本地发布状态。 */
    @Override
    public boolean publish(ReceiptOutboxService.Event event) {
        if (TenantContextHolder.isIgnore() || event.tenant() != TenantContextHolder.getRequiredTenantId()) {
            throw exception(FORBIDDEN);
        }
        var message = MessageBuilder.withPayload(Map.of("eventUid", event.uid(), "tenantId", event.tenant(),
                        "eventType", event.type(), "receiptId", event.receipt(), "payload", event.payload()))
                .setHeader(RocketMQHeaders.KEYS, event.uid()).build();
        var result = template.syncSend(topic, message);
        return result != null && result.getSendStatus() == SendStatus.SEND_OK;
    }

}
