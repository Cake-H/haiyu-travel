package cn.iocoder.yudao.module.haiyu.dal.dataobject.integration;

import cn.iocoder.yudao.framework.tenant.core.db.TenantBaseDO;
import com.baomidou.mybatisplus.annotation.TableId;
import com.baomidou.mybatisplus.annotation.TableName;
import lombok.Data;
import lombok.EqualsAndHashCode;

import java.time.LocalDateTime;

@Data
@EqualsAndHashCode(callSuper = true)
@TableName(value = "sys_provider_dispatch", excludeProperty = {"createTime", "updateTime", "creator", "updater", "deleted"})
public class ProviderDispatchDO extends TenantBaseDO {

    @TableId
    private Long id;
    private String jobKey;
    private LocalDateTime retryAt;
    private Integer attempts;
    private Boolean isDone;

}
