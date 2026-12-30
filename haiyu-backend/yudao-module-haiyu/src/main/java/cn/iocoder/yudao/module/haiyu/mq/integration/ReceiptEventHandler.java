package cn.iocoder.yudao.module.haiyu.mq.integration;

import java.util.Map;

/**
 * 渠道回执事件消费扩展点：由下游业务监听器按 eventType 幂等响应，调用时已绑定合法租户上下文。
 */
public interface ReceiptEventHandler {

    /**
     * 处理已投递的回执事件。
     *
     * @param eventUid  事件全局唯一标识
     * @param tenantId  所属租户编号
     * @param eventType 事件类型
     * @param receiptId 回执记录编号
     * @param payload   事件正文
     */
    void onEvent(String eventUid, long tenantId, String eventType, long receiptId, Map<String, Object> payload);
}
