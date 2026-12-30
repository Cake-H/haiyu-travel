package cn.iocoder.yudao.module.haiyu.dal.dataobject.integration;

import cn.iocoder.yudao.framework.tenant.core.db.TenantBaseDO;
import com.baomidou.mybatisplus.annotation.TableId;
import com.baomidou.mybatisplus.annotation.TableName;
import lombok.Data;
import lombok.EqualsAndHashCode;

/** 消息受理与回执共用原幂等键，表无逻辑删除列。 */
@Data
@EqualsAndHashCode(callSuper = true)
@TableName(value = "sys_channel_receipt", excludeProperty = {"createTime", "updateTime", "creator", "updater", "deleted"})
public class ChannelReceiptDO extends TenantBaseDO {

    @TableId
    private Long id;
    private String jobKey;
    private String serviceType;
    private Long accountId;
    private String versionRef;
    private String actionCode;
    private String state;
    private String messageSerial;
    private byte[] digest;
    private Long amountCent;
    @lombok.ToString.Exclude
    private byte[] authorizationCipher;

}
