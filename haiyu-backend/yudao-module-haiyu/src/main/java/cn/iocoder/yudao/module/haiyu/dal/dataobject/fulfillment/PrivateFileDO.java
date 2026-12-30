package cn.iocoder.yudao.module.haiyu.dal.dataobject.fulfillment;

import cn.iocoder.yudao.framework.tenant.core.db.TenantBaseDO;
import com.baomidou.mybatisplus.annotation.TableId;
import com.baomidou.mybatisplus.annotation.TableLogic;
import com.baomidou.mybatisplus.annotation.TableName;
import lombok.Data;
import lombok.EqualsAndHashCode;

import java.time.LocalDateTime;

@Data
@EqualsAndHashCode(callSuper = true)
@TableName(value = "sys_file", excludeProperty = {"createTime", "updateTime", "creator", "updater", "deleted"})
public class PrivateFileDO extends TenantBaseDO {

    @TableId
    private Long id;
    private String bucketName;
    private String objectKey;
    private byte[] objectDigest;
    private String providerCode;
    private byte[] contentDigest;
    private String contentType;
    private Long fileSizeByte;
    private Integer securityLevel;
    private LocalDateTime expiresAt;
    private Integer status;
    @TableLogic
    private Boolean isDeleted;

}
