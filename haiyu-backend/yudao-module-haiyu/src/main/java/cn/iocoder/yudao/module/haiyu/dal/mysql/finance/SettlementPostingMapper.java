package cn.iocoder.yudao.module.haiyu.dal.mysql.finance;

import cn.iocoder.yudao.framework.mybatis.core.mapper.BaseMapperX;
import cn.iocoder.yudao.module.haiyu.dal.dataobject.finance.RefundDO;
import org.apache.ibatis.annotations.Mapper;
import org.apache.ibatis.annotations.Param;

import java.util.List;

@Mapper
public interface SettlementPostingMapper extends BaseMapperX<RefundDO> {

    @lombok.Data
    class GeneratedKey {
        private Long id;
    }

    record Order(long tenant, long id, long customer, long store, long vehicle, int status, int revision,
                 long payable, long deposit, long quote) {
    }

    record Deposit(long id, long amount, long itemId, long paymentId, long provider) {
    }

    Order lockOrder(@Param("tenant") long tenant, @Param("orderId") long orderId);

    int settleRevision(
            @Param("tenant") long tenant,
            @Param("orderId") long orderId,
            @Param("revision") long revision,
            @Param("amount") long amount,
            @Param("orderRevision") int orderRevision);

    List<Deposit> lockDeposits(
            @Param("tenant") long tenant,
            @Param("orderId") long orderId,
            @Param("type") int type);

    int createRefund(
            @Param("key") GeneratedKey key,
            @Param("tenant") long tenant,
            @Param("number") String number,
            @Param("paymentId") long paymentId,
            @Param("orderId") long orderId,
            @Param("store") long store,
            @Param("provider") long provider,
            @Param("amount") long amount,
            @Param("reason") String reason,
            @Param("staff") Long staff);

    int insertRefundItem(
            @Param("tenant") long tenant,
            @Param("refund") long refund,
            @Param("item") long item,
            @Param("amount") long amount);

    int insertAction(@Param("tenant") long tenant, @Param("number") String number,
                     @Param("deposit") long deposit, @Param("refund") long refund, @Param("amount") long amount);

    int reserveDeposit(@Param("tenant") long tenant, @Param("deposit") long deposit);

    int insertReleaseActions(@Param("tenant") long tenant, @Param("orderId") long orderId);

    int markReleasing(@Param("tenant") long tenant, @Param("orderId") long orderId);

    int insertDeposit(@Param("tenant") Long tenant, @Param("number") String number, @Param("orderId") Long orderId,
            @Param("store") Long store, @Param("type") Integer type, @Param("amount") Long amount);

    int cancelDeposit(@Param("tenant") Long tenant, @Param("orderId") Long orderId);

    int countHeld(@Param("tenant") long tenant, @Param("orderId") long orderId, @Param("type") int type);

}
