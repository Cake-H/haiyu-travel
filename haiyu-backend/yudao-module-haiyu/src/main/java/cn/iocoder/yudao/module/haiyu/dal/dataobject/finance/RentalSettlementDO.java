package cn.iocoder.yudao.module.haiyu.dal.dataobject.finance;

import cn.iocoder.yudao.framework.tenant.core.db.TenantBaseDO;
import com.baomidou.mybatisplus.annotation.TableId;
import com.baomidou.mybatisplus.annotation.TableLogic;
import com.baomidou.mybatisplus.annotation.TableName;
import lombok.Data;
import lombok.EqualsAndHashCode;

/** 结算单的标识和租户归属，资金状态仅通过带前置条件的映射语句修改。 */
@Data
@EqualsAndHashCode(callSuper = true)
@TableName(value = "fin_settlement", excludeProperty = {"createTime", "updateTime", "creator", "updater", "deleted"})
public class RentalSettlementDO extends TenantBaseDO {

    @TableId
    private Long id;
    @TableLogic
    private Boolean isDeleted;
}
