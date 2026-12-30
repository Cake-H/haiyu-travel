package cn.iocoder.yudao.module.haiyu.dal.mysql.finance;

import cn.iocoder.yudao.framework.mybatis.core.mapper.BaseMapperX;
import cn.iocoder.yudao.module.haiyu.api.finance.RentalSettlementApi.Action;
import cn.iocoder.yudao.module.haiyu.api.finance.RentalSettlementApi.Amount;
import cn.iocoder.yudao.module.haiyu.api.finance.RentalSettlementApi.Deposit;
import cn.iocoder.yudao.module.haiyu.api.finance.RentalSettlementApi.Evidence;
import cn.iocoder.yudao.module.haiyu.dal.dataobject.finance.RentalSettlementDO;
import org.apache.ibatis.annotations.Mapper;
import org.apache.ibatis.annotations.Param;

import java.util.List;

@Mapper
public interface RentalSettlementMapper extends BaseMapperX<RentalSettlementDO> {

    record Current(int status, Long id, Integer orderRevision, String snapshot, Integer revision,
                   Long rent, Long paid, Long due, Long difference) {
    }

    List<Evidence> selectEvidence(@Param("tenant") long tenant, @Param("orderId") long orderId);

    List<Deposit> selectDeposits(@Param("tenant") long tenant, @Param("orderId") long orderId);

    List<Action> selectCharges(@Param("tenant") long tenant, @Param("orderId") long orderId);

    List<Deposit> selectRefunds(@Param("tenant") long tenant, @Param("orderId") long orderId);

    Current selectCurrent(@Param("tenant") long tenant, @Param("orderId") long orderId, @Param("store") long store);

    int countOpen(@Param("tenant") long tenant, @Param("orderId") long orderId);

    String selectRates(@Param("tenant") long tenant, @Param("store") long store);

    Integer selectHours(@Param("tenant") long tenant, @Param("orderId") long orderId);

    long selectDamage(@Param("tenant") long tenant, @Param("orderId") long orderId);

    long selectPaid(@Param("tenant") long tenant, @Param("orderId") long orderId);

    long selectReturned(@Param("tenant") long tenant, @Param("orderId") long orderId);

    int insertBill(@Param("tenant") long tenant,
            @Param("number") String number,
            @Param("orderId") long orderId,
            @Param("store") long store);

    int advanceRevision(@Param("tenant") long tenant, @Param("orderId") long orderId, @Param("revision") int revision);

    int insertRevision(@Param("tenant") long tenant,
            @Param("orderId") long orderId,
            @Param("version") int version,
            @Param("amount") Amount amount,
            @Param("extra") long extra,
            @Param("snapshot") String snapshot,
            @Param("rate") String rate);

    int confirm(@Param("tenant") long tenant,
            @Param("orderId") long orderId,
            @Param("revision") int revision,
            @Param("status") int status,
            @Param("clear") boolean clear);

    int dispute(@Param("tenant") long tenant,
            @Param("action") long action,
            @Param("customer") long customer,
            @Param("reason") String reason);

    int countPending(@Param("tenant") long tenant, @Param("orderId") long orderId);

    /** 读取已抵扣且未冲正的逾期费用。 */
    long overdueOffset(@Param("tenant") long tenant, @Param("orderId") long orderId);

    /** 排除未决租金退款、异币种、分项缺失和异店收款。 */
    int unresolved(@Param("tenant") long tenant, @Param("orderId") long orderId, @Param("store") long store);

}
