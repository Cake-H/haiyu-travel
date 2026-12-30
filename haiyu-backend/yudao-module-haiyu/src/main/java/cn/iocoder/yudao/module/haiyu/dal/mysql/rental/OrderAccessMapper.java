package cn.iocoder.yudao.module.haiyu.dal.mysql.rental;

import cn.iocoder.yudao.module.haiyu.api.rental.OrderAccessApi.Change;
import java.util.List;
import cn.iocoder.yudao.framework.mybatis.core.mapper.BaseMapperX;
import cn.iocoder.yudao.module.haiyu.api.rental.OrderAccessApi.LockedOrder;
import cn.iocoder.yudao.module.haiyu.dal.dataobject.operations.StoreOrderDO;
import org.apache.ibatis.annotations.Mapper;
import org.apache.ibatis.annotations.Param;

@Mapper
public interface OrderAccessMapper extends BaseMapperX<StoreOrderDO> {

    LockedOrder lockVisible(@Param("tenant") long tenant, @Param("number") String number,
                            @Param("member") long member, @Param("store") Long store, @Param("staff") Long staff);

    /** 只读核对客户或员工订单可见性，避免只读查询接口持有 FOR UPDATE 行锁。 */
    LockedOrder selectVisible(@Param("tenant") long tenant, @Param("number") String number,
                              @Param("member") long member, @Param("store") Long store, @Param("staff") Long staff);

    /** 读取已授权订单的变更、差额到账和签约状态。 */
    List<Change> selectHistory(
            @Param("tenant") long tenant,
            @Param("orderId") long orderId);
}
