package cn.iocoder.yudao.module.haiyu.dal.mysql.finance;

import cn.iocoder.yudao.framework.mybatis.core.mapper.BaseMapperX;
import cn.iocoder.yudao.module.haiyu.dal.dataobject.finance.DepositChargeDO;
import org.apache.ibatis.annotations.Mapper;
import org.apache.ibatis.annotations.Param;

import java.util.List;

@Mapper
public interface DepositChargeMapper extends BaseMapperX<DepositChargeDO> {

    @lombok.Data
    class GeneratedKey {
        private Long id;
    }

    record Balance(long deposit, long amount, long allocated, int type, long customer, int orderStatus) {
    }

    record Charge(long id, long orderId, long deposit, long amount, int kind, long source,
                  long file, long applicant, int status, int depositStatus, Long dispute, Integer disputeStatus) {
    }

    record Task(long id, long orderId, String number, long amount, int kind, long source, int status,
                String dispute, Integer disputeStatus, long applicant) {
    }

    Long lockOrder(@Param("tenant") long tenant, @Param("store") long store, @Param("orderId") long orderId);

    Balance lockBalance(@Param("tenant") long tenant,
            @Param("store") long store,
            @Param("orderId") long orderId,
            @Param("type") int type);

    Long lockIncident(@Param("tenant") long tenant,
            @Param("store") long store,
            @Param("orderId") long orderId,
            @Param("customer") long customer,
            @Param("source") long source,
            @Param("file") long file);

    Long lockViolation(@Param("tenant") long tenant,
            @Param("store") long store,
            @Param("orderId") long orderId,
            @Param("customer") long customer,
            @Param("source") long source,
            @Param("file") long file);

    int insertCharge(@Param("key") GeneratedKey key,
            @Param("tenant") long tenant,
            @Param("deposit") long deposit,
            @Param("kind") int kind,
            @Param("source") long source,
            @Param("file") long file,
            @Param("amount") long amount);

    Charge lockCharge(@Param("tenant") long tenant,
            @Param("store") long store,
            @Param("orderId") long orderId,
            @Param("id") long id);

    int insertApproval(@Param("tenant") long tenant,
            @Param("charge") Charge charge,
            @Param("stage") int stage,
            @Param("round") int round,
            @Param("minutes") int minutes,
            @Param("actor") long actor,
            @Param("reason") String reason);

    int executeCharge(@Param("tenant") long tenant, @Param("id") long id);

    int consume(@Param("tenant") long tenant, @Param("deposit") long deposit);

    int post(@Param("tenant") long tenant,
            @Param("store") long store,
            @Param("c") Charge c,
            @Param("line") int line,
            @Param("account") int account,
            @Param("direction") int direction);

    int decline(@Param("tenant") long tenant, @Param("id") long id);

    int closeDispute(@Param("tenant") long tenant,
            @Param("dispute") long dispute,
            @Param("actor") long actor,
            @Param("reason") String reason,
            @Param("refund") Long refund);

    List<Task> tasks(@Param("tenant") long tenant, @Param("store") long store, @Param("after") long after);

    int reverse(@Param("tenant") long tenant, @Param("charge") Charge charge);

    int reopen(@Param("tenant") long tenant, @Param("deposit") long deposit);

    int outstandingViolations(@Param("tenant") long tenant, @Param("order") long order);

    int pending(@Param("tenant") long tenant, @Param("deposit") long deposit);

    /** 判断当前操作人是否曾参与该笔押金扣款的初审或财务复核。 */
    boolean hasReviewed(@Param("tenant") long tenant, @Param("action") long action, @Param("actor") long actor);

    /** 判断逾期异常扣款是否已计入已确认结算单（status IN (2,3)），防止单边冲正形成双倍抵扣资损。 */
    boolean isConfirmedOverdueOffset(@Param("tenant") long tenant, @Param("orderId") long orderId,
                                     @Param("incidentId") long incidentId);

}
