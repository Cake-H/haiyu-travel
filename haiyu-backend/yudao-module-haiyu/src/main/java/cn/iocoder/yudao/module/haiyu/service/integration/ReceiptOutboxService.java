package cn.iocoder.yudao.module.haiyu.service.integration;

import java.util.List;

/** 管理渠道回执对应的本地待发布事件。 */
public interface ReceiptOutboxService {

    record Event(long id, long tenant, String uid, String type, long receipt, String payload, int attempt) {
    }

    /** 在业务事务内记录待发布事件，外部消息发送由后台任务负责。 */
    void capture(String key);

    /** 获取本企业待发布事件编号。 */
    List<Long> pending();

    /** 领取事件并返回重试批次。 */
    Event claim(long id);

    /** 根据消息代理确认结果完成或延迟本次投递。 */
    boolean finish(Event event, boolean sent);

}
