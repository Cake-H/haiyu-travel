package cn.iocoder.yudao.module.haiyu.dal.dataobject.finance;

import cn.iocoder.yudao.framework.tenant.core.db.TenantBaseDO;
import com.baomidou.mybatisplus.annotation.TableId;
import com.baomidou.mybatisplus.annotation.TableLogic;
import com.baomidou.mybatisplus.annotation.TableName;
import lombok.Data;
import lombok.EqualsAndHashCode;

import java.time.LocalDateTime;

/** 退款意图沿用原退款单，退款号和原分项在复核前已确定。金额单位为分。 */
@Data
@EqualsAndHashCode(callSuper = true)
@TableName(value = "fin_refund", excludeProperty = {"createTime", "updateTime", "creator", "updater", "deleted"})
public class RefundDO extends TenantBaseDO {

    @TableId
    private Long id;
    private String refundNo;
    private Long paymentId;
    private Long orderId;
    private Long storeId;
    private Long settlementRevisionId;
    private Long providerAccountId;
    private String providerRef;
    private Long applicantStaffId;
    private Long refundCent;
    private String currencyCode;
    private String reason;
    private Long payRefundId;
    private Integer status;
    private LocalDateTime refundedAt;
    private LocalDateTime nextRetryAt;
    @TableLogic
    private Boolean isDeleted;

}
