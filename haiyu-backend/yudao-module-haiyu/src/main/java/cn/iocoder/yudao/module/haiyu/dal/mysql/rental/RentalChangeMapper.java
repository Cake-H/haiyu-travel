package cn.iocoder.yudao.module.haiyu.dal.mysql.rental;

import cn.iocoder.yudao.framework.mybatis.core.mapper.BaseMapperX;
import cn.iocoder.yudao.module.haiyu.dal.dataobject.rental.RentalChangeDO;
import org.apache.ibatis.annotations.Mapper;
import org.apache.ibatis.annotations.Param;

import java.time.LocalDateTime;
import java.util.List;

@Mapper
public interface RentalChangeMapper extends BaseMapperX<RentalChangeDO> {

    @lombok.Getter
    @lombok.Setter
    class GeneratedKey {
        private Long id;
    }

    record SourceRow(Long member, String snapshot, byte[] address, Long quote, String options) {
    }

    record PendingRow(Long id, Long customer, Long store, Long vehicle, Integer status, Integer revision,
            Long payable, Long deposit, Long quote, Integer type, Long difference, Integer next) {
    }

    record RevisionRow(String snapshot, Boolean home) {
    }

    /** 检查原单是否存在待生效变更。 */
    List<Long> selectPending(@Param("tenant") Long tenant, @Param("orderId") Long orderId);

    /** 查询原版本费用、车辆及履约信息。 */
    List<RentalChangeMapper.SourceRow> selectSource(@Param("tenant") Long tenant, @Param("orderId") Long orderId,
            @Param("revision") Integer revision, @Param("customer") Long customer);

    /** 查询变更涉及的过期信用授权。 */
    List<Long> selectExpiredCredit(@Param("tenant") Long tenant, @Param("orderId") Long orderId,
            @Param("end") LocalDateTime end);

    /** 查询订单关联支付记录。 */
    List<Long> selectPayments(@Param("tenant") Long tenant, @Param("orderId") Long orderId);

    /** 按原单创建不可变变更版本。 */
    int insertRevision(@Param("vehicle") long vehicle, @Param("next") Integer next, @Param("quote") Long quote, @Param("actor") Long actor,
            @Param("address") byte[] address, @Param("amount") String amount, @Param("tenant") Long tenant,
            @Param("orderId") Long orderId, @Param("previous") Integer previous);

    /** 向指定版本追加增值服务明细。 */
    int insertExtra(@Param("tenant") Long tenant, @Param("orderId") Long orderId,
            @Param("revision") Integer revision, @Param("line") Integer line, @Param("optionId") Long optionId,
            @Param("amount") Long amount, @Param("name") String name);

    /** 按原版本条件更新未付款订单，应收与押金归零时自动推进至待签约。 */
    int updateUnpaid(@Param("vehicle") long vehicle, @Param("start") LocalDateTime start, @Param("end") LocalDateTime end,
            @Param("pickup") Integer pickup, @Param("next") Integer next, @Param("total") Long total,
            @Param("nextStatus") int nextStatus,
            @Param("tenant") Long tenant, @Param("orderId") Long orderId, @Param("previous") Integer previous,
            @Param("version") int version);

    /** 锁定待处理变更。 */
    List<RentalChangeMapper.PendingRow> lockPending(@Param("tenant") Long tenant, @Param("changeId") Long changeId);

    /** 汇总变更实收金额，单位分。 */
    Long sumPayments(@Param("tenant") Long tenant, @Param("orderId") Long orderId, @Param("changeId") Long changeId);

    /** 汇总变更退款金额，单位分。 */
    Long sumRefunds(@Param("tenant") Long tenant, @Param("orderId") Long orderId, @Param("changeId") Long changeId);

    /** 锁定变更涉及的合同。 */
    List<Long> lockContracts(@Param("tenant") Long tenant, @Param("orderId") Long orderId);

    /** 核对订单押金记录。 */
    List<Long> selectDeposits(@Param("tenant") Long tenant, @Param("orderId") Long orderId);

    /** 按预期状态取消已付款订单。 */
    int cancelPaid(@Param("tenant") Long tenant, @Param("orderId") Long orderId,
            @Param("version") int version, @Param("status") int status, @Param("revision") int revision);

    /** 确认变更生效，零行表示状态冲突。 */
    int activate(@Param("tenant") Long tenant, @Param("changeId") Long changeId);

    /** 查询目标订单版本。 */
    List<RentalChangeMapper.RevisionRow> selectRevision(@Param("tenant") Long tenant, @Param("orderId") Long orderId,
            @Param("revision") Integer revision, @Param("customer") Long customer, @Param("store") Long store);

    /** 按变更场景锁定当前租户车辆：租中换车需当前空闲，租中续/提前还需在租，未取车允许空闲/在租/整备参与未来排期。 */
    List<Long> lockVehicle(@Param("tenant") Long tenant, @Param("store") Long store, @Param("vehicle") Long vehicle,
            @Param("rentingSameCar") boolean rentingSameCar, @Param("requireRentable") boolean requireRentable,
            @Param("requireAvailableNow") boolean requireAvailableNow);

    /** 查询变更单归属订单主键，用于驳回时释放预占库存。 */
    Long selectOrderId(@Param("tenant") long tenant, @Param("id") long id);

    /** 按预期版本更新已付款订单。 */
    int updatePaid(@Param("vehicle") long vehicle, @Param("start") LocalDateTime start, @Param("end") LocalDateTime end,
            @Param("pickup") Integer pickup, @Param("next") Integer next, @Param("payable") Long payable,
            @Param("tenant") Long tenant, @Param("orderId") Long orderId,
            @Param("version") int version, @Param("status") int status, @Param("revision") int revision);

    /** 查询取消费阶梯。 */
    List<String> selectTiers(@Param("tenant") Long tenant, @Param("store") Long store);

    /** 计算当前 UTC 时刻距离原取车时间的整小时数。 */
    Long selectHours(@Param("tenant") Long tenant, @Param("orderId") Long orderId);

    /** 查询订单下个版本号。 */
    Integer nextRevision(@Param("revision") Integer revision, @Param("tenant") Long tenant,
            @Param("orderId") Long orderId);

    /** 登记变更申请及差额，单位分。 */
    int insertChange(@Param("tenant") Long tenant, @Param("number") String number, @Param("orderId") Long orderId,
            @Param("previous") Integer previous, @Param("next") Integer next, @Param("quote") Long quote,
            @Param("type") Integer type, @Param("difference") Long difference, @Param("penalty") Long penalty,
            @Param("snapshot") String snapshot, @Param("actor") Long actor, @Param("reason") String reason,
            @Param("status") Integer status, @Param("key") GeneratedKey key);

    record Withdrawal(long id, int status) {}

    /** 锁定可撤回的变更。 */
    Withdrawal lockWithdrawal(@Param("tenant") long tenant, @Param("orderId") long orderId,
                              @Param("number") String number, @Param("staff") Long staff);

    /** 按稳定顺序锁定换车车辆。 */
    List<Long> lockSwapVehicles(@Param("tenant") long tenant, @Param("store") long store,
                                @Param("source") long source, @Param("target") long target, @Param("model") long model);
    /** 存在在途收付款时禁止驳回变更。 */
    int declineChange(
            @Param("tenant") long tenant,
            @Param("id") long id,
            @Param("expected") int expected);
}
