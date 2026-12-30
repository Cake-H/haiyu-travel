package cn.iocoder.yudao.module.haiyu.dal.dataobject.integration;

import cn.iocoder.yudao.framework.tenant.core.db.TenantBaseDO;
import com.baomidou.mybatisplus.annotation.TableId;
import com.baomidou.mybatisplus.annotation.TableName;
import lombok.Getter;
import lombok.Setter;

@Getter
@Setter
@TableName(value = "sys_provider_account", excludeProperty = {"createTime", "updateTime", "creator", "updater", "deleted"})
public class ProviderAccountDO extends TenantBaseDO {

    @TableId
    private Long id;
    private String serviceType;
    private String providerCode;
    private String accountCode;
    private String externalAccountRef;
    private String secretRef;
    private Boolean isEnabled;
    @com.baomidou.mybatisplus.annotation.TableLogic
    private Boolean isDeleted;

}
