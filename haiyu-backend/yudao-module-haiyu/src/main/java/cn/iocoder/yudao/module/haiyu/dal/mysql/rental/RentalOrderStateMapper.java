package cn.iocoder.yudao.module.haiyu.dal.mysql.rental;

import cn.iocoder.yudao.framework.mybatis.core.mapper.BaseMapperX;
import cn.iocoder.yudao.module.haiyu.dal.dataobject.operations.StoreOrderDO;
import org.apache.ibatis.annotations.Mapper;
import org.apache.ibatis.annotations.Param;

/** 主单按租户及主键串行，状态版本与事件序号独立于报价修订号。 */
@Mapper
public interface RentalOrderStateMapper extends BaseMapperX<StoreOrderDO> {

    record State(int status, int version) {}

    State lockState(@Param("tenant") long tenant, @Param("orderId") long orderId);

    int advance(@Param("tenant") long tenant, @Param("orderId") long orderId,
                @Param("before") int before, @Param("next") int next, @Param("version") int version);

    int confirmOrder(@Param("tenant") long tenant, @Param("orderId") long orderId,
                     @Param("amount") long amount, @Param("version") int version);

    int completeOrder(@Param("tenant") long tenant, @Param("orderId") long orderId, @Param("version") int version);

    int markException(@Param("tenant") long tenant, @Param("orderId") long orderId,
                      @Param("before") int before, @Param("version") int version);

    /** 在全部履约异常闭环后清除主单异常标记。 */
    int clearException(@Param("tenant") long tenant, @Param("orderId") long orderId,
                       @Param("before") int before, @Param("version") int version);

    int insertFlow(@Param("tenant") long tenant, @Param("orderId") long orderId,
                   @Param("before") int before, @Param("after") int after, @Param("actorType") int actorType,
                   @Param("actor") Long actor, @Param("reason") String reason);

    int insertEvent(@Param("tenant") long tenant, @Param("orderId") long orderId,
                    @Param("before") int before, @Param("after") int after);

    int deductCreditDeposit(@Param("tenant") long tenant, @Param("orderId") long orderId,
                            @Param("version") int version, @Param("amount") long amount);
}
