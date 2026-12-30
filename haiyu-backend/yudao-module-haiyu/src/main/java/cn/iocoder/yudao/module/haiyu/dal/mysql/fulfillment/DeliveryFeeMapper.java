package cn.iocoder.yudao.module.haiyu.dal.mysql.fulfillment;

import cn.iocoder.yudao.module.haiyu.api.fulfillment.DeliveryFeeApi.Rule;
import org.apache.ibatis.annotations.Mapper;
import org.apache.ibatis.annotations.Param;

import java.math.BigDecimal;
import java.util.List;

@Mapper
public interface DeliveryFeeMapper {

    List<Rule> selectFees(@Param("tenant") Long tenant, @Param("store") Long store,
            @Param("storeLng") BigDecimal storeLng, @Param("storeLat") BigDecimal storeLat,
            @Param("pointLng") BigDecimal pointLng, @Param("pointLat") BigDecimal pointLat);
}
