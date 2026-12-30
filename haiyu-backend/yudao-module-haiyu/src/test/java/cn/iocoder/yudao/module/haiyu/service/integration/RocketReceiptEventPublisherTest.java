package cn.iocoder.yudao.module.haiyu.service.integration;

import cn.iocoder.yudao.framework.common.exception.ServiceException;
import cn.iocoder.yudao.framework.tenant.core.context.TenantContextHolder;
import org.apache.rocketmq.client.producer.SendResult;
import org.apache.rocketmq.client.producer.SendStatus;
import org.apache.rocketmq.spring.core.RocketMQTemplate;
import org.apache.rocketmq.spring.support.RocketMQHeaders;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.Test;
import org.mockito.ArgumentCaptor;
import org.springframework.messaging.Message;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.times;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.verifyNoInteractions;
import static org.mockito.Mockito.when;

class RocketReceiptEventPublisherTest {

    private final RocketMQTemplate template = mock(RocketMQTemplate.class);
    private final RocketReceiptEventPublisher publisher = new RocketReceiptEventPublisher(template, "receipt-test");
    private final ReceiptOutboxService.Event event = new ReceiptOutboxService.Event(
            1, 8, "fixture", "channel.receipt_finalized", 2, "{}", 1);

    @AfterEach
    void clear() {
        TenantContextHolder.clear();
    }

    @Test
    void rejectsCrossTenantBeforeSending() {
        TenantContextHolder.setTenantId(9L);
        assertThrows(ServiceException.class, () -> publisher.publish(event));
        TenantContextHolder.setTenantId(8L);
        TenantContextHolder.setIgnore(true);
        assertThrows(ServiceException.class, () -> publisher.publish(event));
        verifyNoInteractions(template);
    }

    @Test
    void requiresBrokerAckAndKeepsEventKey() {
        TenantContextHolder.setTenantId(8L);
        SendResult timeout = new SendResult();
        timeout.setSendStatus(SendStatus.FLUSH_DISK_TIMEOUT);
        SendResult ok = new SendResult();
        ok.setSendStatus(SendStatus.SEND_OK);
        when(template.syncSend(eq("receipt-test"), any(Message.class))).thenReturn(timeout, ok);
        assertFalse(publisher.publish(event));
        assertTrue(publisher.publish(event));
        var sent = ArgumentCaptor.forClass(Message.class);
        verify(template, times(2)).syncSend(eq("receipt-test"), sent.capture());
        sent.getAllValues().forEach(message -> assertEquals(event.uid(), message.getHeaders().get(RocketMQHeaders.KEYS)));
    }

}
