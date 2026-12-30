package cn.iocoder.yudao.module.haiyu.dal.mysql.finance;

import cn.iocoder.yudao.framework.mybatis.core.mapper.BaseMapperX;
import cn.iocoder.yudao.module.haiyu.dal.dataobject.finance.RefundDO;
import org.apache.ibatis.annotations.Mapper;
import org.apache.ibatis.annotations.Param;

import java.util.List;

@Mapper
public interface RefundAllocationMapper extends BaseMapperX<RefundDO> {

    @lombok.Data
    class GeneratedKey {
        private Long id;
    }

    record Source(long payment, long item, long provider, int type, Long deposit, long amount, long reserved) {
    }

    /** 依原收款及分项顺序锁定可退余额。 */
    List<Source> lockSources(
            @Param("tenant") long tenant,
            @Param("orderId") long orderId,
            @Param("store") long store);

    /** 保存分组退款申请并取回本次主键。 */
    int insertRequest(
            @Param("key") GeneratedKey key,
            @Param("tenant") long tenant,
            @Param("number") String number,
            @Param("payment") long payment,
            @Param("orderId") long orderId,
            @Param("store") long store,
            @Param("change") Long change,
            @Param("settlement") Long settlement,
            @Param("provider") long provider,
            @Param("staff") Long staff,
            @Param("amount") long amount,
            @Param("reason") String reason);

    /** 保存每笔原支付分项的预留金额。 */
    int insertItem(
            @Param("tenant") long tenant,
            @Param("refund") long refund,
            @Param("item") long item,
            @Param("amount") long amount);

    /** 只预留没有在途退款的现金押金。 */
    int reserveDeposit(
            @Param("tenant") long tenant,
            @Param("orderId") long orderId,
            @Param("deposit") long deposit,
            @Param("amount") long amount);

    /** 记录押金与退款申请的关联。 */
    int insertAction(
            @Param("tenant") long tenant,
            @Param("deposit") long deposit,
            @Param("refund") long refund,
            @Param("amount") long amount);

    List<Integer> lockChangeRefunds(@Param("tenant") long tenant, @Param("id") long id);

    List<Long> lockRefundDeposits(@Param("tenant") long tenant, @Param("id") long id);

    /** 仅撤销尚未发出的变更退款预留。 */
    int releaseReservedDeposit(
            @Param("tenant") long tenant,
            @Param("id") long id);

    /** 关闭仍在待审阶段的关联退款。 */
    int closeUnsubmittedRefund(
            @Param("tenant") long tenant,
            @Param("id") long id);
}
