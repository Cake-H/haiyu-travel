package cn.iocoder.yudao.module.haiyu.dal.dataobject.finance;

import cn.iocoder.yudao.framework.tenant.core.db.TenantBaseDO;
import com.baomidou.mybatisplus.annotation.TableId;
import com.baomidou.mybatisplus.annotation.TableLogic;
import com.baomidou.mybatisplus.annotation.TableName;
import lombok.Data;
import lombok.EqualsAndHashCode;

/** 按原批次和分项保留追加证据，不改写资金和核销历史。 */
@Data
@EqualsAndHashCode(callSuper = true)
@TableName(value = "fin_recon_followup", excludeProperty = {"createTime", "updateTime", "creator", "updater", "deleted"})
public class ReconciliationFollowupDO extends TenantBaseDO {

    @TableId
    private Long id;
    private Long batchId;
    private Long entryId;
    private Long ledgerId;
    private Long sourceFileId;
    private Integer fileRow;
    private Long staffId;
    private String providerTradeNo;
    private Integer sourceLineNo;
    private String evidenceKey;
    @TableLogic(value = "0", delval = "1")
    private Integer isDeleted;

    private Long providerCent;
    private Long bankCent;
    private String currencyCode;
    private String sourceOrderNo;

}
