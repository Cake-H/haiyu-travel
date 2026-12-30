import cn.iocoder.yudao.framework.tenant.core.context.TenantContextHolder;
import cn.iocoder.yudao.module.haiyu.service.integration.ReceiptOutboxService.Event;
import cn.iocoder.yudao.module.haiyu.service.integration.RocketReceiptEventPublisher;
import org.apache.rocketmq.client.producer.DefaultMQProducer;
import org.apache.rocketmq.spring.core.RocketMQTemplate;
import org.apache.rocketmq.spring.support.RocketMQMessageConverter;

import java.util.UUID;

/** 使用临时 NameServer 和 Broker 验证发送端不误报成功，重投沿用事件号。 */
public class ReceiptBrokerProbe {

    public static void main(String[] args) throws Exception {
        String uid = UUID.randomUUID().toString().replace("-", "");
        DefaultMQProducer producer = new DefaultMQProducer("haiyuProbe" + uid);
        producer.setNamesrvAddr("127.0.0.1:" + Integer.parseInt(args[0]));
        producer.setVipChannelEnabled(false);
        producer.setRetryTimesWhenSendFailed(0);
        producer.setSendMsgTimeout(3000);
        RocketMQTemplate template = new RocketMQTemplate();
        template.setProducer(producer);
        template.setMessageConverter(new RocketMQMessageConverter().getMessageConverter());
        RocketReceiptEventPublisher publisher = new RocketReceiptEventPublisher(template, "HaiyuProbe");
        TenantContextHolder.setTenantId(8L);
        try {
            template.afterPropertiesSet();
            try {
                if (publisher.publish(event(uid, 1))) {
                    throw new AssertionError("unexpected ACK while broker unavailable");
                }
            } catch (org.springframework.messaging.MessagingException expected) {
                Throwable cause = expected.getMostSpecificCause();
                if (!(cause instanceof org.apache.rocketmq.client.exception.MQClientException)
                        || !cause.getMessage().contains("No route info")) {
                    throw expected;
                }
                System.out.println("NO_ACK " + uid);
            }

            // 控制脚本启动 Broker 后，再以原事件号投递，避免依赖固定启动时长。
            System.out.println("START_BROKER");
            if (System.in.read() != 'Y') {
                throw new AssertionError("broker startup failed");
            }
            if (!publisher.publish(event(uid, 2))) {
                throw new AssertionError("no ACK after broker startup");
            }
            System.out.println("ACK " + uid);
        } finally {
            template.destroy();
            TenantContextHolder.clear();
        }
    }

    private static Event event(String uid, int attempt) {
        return new Event(1, 8, uid, "CHANNEL_RECEIPT", 123, "{}", attempt);
    }
}
