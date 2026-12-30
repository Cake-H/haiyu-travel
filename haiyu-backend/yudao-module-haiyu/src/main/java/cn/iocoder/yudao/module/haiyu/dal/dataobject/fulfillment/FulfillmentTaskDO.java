package cn.iocoder.yudao.module.haiyu.dal.dataobject.fulfillment;

import cn.iocoder.yudao.framework.tenant.core.db.TenantBaseDO;
import com.baomidou.mybatisplus.annotation.TableId;
import com.baomidou.mybatisplus.annotation.TableLogic;
import com.baomidou.mybatisplus.annotation.TableName;
import lombok.Data;
import lombok.EqualsAndHashCode;

/** rent_fulfillment_task 主键及租户映射，状态写入由条件更新控制。 */
@Data
@EqualsAndHashCode(callSuper = true)
@TableName(value = "rent_fulfillment_task", excludeProperty = {"createTime", "updateTime", "creator", "updater", "deleted"})
public class FulfillmentTaskDO extends TenantBaseDO {

    @TableId
    private Long id;
    @TableLogic
    private Boolean isDeleted;
}
