package cn.iocoder.yudao.module.haiyu.dal.dataobject.rental;

import cn.iocoder.yudao.framework.tenant.core.db.TenantBaseDO;
import com.baomidou.mybatisplus.annotation.TableId;
import com.baomidou.mybatisplus.annotation.TableLogic;
import com.baomidou.mybatisplus.annotation.TableName;
import lombok.Data;
import lombok.EqualsAndHashCode;

import java.time.LocalDateTime;

/** 租赁超时任务租约，时间为 UTC，主键由数据库生成。 */
@Data
@EqualsAndHashCode(callSuper = true)
@TableName(value = "rent_expiry_retry", excludeProperty = {"createTime", "updateTime", "creator", "updater", "deleted"})
public class RentalExpiryRetryDO extends TenantBaseDO {

    @TableId
    private Long id;
    private Long orderId;
    private Integer attemptCount;
    private String leaseToken;
    private LocalDateTime nextRetryAt;
    @TableLogic(value = "0", delval = "1")
    private Integer isDeleted;

}
