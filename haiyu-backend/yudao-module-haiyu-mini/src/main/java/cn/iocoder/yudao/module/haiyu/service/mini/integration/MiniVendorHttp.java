package cn.iocoder.yudao.module.haiyu.service.mini.integration;

import cn.iocoder.yudao.module.haiyu.service.provider.ProviderConnectionCheck;
import cn.iocoder.yudao.module.haiyu.service.provider.ProviderRuntime;
import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.ObjectMapper;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Component;

import java.net.URI;
import java.net.http.HttpRequest;
import java.time.Instant;
import java.util.HexFormat;
import java.util.Map;
import java.util.UUID;

import static cn.iocoder.yudao.framework.common.exception.util.ServiceExceptionUtil.invalidParamException;
import static java.nio.charset.StandardCharsets.UTF_8;

/** 只处理企业归一化网关的请求签名、响应验签和归属校验。 */
@Component
@RequiredArgsConstructor
public class MiniVendorHttp {

    private final MiniVendorTransport transport;
    private final ProviderRuntime runtime;
    private final ObjectMapper mapper;
    private final ProviderConnectionCheck connections;

    /** 将业务请求绑定到指定服务账号，返回结果必须通过网关签名校验。 */
    public JsonNode bridge(String type, long account, String action, String request, Object data) {
        return bridge(type, account, action, request, data, null);
    }

    /** 使用指定服务账号发起网关请求并核对响应归属。 */
    public JsonNode bridge(
            String type,
            long account,
            String action,
            String request,
            Object data,
            String expectedVersion) {
        String target = connections.requireBridge(type);
        var access = runtime.use(type);
        if (access.route().id() != account || (expectedVersion != null && !expectedVersion.equals(access.route().version()))) {
            throw invalidParamException("服务账号已变更");
        }
        var c = access.data();
        try {
            String body = mapper.writeValueAsString(Map.of("tenant", access.route().tenant(), "account", account,
                    "service", type, "action", action, "request", request, "data", data));
            String nonce = UUID.randomUUID().toString();
            long seconds = Instant.now().getEpochSecond();
            String canonical = "request\n" + seconds + "\n" + nonce + "\n" + MiniVendorTransport.hash(body);
            String signature = HexFormat.of().formatHex(MiniVendorTransport.mac(c.apiSecret().getBytes(UTF_8), canonical));
            var result = transport.send(HttpRequest.newBuilder(URI.create(target)).header("Content-Type", "application/json")
                    .header("X-Key", c.apiKey()).header("X-Nonce", nonce).header("X-Time", String.valueOf(seconds))
                    .header("X-Signature", signature).POST(HttpRequest.BodyPublishers.ofString(body)), nonce, c.apiSecret());
            if (!request.equals(result.path("request").asText()) || result.path("tenant").asLong() != runtime.tenant()
                    || account != result.path("account").asLong() || !action.equals(result.path("action").asText())
                    || !type.equals(result.path("service").asText())) throw invalidParamException("回执归属错误");
            return result;
        } catch (InterruptedException ex) {
            Thread.currentThread().interrupt();
            throw invalidParamException("服务中断");
        } catch (Exception ex) {
            throw invalidParamException("未取得有效服务回执");
        }
    }

}
