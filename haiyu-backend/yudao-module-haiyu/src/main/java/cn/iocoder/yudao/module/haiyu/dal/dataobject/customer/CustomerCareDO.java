package cn.iocoder.yudao.module.haiyu.dal.dataobject.customer;

import cn.iocoder.yudao.framework.tenant.core.db.TenantBaseDO;
import com.baomidou.mybatisplus.annotation.TableId;
import com.baomidou.mybatisplus.annotation.TableLogic;
import com.baomidou.mybatisplus.annotation.TableName;
import lombok.Data;
import lombok.EqualsAndHashCode;

/** svc_ticket 主键及租户映射，状态写入由条件更新控制。 */
@Data
@EqualsAndHashCode(callSuper = true)
@TableName(value = "svc_ticket", excludeProperty = {"createTime", "updateTime", "creator", "updater", "deleted"})
public class CustomerCareDO extends TenantBaseDO {

    @TableId
    private Long id;
    @TableLogic
    private Boolean isDeleted;
}
