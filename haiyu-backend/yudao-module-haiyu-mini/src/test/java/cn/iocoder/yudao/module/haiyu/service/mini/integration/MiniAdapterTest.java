package cn.iocoder.yudao.module.haiyu.service.mini.integration;

import cn.iocoder.yudao.module.haiyu.service.mini.customer.MiniIdentityService;
import cn.iocoder.yudao.framework.common.exception.ServiceException;
import cn.iocoder.yudao.module.haiyu.service.provider.ProviderAccountService.Provider;
import cn.iocoder.yudao.module.haiyu.service.provider.ProviderRuntime;
import com.fasterxml.jackson.databind.ObjectMapper;
import org.junit.jupiter.api.Test;
import org.springframework.mock.env.MockEnvironment;

import java.time.LocalDate;
import java.util.Map;

import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.Mockito.*;

class MiniAdapterTest {
    private final ObjectMapper mapper = new ObjectMapper();
    private final MiniIdentityService identities = mock(MiniIdentityService.class);
    private final MiniProviderService tasks = mock(MiniProviderService.class);
    private final ProviderRuntime runtime = mock(ProviderRuntime.class);
    private final TencentDocumentClient http = mock(TencentDocumentClient.class);

    @Test
    void rejectsUnregisteredAndInsecureEndpointsBeforeLoadingCredentials() {
        var env = new MockEnvironment();
        var transport = new MiniVendorTransport(mapper);
        var gateway = new MiniVendorHttp(transport, runtime, mapper,
                new cn.iocoder.yudao.module.haiyu.service.provider.ProviderConnectionCheck(env));
        assertThrows(ServiceException.class,()->gateway.bridge("SIGN",4,"SUBMIT","no", Map.of()));
        env.setProperty("haiyu.provider.bridge.sign","http://unauthorized.invalid/app");
        assertThrows(ServiceException.class,()->gateway.bridge("SIGN",4,"SUBMIT","no", Map.of()));
        verifyNoInteractions(runtime);
    }

    @Test
    void bridgeBindsSignatureToNonceAndTenant() throws Exception {
        var env = new MockEnvironment().withProperty("haiyu.provider.bridge.sign","https://adapter.invalid/sign");
        var transport = new MiniVendorTransport(mapper);
        var gateway = new MiniVendorHttp(transport, runtime, mapper,
                new cn.iocoder.yudao.module.haiyu.service.provider.ProviderConnectionCheck(env));
        var client = mock(java.net.http.HttpClient.class);
        org.springframework.test.util.ReflectionTestUtils.setField(transport, "http", client);
        var route = new ProviderRuntime.Route(601,4,"SIGN",Provider.TENCENT,"local:v1",null);
        var credentials = new cn.iocoder.yudao.module.haiyu.service.provider.ProviderCredentials("key","test-signature",null);
        when(runtime.use("SIGN")).thenReturn(new ProviderRuntime.Access(route,credentials));
        when(runtime.tenant()).thenReturn(601L);
        var attempts = new java.util.concurrent.atomic.AtomicInteger();
        when(client.send(any(),any())).thenAnswer(invocation -> {
            int i = attempts.incrementAndGet();
            java.net.http.HttpRequest req = invocation.getArgument(0);
            String nonce = req.headers().firstValue("X-Nonce").orElseThrow();
            String json = mapper.writeValueAsString(Map.of("request","request-1","account",4,"tenant",i==2?602:601,
                    "service","SIGN","action","SUBMIT","status","PENDING"));
            var mac = javax.crypto.Mac.getInstance("HmacSHA256");
            mac.init(new javax.crypto.spec.SecretKeySpec("test-signature".getBytes(java.nio.charset.StandardCharsets.UTF_8),"HmacSHA256"));
            var hex = java.util.HexFormat.of();
            byte[] data = json.getBytes(java.nio.charset.StandardCharsets.UTF_8);
            String msg = "response\n"+(i==3?"wrong":nonce)+"\n"+hex.formatHex(java.security.MessageDigest.getInstance("SHA-256").digest(data));
            String signature = hex.formatHex(mac.doFinal(msg.getBytes(java.nio.charset.StandardCharsets.UTF_8)));
            java.net.http.HttpResponse<java.io.InputStream> response = mock(java.net.http.HttpResponse.class);
            when(response.body()).thenReturn(new java.io.ByteArrayInputStream(data));
            when(response.statusCode()).thenReturn(200);
            when(response.headers()).thenReturn(java.net.http.HttpHeaders.of(Map.of("X-Signature",java.util.List.of(signature)),(a,b)->true));
            return response;
        });
        assertEquals("PENDING",gateway.bridge("SIGN",4,"SUBMIT","request-1",Map.of()).path("status").asText());
        assertThrows(ServiceException.class,()->gateway.bridge("SIGN",4,"SUBMIT","request-1",Map.of()));
        assertThrows(ServiceException.class,()->gateway.bridge("SIGN",4,"SUBMIT","request-1",Map.of()));
    }

    @Test
    void bindsAllFourImagesToSameRequestThenVerifiesRealName() throws Exception {
        when(runtime.require("IDENTITY")).thenReturn(new ProviderRuntime.Route(601,9,"IDENTITY",Provider.TENCENT,"local:v1",null));
        when(identities.document(eq("r"),eq(7L),anyInt())).thenReturn(new byte[]{1,2});
        when(http.tencent(eq("IDCardOCR"),eq(7L),eq("local:v1"),anyMap())).thenReturn(
                mapper.valueToTree(Map.of("Name","测试","IdNum","123456789012345678")),
                mapper.valueToTree(Map.of("ValidDate","2020.01.01-长期")));
        when(http.tencent(eq("DriverLicenseOCR"),eq(7L),eq("local:v1"),anyMap())).thenReturn(
                mapper.valueToTree(Map.of("Name","测试","CardCode","123456789012345678","Class","C1",
                        "StartDate","2021-01-01","EndDate","2036-12-30")),
                mapper.valueToTree(Map.of("Name","测试","CardCode","12345*****678")));
        when(http.tencent("IdCardVerification",9,"local:v1",Map.of("Name","测试","IdCard","123456789012345678")))
                .thenReturn(mapper.valueToTree(Map.of("Result","0","RequestId","ok")));
        new MiniDocumentAdapter(tasks, identities, http).process("r",7,"local:v1",runtime.require("IDENTITY"));
        for (int i=0;i<4;i++) verify(identities).document("r",7,i);
        verify(identities).verifiedDocuments("r",7,new MiniIdentityService.Documents("测试","123456789012345678",
                "测试","123456789012345678","C1",null, LocalDate.of(2021,1,1),
                LocalDate.of(2036,12,30),"ok",true));
    }

    @Test
    void mixedImagesDoNotAdvanceIdentity() throws Exception {
        when(runtime.require("IDENTITY")).thenReturn(new ProviderRuntime.Route(601,9,"IDENTITY",Provider.TENCENT,"local:v1",null));
        when(identities.document(eq("r"),eq(7L),anyInt())).thenReturn(new byte[]{1,2});
        when(http.tencent(anyString(),eq(7L),eq("local:v1"),anyMap())).thenReturn(
                mapper.valueToTree(Map.of("Name","甲","IdNum","123456789012345678")),
                mapper.valueToTree(Map.of("ValidDate","2020.01.01-长期")),
                mapper.valueToTree(Map.of("Name","乙","CardCode","123456789012345678")),
                mapper.valueToTree(Map.of("Name","乙","CardCode","123456789012345678")));
        new MiniDocumentAdapter(tasks, identities, http).process("r",7,"local:v1",runtime.require("IDENTITY"));
        verify(tasks).reject("r",7);
        verify(http,never()).tencent(eq("IdCardVerification"),anyLong(),anyString(),anyMap());
    }

    @Test
    void unsupportedVerificationDoesNotConsumeQuota() {
        var client = new TencentDocumentClient(new MiniVendorTransport(mapper), runtime, mapper);
        assertThrows(ServiceException.class, () -> client.tencent("UNKNOWN", 7, "local:v1", Map.of()));
        verifyNoInteractions(runtime);
    }

}
