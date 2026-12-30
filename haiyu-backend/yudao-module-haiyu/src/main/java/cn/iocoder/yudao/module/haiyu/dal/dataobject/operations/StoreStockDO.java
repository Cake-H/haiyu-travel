package cn.iocoder.yudao.module.haiyu.dal.dataobject.operations;

import cn.iocoder.yudao.framework.tenant.core.db.TenantBaseDO;
import com.baomidou.mybatisplus.annotation.TableId;
import com.baomidou.mybatisplus.annotation.TableLogic;
import com.baomidou.mybatisplus.annotation.TableName;
import lombok.Data;
import lombok.EqualsAndHashCode;

import java.time.LocalDate;

/** 门店运营只读字段，不承担车辆、库存和订单写入。 */
@Data
@EqualsAndHashCode(callSuper = true)
@TableName(value = "rent_stock_calendar",
        excludeProperty = {"createTime", "updateTime", "creator", "updater", "deleted"})
public class StoreStockDO extends TenantBaseDO {

    @TableId
    private Long id;
    private Long storeId;
    private Long vehicleId;
    private Long modelId;
    private LocalDate stockDate;
    private Integer stockStatus;
    @TableLogic(value = "0", delval = "1")
    private Integer isDeleted;
}
