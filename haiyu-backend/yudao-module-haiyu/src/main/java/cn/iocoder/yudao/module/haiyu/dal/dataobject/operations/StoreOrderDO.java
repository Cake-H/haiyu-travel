package cn.iocoder.yudao.module.haiyu.dal.dataobject.operations;

import cn.iocoder.yudao.framework.tenant.core.db.TenantBaseDO;
import com.baomidou.mybatisplus.annotation.TableId;
import com.baomidou.mybatisplus.annotation.TableLogic;
import com.baomidou.mybatisplus.annotation.TableName;
import lombok.Data;
import lombok.EqualsAndHashCode;

import java.time.LocalDateTime;

/** 门店运营只读字段，不承担车辆、库存和订单写入。 */
@Data
@EqualsAndHashCode(callSuper = true)
@TableName(value = "rent_rental_order", excludeProperty = {"createTime", "updateTime", "creator", "updater", "deleted"})
public class StoreOrderDO extends TenantBaseDO {

    @TableId
    private Long id;
    private Long storeId;
    private String orderNo;
    private String currencyCode;
    private Long payableCent;
    private Long depositCent;
    private Long quoteId;
    private Long vehicleId;
    private LocalDateTime rentStartAt;
    private LocalDateTime rentEndAt;
    private Integer status;
    @TableLogic(value = "0", delval = "1")
    private Integer isDeleted;
}
