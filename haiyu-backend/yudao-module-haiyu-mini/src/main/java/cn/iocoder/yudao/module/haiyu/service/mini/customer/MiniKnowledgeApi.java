package cn.iocoder.yudao.module.haiyu.service.mini.customer;

import java.util.Optional;

/** 门店公开知识库的检索端口。实现方只能检索已发布、可向当前门店顾客展示的内容。 */
public interface MiniKnowledgeApi {

    /** 未找到可用的已发布答案时返回空，由调用方引导转人工。 */
    Optional<String> answer(long tenant, long storeId, String question);
}
