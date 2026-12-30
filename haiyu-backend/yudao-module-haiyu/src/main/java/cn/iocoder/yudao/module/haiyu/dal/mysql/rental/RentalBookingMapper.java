package cn.iocoder.yudao.module.haiyu.dal.mysql.rental;

import cn.iocoder.yudao.framework.mybatis.core.mapper.BaseMapperX;
import cn.iocoder.yudao.module.haiyu.dal.dataobject.operations.StoreOrderDO;
import org.apache.ibatis.annotations.Mapper;
import org.apache.ibatis.annotations.Param;

import java.time.LocalDate;
import java.time.LocalDateTime;
import java.util.List;

@Mapper
public interface RentalBookingMapper extends BaseMapperX<StoreOrderDO> {

    @lombok.Getter
    @lombok.Setter
    class GeneratedKey {
        private Long id;
    }

    /** 锁定当前门店的代客报价快照。 */
    List<String> lockQuote(@Param("tenant") Long tenant, @Param("store") Long store, @Param("quote") Long quote);

    /** 锁定唯一转单占位，已删除或不属于当前门店时返回空串，不允许复建。 */
    List<String> lockExisting(@Param("tenant") Long tenant, @Param("quote") Long quote,
                              @Param("store") Long store, @Param("member") Long member);

    /** 检查报价是否仍在有效期内。 */
    Boolean isValid(@Param("tenant") Long tenant, @Param("quote") Long quote);

    /** 查询门店占用分钟数，未配置时返回空。 */
    Integer selectHoldMinutes(@Param("tenant") long tenant, @Param("store") long store);

    /** 按分写入订单并回填主键，预期一行。 */
    int insertOrder(@Param("holdMinutes") int holdMinutes, @Param("tenant") Long tenant, @Param("number") String number, @Param("customer") Long customer,
            @Param("store") Long store, @Param("model") Long model, @Param("vehicle") Long vehicle,
            @Param("origin") Integer origin, @Param("pickup") Integer pickup, @Param("start") LocalDateTime start,
            @Param("end") LocalDateTime end, @Param("status") Integer status, @Param("payable") Long payable,
            @Param("deposit") Long deposit, @Param("quote") Long quote, @Param("key") GeneratedKey key);

    /** 追加一条增值服务费用，预期一行。 */
    int insertExtra(@Param("tenant") Long tenant, @Param("orderId") Long orderId, @Param("line") Integer line,
            @Param("optionId") Long optionId, @Param("amount") Long amount, @Param("name") String name);

    /** 按报价版本和行号写入单笔费用或抵扣。 */
    int insertFee(@Param("tenant") Long tenant, @Param("orderId") Long orderId, @Param("revision") Integer revision,
            @Param("line") Integer line, @Param("type") Integer type, @Param("direction") Integer direction,
            @Param("date") LocalDate date, @Param("coupon") Long coupon, @Param("amount") Long amount,
            @Param("remark") String remark);

    /** 按门店和操作身份锁定可取消订单。 */
    List<Integer> lockCancelable(@Param("tenant") Long tenant, @Param("store") Long store,
            @Param("orderId") Long orderId, @Param("actorType") Integer actorType, @Param("actor") Long actor);

    /** 按状态、版本及支付占用条件取消，零行表示冲突。 */
    int cancel(@Param("tenant") Long tenant, @Param("orderId") Long orderId, @Param("state") Integer state,
            @Param("manual") Integer manual, @Param("version") int version);

    /** 为 Web 代客下单写入初始修订快照，确保下游支付、履约与变更链路一致。 */
    int insertInitialRevision(@Param("tenant") Long tenant, @Param("orderId") Long orderId,
            @Param("quote") Long quote, @Param("staff") Long staff, @Param("contact") byte[] contact,
            @Param("digest") byte[] digest, @Param("vehicle") Long vehicle,
            @Param("payable") Long payable, @Param("deposit") Long deposit);

    record UsedCoupon(long id, Long member) {}

    /** 读取原单已使用的会员券及归属。 */
    List<UsedCoupon> selectCoupons(@Param("tenant") Long tenant, @Param("orderId") Long orderId);

}
