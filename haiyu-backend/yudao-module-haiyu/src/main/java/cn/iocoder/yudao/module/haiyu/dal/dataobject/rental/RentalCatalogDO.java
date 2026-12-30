package cn.iocoder.yudao.module.haiyu.dal.dataobject.rental;

import cn.iocoder.yudao.framework.tenant.core.db.TenantBaseDO;
import com.baomidou.mybatisplus.annotation.TableId;
import com.baomidou.mybatisplus.annotation.TableLogic;
import com.baomidou.mybatisplus.annotation.TableName;
import lombok.Data;
import lombok.EqualsAndHashCode;

/** fleet_car_model 主键及租户映射，状态写入由条件更新控制。 */
@Data
@EqualsAndHashCode(callSuper = true)
@TableName(value = "fleet_car_model", excludeProperty = {"createTime", "updateTime", "creator", "updater", "deleted"})
public class RentalCatalogDO extends TenantBaseDO {

    @TableId
    private Long id;
    @TableLogic
    private Boolean isDeleted;
}
