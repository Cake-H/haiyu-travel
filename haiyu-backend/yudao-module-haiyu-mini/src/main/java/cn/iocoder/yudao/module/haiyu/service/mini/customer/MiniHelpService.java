package cn.iocoder.yudao.module.haiyu.service.mini.customer;

import cn.iocoder.yudao.framework.common.util.json.JsonUtils;
import cn.iocoder.yudao.module.haiyu.api.customer.CustomerAccessApi;
import cn.iocoder.yudao.module.haiyu.api.customer.CustomerCenterApi;
import cn.iocoder.yudao.module.haiyu.api.rental.RentalOfferApi;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Positive;
import jakarta.validation.constraints.Size;
import lombok.RequiredArgsConstructor;
import org.springframework.beans.factory.ObjectProvider;
import org.springframework.stereotype.Service;

import java.util.List;

/** 从已发布的帮助内容中选择答复。 */
@Service
@RequiredArgsConstructor
public class MiniHelpService {

    private final CustomerAccessApi access;
    private final RentalOfferApi stores;
    private final CustomerCenterApi center;
    private final ObjectProvider<MiniKnowledgeApi> providers;

    public record Question(@Positive long storeId, @NotBlank @Size(max = 300) String text) {}
    public record Answer(String text, boolean human) {}
    private record Entry(List<String> terms, String text) {}

    /** 优先匹配本地词条，知识库不可用或未命中时引导转人工。 */
    public Answer ask(Question question) {
        long tenant = access.account().tenant();
        long store = stores.active(question.storeId()).id();
        var entries = center.publishedFaq(store);
        String text = question.text().trim();
        for (String config : entries) {
            for (Entry entry : JsonUtils.parseArray(config, Entry.class)) {
                if (entry.terms().stream().anyMatch(term -> !term.isBlank() && text.contains(term))) {
                    return new Answer(entry.text(), false);
                }
            }
        }
        var adapter = providers.getIfUnique();
        if (adapter != null && !text.matches(".*[0-9]{7,}.*")) {
            try {
                var response = adapter.answer(tenant, store, text);
                if (response.isPresent() && !response.get().isBlank()) {
                    return new Answer(response.get(), false);
                }
            } catch (RuntimeException unavailable) {
                return new Answer("暂时无法查询知识库，请转人工。", true);
            }
        }
        return new Answer("没有找到合适的解答，请转人工。", true);
    }
}
