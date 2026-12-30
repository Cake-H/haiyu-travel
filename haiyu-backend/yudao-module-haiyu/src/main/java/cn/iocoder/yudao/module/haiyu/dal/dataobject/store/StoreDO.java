package cn.iocoder.yudao.module.haiyu.dal.dataobject.store;

import cn.iocoder.yudao.framework.tenant.core.db.TenantBaseDO;
import com.baomidou.mybatisplus.annotation.TableId;
import com.baomidou.mybatisplus.annotation.TableLogic;
import com.baomidou.mybatisplus.annotation.TableName;
import lombok.Data;
import lombok.EqualsAndHashCode;

import java.math.BigDecimal;

@Data
@EqualsAndHashCode(callSuper = true)
@TableName(value = "org_store", excludeProperty = {"createTime", "updateTime", "creator", "updater", "deleted"})
public class StoreDO extends TenantBaseDO {

    @TableId
    private Long id;
    private Long orgId;
    private String storeCode;
    private String storeName;
    private String cityCode;
    private String timeZone;
    private String address;
    private String telephone;
    private BigDecimal latitude;
    private BigDecimal longitude;
    private Boolean isDeliverySupported;
    private String pickupGuide;
    private Integer status;
    @TableLogic(value = "0", delval = "1")
    private Integer isDeleted;

}
