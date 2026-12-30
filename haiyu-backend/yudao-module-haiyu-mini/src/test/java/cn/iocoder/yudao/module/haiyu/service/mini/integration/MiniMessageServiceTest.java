package cn.iocoder.yudao.module.haiyu.service.mini.integration;

import static org.mockito.Mockito.eq;
import cn.iocoder.yudao.module.haiyu.api.customer.CustomerAccessApi;
import cn.iocoder.yudao.module.haiyu.api.integration.MessageReceiptApi;
import cn.iocoder.yudao.module.haiyu.enums.integration.MessageState;
import cn.iocoder.yudao.module.haiyu.service.customer.CustomerAccessServiceImpl;
import cn.iocoder.yudao.module.haiyu.service.provider.ProviderAccountService.Provider;
import cn.iocoder.yudao.module.haiyu.service.provider.ProviderCredentials;
import cn.iocoder.yudao.module.haiyu.service.provider.ProviderRuntime;
import cn.iocoder.yudao.module.system.framework.sms.core.client.SmsClient;
import cn.iocoder.yudao.module.system.framework.sms.core.client.dto.SmsSendRespDTO;
import cn.iocoder.yudao.module.system.api.social.SocialClientApi;
import org.junit.jupiter.api.Test;

import java.util.Map;

import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.mockito.Mockito.any;
import static org.mockito.Mockito.anyLong;
import static org.mockito.Mockito.anyString;
import static org.mockito.Mockito.doReturn;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.spy;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.verifyNoInteractions;
import static org.mockito.Mockito.when;

class MiniMessageServiceTest {

    private final ProviderRuntime runtime = mock(ProviderRuntime.class);
    private final CustomerAccessApi access = mock(CustomerAccessServiceImpl.class);
    private final MessageReceiptApi receipts = mock(MessageReceiptApi.class);
    private final SocialClientApi social = mock(SocialClientApi.class);
    private final SmsClient client = mock(SmsClient.class);
    private final MiniMessageService service = spy(new MiniMessageService(runtime, access, receipts, social));

    MiniMessageServiceTest() {
        var credentials = new ProviderCredentials("app", "test", "tpl", Map.of("receiptSecret", "x".repeat(32), "orderField", "thing1"));
        for (String type : new String[]{"SMS", "NOTICE"}) {
            var route = new ProviderRuntime.Route(8L, 3L, type, Provider.TENCENT, "local:v1", "app");
            var channel = new ProviderRuntime.Access(route, credentials);
            when(runtime.inspect(type)).thenReturn(channel);
            when(runtime.use(type)).thenReturn(channel);
            when(receipts.claim("O", type, 3L, "local:v1")).thenReturn(true);
        }
        when(access.account()).thenReturn(new CustomerAccessApi.Account(8, 9, "test", ""));
        when(access.phone(9L)).thenReturn("13800000000");
        when(receipts.requireOrder("O")).thenReturn(1L);
        doReturn(client).when(service).createClient(any());
    }

    @Test
    void noRecipientNeverConsumesSlot() {
        when(access.phone(9L)).thenThrow(new IllegalStateException());
        assertFalse(service.send("O", true, true));
        verify(receipts, never()).claim(anyString(), anyString(), anyLong(), anyString());
        verify(runtime, never()).use(anyString());
        verifyNoInteractions(social, client);
    }

    @Test
    void rejected() throws Throwable {
        verifySms(new SmsSendRespDTO().setSuccess(false), MessageState.REJECTED, null);
    }

    @Test
    void missingSerialIsUnknown() throws Throwable {
        verifySms(new SmsSendRespDTO().setSuccess(true), MessageState.UNKNOWN, null);
    }

    @Test
    void acceptedIsNotDelivered() throws Throwable {
        verifySms(new SmsSendRespDTO().setSuccess(true).setSerialNo("S"), MessageState.ACCEPTED, "S");
    }

    private void verifySms(SmsSendRespDTO response, MessageState expected, String serial) throws Throwable {
        when(client.sendSms(anyLong(), anyString(), anyString(), any())).thenReturn(response);
        assertFalse(service.send("O", false, true));
        verify(receipts).record("O", "SMS", expected, serial);
    }

    @Test
    void timeoutAndLegacyWaitingNeverResend() throws Throwable {
        when(client.sendSms(anyLong(), anyString(), anyString(), any())).thenThrow(new IllegalStateException());
        assertFalse(service.send("O", false, true));
        verify(receipts).record("O", "SMS", MessageState.UNKNOWN, null);
        for (String state : new String[]{"WAIT", "SUBMITTING", "UNKNOWN", "ACCEPTED", "REJECTED"}) {
            when(receipts.delivery("O")).thenReturn(Map.of("SMS", state));
            assertFalse(service.send("O", false, true));
        }
        when(receipts.delivery("O")).thenReturn(Map.of("SMS", "SUCCESS"));
        assertTrue(service.send("O", false, true));
        verify(client).sendSms(anyLong(), anyString(), anyString(), any());
    }

    @Test
    void submissionKeepsVerifiedTemplateAndRecipient() {
        when(runtime.openId(9L)).thenReturn("receiver");
        when(runtime.require("MINI")).thenReturn(new ProviderRuntime.Route(
                8L, 3L, "MINI", Provider.TENCENT, "local:v1", "app"));
        service.send("O", true, false);
        verify(social).sendBoundSubscribeMessage(any(), eq("tpl"), eq("receiver"));
        verify(receipts).record("O", "NOTICE", MessageState.ACCEPTED, null);
    }

}
