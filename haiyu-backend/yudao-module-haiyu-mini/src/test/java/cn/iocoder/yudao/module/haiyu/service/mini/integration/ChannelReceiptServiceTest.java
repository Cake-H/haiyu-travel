package cn.iocoder.yudao.module.haiyu.service.mini.integration;

import cn.iocoder.yudao.framework.common.exception.ServiceException;
import cn.iocoder.yudao.module.haiyu.api.integration.ChannelCallbackApi;
import cn.iocoder.yudao.module.haiyu.api.integration.ChannelCallbackApi.Ticket;
import cn.iocoder.yudao.module.haiyu.service.provider.ProviderCredentials;
import cn.iocoder.yudao.module.haiyu.service.provider.ProviderRuntime;
import com.fasterxml.jackson.databind.ObjectMapper;
import com.fasterxml.jackson.databind.node.ObjectNode;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;

import javax.crypto.Mac;
import javax.crypto.spec.SecretKeySpec;
import java.security.MessageDigest;
import java.time.Instant;
import java.util.HexFormat;
import java.util.Map;

import static java.nio.charset.StandardCharsets.UTF_8;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.mockito.Mockito.*;

/** 单独验证回执入口，持久化与凭据轮换另由隔离数据库用例覆盖。 */
class ChannelReceiptServiceTest {

    private static final String KEY = "release:order1";
    private static final String SECRET = "test-only-previous-version";
    private final ProviderRuntime runtime = mock(ProviderRuntime.class);
    private final ChannelCallbackApi callbacks = mock(ChannelCallbackApi.class);
    private final MiniProviderService tasks = mock(MiniProviderService.class);
    private final ObjectMapper mapper = new ObjectMapper();
    private final ChannelReceiptService service = new ChannelReceiptService(
            mock(), mock(), runtime, callbacks, mock(), tasks, mock(), mapper, mock(), mock(), mock());
    private final ObjectNode event = mapper.createObjectNode().put("tenant", 8).put("account", 2)
            .put("service", "CREDIT").put("action", "RELEASE").put("request", KEY)
            .put("reference", "serial").put("amountCent", 1500).put("status", "SUCCESS");

    @BeforeEach
    void prepare() {
        when(runtime.tenant()).thenReturn(8L);
        when(runtime.receipt(2, "CREDIT", "local:v1")).thenReturn(new ProviderCredentials("id", SECRET, null));
        when(callbacks.lock(KEY)).thenReturn(ticket("WAIT", null));
    }

    @Test
    void rejectsInvalidSignature() {
        reject("wrong-secret");
    }

    @Test
    void verifiesWithVersionPinnedBeforeRotation() throws Exception {
        accept(SECRET);
        verify(runtime).receipt(2, "CREDIT", "local:v1");
        verify(tasks).released(2, "order1", "serial", 1500L);
        verify(callbacks).finish(KEY, "SUCCESS", digest());
    }

    @Test
    void ignoresIdenticalReplay() throws Exception {
        when(callbacks.lock(KEY)).thenReturn(ticket("SUCCESS", digest()));
        accept(SECRET);
        unchanged();
    }

    @Test
    void rejectsConflictingTerminalReceipt() throws Exception {
        when(callbacks.lock(KEY)).thenReturn(ticket("SUCCESS", digest()));
        event.put("status", "REJECTED");
        reject(SECRET);
    }

    @Test
    void rejectsDifferentTenantBeforeLookup() {
        event.put("tenant", 9);
        reject(SECRET);
        verify(callbacks, never()).lock(anyString());
    }

    @Test
    void rejectsDifferentAccountBeforeLoadingCredentials() {
        event.put("account", 3);
        reject(SECRET);
        verify(runtime, never()).receipt(anyLong(), anyString(), anyString());
    }

    @Test
    void rejectsIncorrectAmount() {
        event.put("amountCent", 1499);
        reject(SECRET);
    }

    @Test
    void rejectsFractionalCent() {
        event.put("amountCent", 1500.1);
        reject(SECRET);
    }

    @Test
    void refusesToCompleteUnsubmittedRequest() {
        when(callbacks.lock(KEY)).thenReturn(ticket("READY", null));
        reject(SECRET);
    }

    @Test
    void acceptanceDoesNotProveMessageDelivery() {
        event.put("service", "SMS").put("action", "MESSAGE").put("delivery", "ACCEPTED");
        when(callbacks.lock(KEY)).thenReturn(new Ticket("SMS", 2, "local:v1", "MESSAGE",
                "ACCEPTED", 0, null, "serial"));
        when(runtime.receipt(2, "SMS", "local:v1")).thenReturn(new ProviderCredentials(
                "id", "unused", null, Map.of("receiptSecret", SECRET)));
        reject(SECRET);
    }

    private Ticket ticket(String state, byte[] digest) {
        return new Ticket("CREDIT", 2, "local:v1", "RELEASE", state, 1500, digest, null);
    }

    private void reject(String secret) {
        assertThrows(ServiceException.class, () -> accept(secret));
        unchanged();
    }

    private void unchanged() {
        verifyNoInteractions(tasks);
        verify(callbacks, never()).finish(anyString(), anyString(), any());
    }

    private byte[] digest() throws Exception {
        return MessageDigest.getInstance("SHA-256").digest(mapper.writeValueAsBytes(event));
    }

    private void accept(String secret) throws Exception {
        long timestamp = Instant.now().getEpochSecond();
        Mac mac = Mac.getInstance("HmacSHA256");
        mac.init(new SecretKeySpec(secret.getBytes(UTF_8), "HmacSHA256"));
        HexFormat hex = HexFormat.of();
        String input = "callback\n" + timestamp + "\n" + hex.formatHex(digest());
        service.accept(timestamp, hex.formatHex(mac.doFinal(input.getBytes(UTF_8))), mapper.writeValueAsBytes(event));
    }
}
