package cn.iocoder.yudao.module.haiyu.dal.dataobject.integration;

import cn.iocoder.yudao.framework.tenant.core.db.TenantBaseDO;
import com.baomidou.mybatisplus.annotation.TableId;
import com.baomidou.mybatisplus.annotation.TableLogic;
import com.baomidou.mybatisplus.annotation.TableName;
import lombok.Data;
import lombok.EqualsAndHashCode;
import lombok.ToString;

/** 申请和结果均为密文，创建、修改时间由原表维护。 */
@Data
@EqualsAndHashCode(callSuper = true)
@TableName(value = "sys_mini_request", excludeProperty = {"createTime", "updateTime", "creator", "updater", "deleted"})
public class MiniRequestDO extends TenantBaseDO {

    @TableId
    private Long id;
    private String requestNo;
    private Long customerId;
    private String serviceType;
    private Long entityId;
    private Long providerAccountId;
    @ToString.Exclude
    private byte[] payloadCipher;
    @ToString.Exclude
    private byte[] resultCipher;
    private Integer status;
    @TableLogic(value = "0", delval = "1")
    private Integer isDeleted;

}
