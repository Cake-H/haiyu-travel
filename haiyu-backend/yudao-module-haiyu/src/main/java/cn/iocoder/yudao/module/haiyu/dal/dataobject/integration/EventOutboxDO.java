package cn.iocoder.yudao.module.haiyu.dal.dataobject.integration;

import cn.iocoder.yudao.framework.tenant.core.db.TenantBaseDO;
import com.baomidou.mybatisplus.annotation.TableId;
import com.baomidou.mybatisplus.annotation.TableLogic;
import com.baomidou.mybatisplus.annotation.TableName;
import lombok.Data;
import lombok.EqualsAndHashCode;

import java.time.LocalDateTime;

/** UTC。仅处理内部渠道回执，不消费开放平台合作方事件。 */
@Data
@EqualsAndHashCode(callSuper = true)
@TableName(value = "open_event_outbox", excludeProperty = {"createTime", "updateTime", "creator", "updater", "deleted"})
public class EventOutboxDO extends TenantBaseDO {

    @TableId
    private Long id;
    private String eventUid;
    private String eventType;
    private String aggregateType;
    private Long aggregateId;
    private Integer aggregateEventNo;
    private Long audienceAppId;
    private String payload;
    private LocalDateTime availableAt;
    private LocalDateTime leaseUntil;
    private Integer retryCount;
    private LocalDateTime publishedAt;
    private Integer status;
    @TableLogic(value = "0", delval = "1")
    private Integer isDeleted;

}
