package cn.iocoder.yudao.module.haiyu.service.mini.integration;

import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.ObjectMapper;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Component;

import javax.crypto.Mac;
import javax.crypto.spec.SecretKeySpec;
import java.net.http.HttpClient;
import java.net.http.HttpRequest;
import java.net.http.HttpResponse;
import java.security.MessageDigest;
import java.time.Duration;
import java.util.HexFormat;

import static cn.iocoder.yudao.framework.common.exception.util.ServiceExceptionUtil.invalidParamException;
import static java.nio.charset.StandardCharsets.UTF_8;

/** 共用受限 HTTP 客户端，禁止自动重定向和超大响应。 */
@Component
@RequiredArgsConstructor
public class MiniVendorTransport {

    private static final int MAX_RESPONSE = 24 * 1024 * 1024;
    private final HttpClient http = HttpClient.newBuilder().connectTimeout(Duration.ofSeconds(4))
            .followRedirects(HttpClient.Redirect.NEVER).build();
    private final ObjectMapper mapper;

    /** 根据请求内容计算渠道要求的认证摘要。 */
    static byte[] mac(byte[] key, String data) throws Exception {
        Mac mac = Mac.getInstance("HmacSHA256");
        mac.init(new SecretKeySpec(key, "HmacSHA256"));
        return mac.doFinal(data.getBytes(UTF_8));
    }

    /** 对消息正文计算摘要以绑定请求和响应。 */
    static String hash(String text) throws Exception {
        return HexFormat.of().formatHex(MessageDigest.getInstance("SHA-256").digest(text.getBytes(UTF_8)));
    }

    /** 需要验签时将请求随机值绑定到响应，校验通过后再解析。 */
    JsonNode send(HttpRequest.Builder request, String nonce, String secret) throws Exception {
        var response = http.send(request.timeout(Duration.ofSeconds(12)).build(), HttpResponse.BodyHandlers.ofInputStream());
        try (var stream = response.body()) {
            if (response.statusCode() != 200) {
                throw invalidParamException("外部服务不可用");
            }
            byte[] raw = stream.readNBytes(MAX_RESPONSE + 1);
            if (raw.length > MAX_RESPONSE) {
                throw invalidParamException("外部回执过大");
            }
            if (secret != null) {
                byte[] signature = HexFormat.of().parseHex(response.headers().firstValue("X-Signature").orElse(""));
                byte[] expected = mac(secret.getBytes(UTF_8), "response\n" + nonce + "\n" + hash(new String(raw, UTF_8)));
                if (!MessageDigest.isEqual(signature, expected)) {
                    throw invalidParamException("回执签名无效");
                }
            }
            return mapper.readTree(raw);
        }
    }

}
