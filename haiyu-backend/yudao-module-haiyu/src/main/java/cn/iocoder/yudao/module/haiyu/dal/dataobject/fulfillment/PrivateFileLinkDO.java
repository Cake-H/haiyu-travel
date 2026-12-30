package cn.iocoder.yudao.module.haiyu.dal.dataobject.fulfillment;

import cn.iocoder.yudao.framework.tenant.core.db.TenantBaseDO;
import com.baomidou.mybatisplus.annotation.TableId;
import com.baomidou.mybatisplus.annotation.TableLogic;
import com.baomidou.mybatisplus.annotation.TableName;
import lombok.Data;
import lombok.EqualsAndHashCode;

@Data
@EqualsAndHashCode(callSuper = true)
@TableName(value = "sys_file_link", excludeProperty = {"createTime", "updateTime", "creator", "updater", "deleted"})
public class PrivateFileLinkDO extends TenantBaseDO {

    @TableId
    private Long id;
    private String entityType;
    private Long entityId;
    private Long fileId;
    private String purposeCode;
    private Integer sortNo;
    @TableLogic
    private Boolean isDeleted;

}
