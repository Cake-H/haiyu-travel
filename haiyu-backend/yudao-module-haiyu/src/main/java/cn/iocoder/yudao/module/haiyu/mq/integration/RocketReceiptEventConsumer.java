package cn.iocoder.yudao.module.haiyu.mq.integration;

import cn.iocoder.yudao.framework.tenant.core.util.TenantUtils;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.apache.rocketmq.spring.annotation.RocketMQMessageListener;
import org.apache.rocketmq.spring.core.RocketMQListener;
import org.springframework.boot.autoconfigure.condition.ConditionalOnClass;
import org.springframework.boot.autoconfigure.condition.ConditionalOnProperty;
import org.springframework.stereotype.Component;

import java.util.List;
import java.util.Map;

/**
 * RocketMQ 渠道回执事件消费者：与 RocketReceiptEventPublisher 成对闭环，消费前严格还原并隔离租户上下文。
 */
@Slf4j
@Component
@RequiredArgsConstructor
@ConditionalOnClass(name = "org.apache.rocketmq.spring.core.RocketMQTemplate")
@ConditionalOnProperty(prefix = "haiyu.outbox", name = "consume-enabled", havingValue = "true")
@RocketMQMessageListener(
        topic = "${haiyu.outbox.topic:haiyu-receipt-events}",
        consumerGroup = "${haiyu.outbox.consumer-group:haiyu-receipt-event-consumer}"
)
public class RocketReceiptEventConsumer implements RocketMQListener<Map<String, Object>> {

    private final List<ReceiptEventHandler> handlers;

    @Override
    public void onMessage(Map<String, Object> message) {
        if (message == null) {
            return;
        }
        String eventUid = String.valueOf(message.getOrDefault("eventUid", ""));
        Object rawTenant = message.get("tenantId");
        Object rawReceipt = message.get("receiptId");
        String eventType = String.valueOf(message.getOrDefault("eventType", ""));
        if (eventUid.isBlank() || !(rawTenant instanceof Number tenantNum) || !(rawReceipt instanceof Number receiptNum)) {
            log.warn("[RocketReceiptEventConsumer] 忽略结构不完整的回执消息 eventUid={}", eventUid);
            return;
        }
        long tenantId = tenantNum.longValue();
        long receiptId = receiptNum.longValue();
        if (tenantId <= 0 || receiptId <= 0) {
            log.warn("[RocketReceiptEventConsumer] 忽略非法租户或回执标识 eventUid={} tenantId={} receiptId={}",
                    eventUid, tenantId, receiptId);
            return;
        }
        TenantUtils.execute(tenantId, () -> {
            log.info("[RocketReceiptEventConsumer] 收到回执事件 eventUid={} tenantId={} eventType={} receiptId={}",
                    eventUid, tenantId, eventType, receiptId);
            for (ReceiptEventHandler handler : handlers) {
                handler.onEvent(eventUid, tenantId, eventType, receiptId, message);
            }
        });
    }
}
