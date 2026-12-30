package cn.iocoder.yudao.module.haiyu.service.mini.finance;

import cn.iocoder.yudao.module.pay.controller.admin.notify.PayNotifyController;
import cn.iocoder.yudao.module.pay.framework.pay.config.PayProperties;
import cn.iocoder.yudao.module.pay.framework.pay.core.client.PayClient;
import cn.iocoder.yudao.module.pay.framework.pay.core.client.dto.order.PayOrderRespDTO;
import cn.iocoder.yudao.module.pay.framework.pay.core.client.dto.refund.PayRefundRespDTO;
import cn.iocoder.yudao.module.pay.service.channel.PayChannelService;
import cn.iocoder.yudao.module.pay.service.order.PayOrderService;
import cn.iocoder.yudao.module.pay.service.refund.PayRefundService;
import org.junit.jupiter.api.Test;
import org.springframework.test.util.ReflectionTestUtils;

import java.util.Map;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.verifyNoInteractions;
import static org.mockito.Mockito.when;

/** 用测试替身观察验签与分发顺序，不能代替真实渠道的签名联调。 */
class MiniNotificationTest {

    private final PayProperties properties = new PayProperties();
    private final PayChannelService channels = mock(PayChannelService.class);
    private final PayOrderService orders = mock(PayOrderService.class);
    private final PayRefundService refunds = mock(PayRefundService.class);
    private final PayNotifyController controller = new PayNotifyController();

    MiniNotificationTest() {
        ReflectionTestUtils.setField(controller, "payProperties", properties);
        ReflectionTestUtils.setField(controller, "channelService", channels);
        ReflectionTestUtils.setField(controller, "orderService", orders);
        ReflectionTestUtils.setField(controller, "refundService", refunds);
    }

    @Test
    void defaultClosedAndInvalidNotificationsDoNotReachBusinessServices() {
        assertEquals("fail", controller.notifyOrder(7L, Map.of(), "invalid", Map.of()));
        assertEquals("fail", controller.notifyRefund(7L, Map.of(), "invalid", Map.of()));
        verifyNoInteractions(channels);
        properties.setHistoryNotificationsEnabled(true);
        var client = mock(PayClient.class);
        when(channels.getPayClient(7L)).thenReturn(client);
        when(client.parseOrderNotify(Map.of(), "invalid", Map.of())).thenThrow(new IllegalArgumentException());
        when(client.parseRefundNotify(Map.of(), "invalid", Map.of())).thenThrow(new IllegalArgumentException());
        assertThrows(IllegalArgumentException.class, () -> controller.notifyOrder(7L, Map.of(), "invalid", Map.of()));
        assertThrows(IllegalArgumentException.class, () -> controller.notifyRefund(7L, Map.of(), "invalid", Map.of()));
        verifyNoInteractions(orders, refunds);
    }

    @Test
    void historyOnlyVerifiesWithCurrentOrPreviousClient() {
        properties.setHistoryNotificationsEnabled(true);
        var current = mock(PayClient.class);
        var previous = mock(PayClient.class);
        var order = mock(PayOrderRespDTO.class);
        var refund = mock(PayRefundRespDTO.class);
        when(channels.getPayClient(7L)).thenReturn(current);
        when(channels.previousForNotification(7L)).thenReturn(previous);
        when(current.parseOrderNotify(Map.of(), "current", Map.of())).thenReturn(order);
        when(current.parseRefundNotify(Map.of(), "old", Map.of())).thenThrow(new IllegalArgumentException());
        when(previous.parseRefundNotify(Map.of(), "old", Map.of())).thenReturn(refund);
        assertEquals("success", controller.notifyOrder(7L, Map.of(), "current", Map.of()));
        assertEquals("success", controller.notifyRefund(7L, Map.of(), "old", Map.of()));
        verify(orders).notifyOrder(7L, order);
        verify(refunds).notifyRefund(7L, refund);
        assertFalse(properties.isTransactionsEnabled());
    }

}
