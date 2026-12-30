package cn.iocoder.yudao.module.haiyu.service.integration;

/** 只有取得消息中间件确认才返回 true。消费方按租户和稳定事件号去重。 */
public interface ReceiptEventPublisher {

    /** 返回值表示消息代理是否确认接收，不代表下游业务已处理。 */
    boolean publish(ReceiptOutboxService.Event event);

}
