package cn.iocoder.yudao.module.haiyu.dal.mysql.rental;

import cn.iocoder.yudao.framework.mybatis.core.mapper.BaseMapperX;
import cn.iocoder.yudao.module.haiyu.dal.dataobject.rental.RentalExpiryRetryDO;
import org.apache.ibatis.annotations.Mapper;
import org.apache.ibatis.annotations.Param;

import java.util.List;

@Mapper
public interface RentalExpiryMapper extends BaseMapperX<RentalExpiryRetryDO> {

    record ExpiredOrder(Long id, Long store) {
    }

    /** 按可执行时间及订单主键稳定取批，跳过租约内、退避中及人工核对记录。 */
    List<RentalExpiryMapper.ExpiredOrder> selectExpired(@Param("tenant") Long tenant);

    /** 唯一键并发建档，不覆盖已有租约。 */
    int register(@Param("tenant") long tenant, @Param("order") long order);

    /** 仅允许领取已到期记录，租约超时计入尝试次数。 */
    int claim(@Param("tenant") long tenant, @Param("order") long order, @Param("token") String token,
              @Param("limit") int limit);

    /** 锁定本次租约，防止业务执行中被其他实例接管。 */
    Integer lockAttempt(@Param("tenant") long tenant, @Param("order") long order, @Param("token") String token);

    /** 依据租约令牌关闭或退避，不覆盖新实例的结果。 */
    int finish(@Param("tenant") long tenant, @Param("order") long order, @Param("token") String token,
               @Param("retry") boolean retry, @Param("limit") int limit);

}
