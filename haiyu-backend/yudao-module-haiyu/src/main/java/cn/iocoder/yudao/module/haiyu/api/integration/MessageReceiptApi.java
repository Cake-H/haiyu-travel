package cn.iocoder.yudao.module.haiyu.api.integration;

import cn.iocoder.yudao.module.haiyu.enums.integration.MessageState;

import java.util.Map;

public interface MessageReceiptApi {

    long requireOrder(String number);

    Map<String, String> delivery(String number);

    boolean claim(String number, String type, Long accountId, String version);

    void record(String number, String type, MessageState state, String serial);

    boolean allowRetry(long id, String reason);

}
