package cn.iocoder.yudao.module.haiyu.dal.dataobject.customer;

import cn.iocoder.yudao.framework.tenant.core.db.TenantBaseDO;
import com.baomidou.mybatisplus.annotation.TableId;
import com.baomidou.mybatisplus.annotation.TableName;
import lombok.Data;
import lombok.EqualsAndHashCode;

/** 员工小程序绑定。旧表用 is_enabled 撤销授权，无逻辑删除列。 */
@Data
@EqualsAndHashCode(callSuper = true)
@TableName(value = "org_mini_staff", excludeProperty = {"createTime", "updateTime", "creator", "updater", "deleted"})
public class MiniStaffDO extends TenantBaseDO {

    @TableId
    private Long id;
    private Long memberUserId;
    private Long staffId;
    private Boolean isEnabled;
    private Boolean isDispatcher;

}
