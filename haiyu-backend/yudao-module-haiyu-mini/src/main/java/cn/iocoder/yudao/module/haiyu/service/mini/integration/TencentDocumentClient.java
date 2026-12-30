package cn.iocoder.yudao.module.haiyu.service.mini.integration;

import cn.iocoder.yudao.module.haiyu.service.provider.ProviderRuntime;
import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.ObjectMapper;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Component;

import java.net.URI;
import java.net.http.HttpRequest;
import java.time.Instant;
import java.time.ZoneOffset;
import java.util.HexFormat;
import java.util.Locale;
import java.util.Map;

import static cn.iocoder.yudao.framework.common.exception.util.ServiceExceptionUtil.invalidParamException;
import static java.nio.charset.StandardCharsets.UTF_8;

/** 腾讯证件识别与身份一致性核验。 */
@Component
@RequiredArgsConstructor
public class TencentDocumentClient {

    private final MiniVendorTransport transport;
    private final ProviderRuntime runtime;
    private final ObjectMapper mapper;

    /** 签名字段与芋道 TencentSmsClient 的 TC3 规则一致。 */
    public JsonNode tencent(
            String action,
            long expected,
            String version,
            Map<String, String> params) throws Exception {
        if (!java.util.Set.of("IdCardVerification", "DriverLicenseOCR", "IDCardOCR").contains(action)) {
            throw invalidParamException("不支持的核验动作");
        }
        boolean identity = "IdCardVerification".equals(action);
        var account = runtime.use(identity ? "IDENTITY" : "OCR");
        if (account.route().id() != expected || !account.route().version().equals(version)) {
            throw invalidParamException("核验账号已变更");
        }
        var c = account.data();
        String service = identity ? "faceid" : "ocr";
        String host = service + ".tencentcloudapi.com";
        String body = mapper.writeValueAsString(params);
        String mime = "application/json; charset=utf-8";
        String headers = "content-type;host;x-tc-action";
        String canonical = "POST\n/\n\ncontent-type:" + mime + "\nhost:" + host + "\nx-tc-action:"
                + action.toLowerCase(Locale.ROOT) + "\n\n" + headers + "\n" + MiniVendorTransport.hash(body);
        Instant now = Instant.now();
        String date = now.atZone(ZoneOffset.UTC).toLocalDate().toString();
        String scope = date + "/" + service + "/tc3_request";
        String message = "TC3-HMAC-SHA256\n" + now.getEpochSecond() + "\n" + scope + "\n" + MiniVendorTransport.hash(canonical);
        byte[] key = MiniVendorTransport.mac(MiniVendorTransport.mac(MiniVendorTransport.mac(("TC3" + c.apiSecret()).getBytes(UTF_8), date), service), "tc3_request");
        String auth = "TC3-HMAC-SHA256 Credential=" + c.apiKey() + "/" + scope + ", SignedHeaders=" + headers
                + ", Signature=" + HexFormat.of().formatHex(MiniVendorTransport.mac(key, message));
        var response = transport.send(HttpRequest.newBuilder(URI.create("https://" + host + "/")).header("Content-Type", mime)
                .header("X-TC-Action", action).header("X-TC-Timestamp", String.valueOf(now.getEpochSecond()))
                .header("X-TC-Version", identity ? "2018-03-01" : "2018-11-19").header("Authorization", auth)
                .POST(HttpRequest.BodyPublishers.ofString(body)), null, null).path("Response");
        if (response.has("Error") || response.path("RequestId").asText().isBlank()) {
            throw invalidParamException("核验服务未返回有效结果");
        }
        return response;
    }

}
