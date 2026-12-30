package cn.iocoder.yudao.module.haiyu.dal.dataobject.operations;

import cn.iocoder.yudao.framework.tenant.core.db.TenantBaseDO;
import com.baomidou.mybatisplus.annotation.TableId;
import com.baomidou.mybatisplus.annotation.TableLogic;
import com.baomidou.mybatisplus.annotation.TableName;
import lombok.Data;
import lombok.EqualsAndHashCode;

import java.math.BigDecimal;

/** 门店运营只读字段，不承担车辆、库存和订单写入。 */
@Data
@EqualsAndHashCode(callSuper = true)
@TableName(value = "fleet_vehicle", excludeProperty = {"createTime", "updateTime", "creator", "updater", "deleted"})
public class StoreVehicleDO extends TenantBaseDO {

    @TableId
    private Long id;
    private Long storeId;
    private String vehicleCode;
    private String plateNo;
    private BigDecimal mileageKm;
    private Integer status;
    @TableLogic(value = "0", delval = "1")
    private Integer isDeleted;
}
