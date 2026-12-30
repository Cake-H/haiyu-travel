package cn.iocoder.yudao.module.haiyu.controller.app.mini;

import cn.hutool.crypto.digest.HMac;
import cn.hutool.crypto.digest.HmacAlgorithm;
import cn.iocoder.yudao.framework.common.exception.ServiceException;
import cn.iocoder.yudao.framework.tenant.core.context.TenantContextHolder;
import cn.iocoder.yudao.module.haiyu.api.customer.CustomerAccessApi;
import cn.iocoder.yudao.module.haiyu.api.finance.RentalRefundApi;
import cn.iocoder.yudao.module.haiyu.service.mini.finance.MiniCheckoutService;
import cn.iocoder.yudao.module.haiyu.service.mini.finance.MiniPaymentService;
import cn.iocoder.yudao.module.haiyu.service.mini.integration.MiniChannelService;
import cn.iocoder.yudao.module.haiyu.service.mini.integration.MiniProviderService;
import cn.iocoder.yudao.module.haiyu.service.mini.integration.TencentMapClient;
import cn.iocoder.yudao.module.haiyu.service.provider.ProviderRuntime;
import cn.iocoder.yudao.module.pay.api.notify.dto.PayOrderNotifyReqDTO;
import cn.iocoder.yudao.module.pay.api.notify.dto.PayRefundNotifyReqDTO;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.Test;
import org.springframework.mock.web.MockHttpServletRequest;
import org.springframework.test.util.ReflectionTestUtils;

import java.nio.charset.StandardCharsets;

import static cn.iocoder.yudao.framework.common.exception.enums.GlobalErrorCodeConstants.FORBIDDEN;
import static cn.iocoder.yudao.framework.common.exception.util.ServiceExceptionUtil.exception;
import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.Mockito.*;

class MiniPaymentControllerSecurityTest {

    @AfterEach
    void tearDown() {
        TenantContextHolder.clear();
    }

    @Test
    void internalNotifyRequiresValidHmacWhenSecretConfigured() {
        MiniCheckoutService checkout = mock(MiniCheckoutService.class);
        MiniPaymentService payment = mock(MiniPaymentService.class);
        RentalRefundApi refunds = mock(RentalRefundApi.class);
        var controller = new MiniPaymentController(checkout, payment, refunds);
        String secret = "test-internal-pay-notify-secret-32bytes!!";
        ReflectionTestUtils.setField(controller, "internalNotifySecret", secret);

        TenantContextHolder.setTenantId(173L);
        var event = PayOrderNotifyReqDTO.builder().payOrderId(99L).merchantOrderId("ORD-99").build();
        MockHttpServletRequest request = new MockHttpServletRequest();
        request.setRemoteAddr("10.0.0.8");

        assertThrows(ServiceException.class, () -> controller.notifyOrder(event, null, null, request));
        assertThrows(ServiceException.class, () -> controller.notifyOrder(event, "1", "bad-sig", request));

        String ts = String.valueOf(System.currentTimeMillis() / 1000);
        String canonical = "173\nORDER\n99\nORD-99\n" + ts;
        String sig = new HMac(HmacAlgorithm.HmacSHA256, secret.getBytes(StandardCharsets.UTF_8)).digestHex(canonical);
        assertTrue(controller.notifyOrder(event, ts, sig, request).getData());
        verify(payment).sync(99L, "ORD-99");
    }

    @Test
    void internalRefundNotifyRestrictsToLoopbackWhenSecretBlank() {
        MiniCheckoutService checkout = mock(MiniCheckoutService.class);
        MiniPaymentService payment = mock(MiniPaymentService.class);
        RentalRefundApi refunds = mock(RentalRefundApi.class);
        var controller = new MiniPaymentController(checkout, payment, refunds);
        ReflectionTestUtils.setField(controller, "internalNotifySecret", "");

        TenantContextHolder.setTenantId(173L);
        var event = PayRefundNotifyReqDTO.builder().payRefundId(88L).merchantRefundId("REF-88").build();

        MockHttpServletRequest external = new MockHttpServletRequest();
        external.setRemoteAddr("203.0.113.5");
        assertThrows(ServiceException.class, () -> controller.refund(event, null, null, external));
        verify(refunds, never()).reconcile(anyLong(), anyString());

        MockHttpServletRequest local = new MockHttpServletRequest();
        local.setRemoteAddr("127.0.0.1");
        assertTrue(controller.refund(event, null, null, local).getData());
        verify(refunds).reconcile(88L, "REF-88");
    }

    @Test
    void channelAddressRejectsDisabledMemberBeforeCallingTencentMap() {
        CustomerAccessApi access = mock(CustomerAccessApi.class);
        when(access.account()).thenThrow(exception(FORBIDDEN));
        TencentMapClient map = mock(TencentMapClient.class);
        var controller = new MiniChannelController(
                mock(MiniChannelService.class),
                mock(ProviderRuntime.class),
                mock(MiniProviderService.class),
                map,
                access);

        assertThrows(ServiceException.class,
                () -> controller.address(new MiniChannelController.Point(30.65, 104.06)));
        verifyNoInteractions(map);
    }
}
