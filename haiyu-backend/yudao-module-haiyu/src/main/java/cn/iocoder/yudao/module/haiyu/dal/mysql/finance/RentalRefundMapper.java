package cn.iocoder.yudao.module.haiyu.dal.mysql.finance;

import cn.iocoder.yudao.framework.mybatis.core.mapper.BaseMapperX;
import cn.iocoder.yudao.module.haiyu.dal.dataobject.finance.RefundDO;
import org.apache.ibatis.annotations.Mapper;
import org.apache.ibatis.annotations.Param;

import java.time.LocalDateTime;
import java.util.List;

@Mapper
public interface RentalRefundMapper extends BaseMapperX<RefundDO> {

    record Payment(String number, Long orderId, Long appId, Long channelId, Long amount, String tradeNo) {
    }

    record Evidence(Long id, Long orderId, String paymentNumber, Long amount, Long originalAmount,
                    Long channelId, String channelCode, Integer status, String tradeNo, String refundNo) {
    }

    record Allocation(Long itemId, Long paymentId, Long available, Long requested, Long reserved, Long depositId) {
    }

    Payment lockPayment(@Param("r") RefundDO refund);

    List<Allocation> lockAllocations(@Param("r") RefundDO refund);

    boolean hasApprovals(@Param("r") RefundDO refund);

    List<Evidence> selectEvidence(@Param("r") RefundDO refund, @Param("appId") Long appId);

    int audit(@Param("r") RefundDO refund, @Param("staff") Long staff, @Param("reason") String reason);

    int postLedger(@Param("r") RefundDO refund, @Param("at") LocalDateTime at);

    int releaseDeposits(@Param("r") RefundDO refund, @Param("at") LocalDateTime at);

    Long lockDifference(@Param("r") RefundDO refund);

    Long sumRefunded(@Param("r") RefundDO refund);

    /** 锁定待审退款申请，排除申请人自审和协议尚未完成的变更。 */
    List<Long> lockApprovable(
            @Param("tenant") long tenant,
            @Param("store") long store,
            @Param("refund") long refund,
            @Param("staff") long staff);

    /** 按原退款申请锁定已通过的审批记录。 */
    List<Vote> lockApprovers(
            @Param("tenant") long tenant,
            @Param("type") int type,
            @Param("refund") long refund);

    record Vote(int round, int stage, long reviewer, boolean expired, int decision) {
    }

    Integer approvalMinutes(@Param("tenant") long tenant, @Param("store") long store);

    /** 保存本阶段审批人及原因。 */
    int insertApproval(
            @Param("round") int round,
            @Param("minutes") int minutes,
            @Param("stage") int stage,
            @Param("staff") long staff,
            @Param("reason") String reason,
            @Param("tenant") long tenant,
            @Param("refund") long refund);

    /** 仅从待审状态转入已复核。 */
    int approve(
            @Param("tenant") long tenant,
            @Param("refund") long refund);

    /** 保存后台退款审核操作人和处理依据。 */
    int insertReviewAudit(
            @Param("tenant") long tenant,
            @Param("store") long store,
            @Param("staff") long staff,
            @Param("action") String action,
            @Param("id") long id,
            @Param("reason") String reason);

    /** 仅更新资金指令的状态及回执，不允许改写申请金额和原交易。 */
    int updateIntent(@Param("r") RefundDO refund, @Param("expected") int expected);

}
