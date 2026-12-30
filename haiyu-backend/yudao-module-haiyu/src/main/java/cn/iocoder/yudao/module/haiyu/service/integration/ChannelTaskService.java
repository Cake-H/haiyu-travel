package cn.iocoder.yudao.module.haiyu.service.integration;

import java.util.List;

/** 后台渠道任务，仅向持有企业全量数据权限的操作员开放。 */
public interface ChannelTaskService {

    record Task(long id, String number, String status, String detail) {
    }

    /** 分页读取游标之后的未成功任务，不暴露回执原文。 */
    List<Task> jobs(long after);

    /** 为符合重试条件的渠道任务登记人工处理原因。 */
    void retry(long id, String reason);
}
