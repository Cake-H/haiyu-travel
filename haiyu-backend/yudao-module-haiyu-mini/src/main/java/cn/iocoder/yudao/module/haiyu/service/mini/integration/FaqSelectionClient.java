package cn.iocoder.yudao.module.haiyu.service.mini.integration;

import cn.iocoder.yudao.module.haiyu.service.provider.ProviderRuntime;
import com.fasterxml.jackson.databind.ObjectMapper;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Component;

import java.net.URI;
import java.net.http.HttpRequest;
import java.util.Map;

/** 仅传入预定义意图与企业已发布的主题。 */
@Component
@RequiredArgsConstructor
public class FaqSelectionClient {

    private final MiniVendorTransport transport;
    private final ProviderRuntime runtime;
    private final ObjectMapper mapper;

    /** 仅在给定主题中选择答案，调用方还需校验返回序号。 */
    public int chooseFaq(String question, java.util.List<String> topics) throws Exception {
        var c = runtime.use("GPT").data();
        String body = mapper.writeValueAsString(Map.of("model", c.field("model"), "messages", java.util.List.of(
                Map.of("role", "system", "content", "只返回匹配主题在数组中的下标，从0开始。无匹配返回-1。"),
                Map.of("role", "user", "content", mapper.writeValueAsString(Map.of("topics", topics,"question", question))))));
        var json = transport.send(HttpRequest.newBuilder(URI.create("https://api.openai.com/v1/chat/completions"))
                .header("Authorization", "Bearer " + c.apiKey()).header("Content-Type","application/json")
                .POST(HttpRequest.BodyPublishers.ofString(body)), null, null);
        return Integer.parseInt(json.path("choices").path(0).path("message").path("content").asText().trim());
    }

}
