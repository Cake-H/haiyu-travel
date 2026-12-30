package cn.iocoder.yudao.module.haiyu.dal.dataobject.integration;

import cn.iocoder.yudao.framework.tenant.core.db.TenantBaseDO;
import com.baomidou.mybatisplus.annotation.TableId;
import com.baomidou.mybatisplus.annotation.TableName;
import lombok.Getter;
import lombok.Setter;

@Getter
@Setter
@TableName(value = "sys_provider_credential_version", excludeProperty = {"createTime", "updateTime", "creator", "updater", "deleted"})
public class ProviderCredentialDO extends TenantBaseDO {

    @TableId
    private Long id;
    private Long accountId;
    private Integer versionNo;
    private byte[] nonce;
    private byte[] ciphertext;
    private Long operatorId;

}
