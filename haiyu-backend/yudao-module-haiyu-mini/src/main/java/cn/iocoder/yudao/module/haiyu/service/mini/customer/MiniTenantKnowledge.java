package cn.iocoder.yudao.module.haiyu.service.mini.customer;

import cn.iocoder.yudao.module.haiyu.api.customer.CustomerCenterApi;
import cn.iocoder.yudao.module.haiyu.service.mini.integration.FaqSelectionClient;

import cn.iocoder.yudao.module.haiyu.service.provider.ProviderRuntime;
import com.fasterxml.jackson.databind.ObjectMapper;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Component;

import java.util.ArrayList;
import java.util.Optional;

/** 按当前企业和门店选择已发布的问答内容。 */
@Component
@RequiredArgsConstructor
public class MiniTenantKnowledge implements MiniKnowledgeApi {

    private final FaqSelectionClient http;
    private final ProviderRuntime runtime;
    private final ObjectMapper mapper;
    private final CustomerCenterApi center;

    /** 外部服务仅返回候选序号，最终答复从本地已发布内容中读取。 */
    @Override
    public Optional<String> answer(long tenant, long storeId, String question) {
        if (tenant != runtime.tenant() || runtime.find("GPT").isEmpty() || question.matches("(?s).*[0-9@].*")) {
            return Optional.empty();
        }
        var topics = new ArrayList<String>();
        var answers = new ArrayList<String>();
        try {
            for (String json : center.publishedFaq(storeId)) {
                for (var entry : mapper.readTree(json)) {
                    topics.add(entry.path("terms").toString());
                    answers.add(entry.path("text").asText());
                }
            }
            if (topics.isEmpty()) {
                return Optional.empty();
            }
            String intent = java.util.List.of("退款","取车","还车","续租","违章","押金","发票","保险","救援","租期","证件","费用")
                    .stream().filter(question::contains).findFirst().orElse("");
            if (intent.isEmpty()) {
                return Optional.empty();
            }
            int i = http.chooseFaq(intent, topics);
            return i >= 0 && i < answers.size() ? Optional.of(answers.get(i)) : Optional.empty();
        } catch (InterruptedException ex) {
            Thread.currentThread().interrupt();
            return Optional.empty();
        } catch (Exception ex) {
            return Optional.empty();
        }
    }
}
