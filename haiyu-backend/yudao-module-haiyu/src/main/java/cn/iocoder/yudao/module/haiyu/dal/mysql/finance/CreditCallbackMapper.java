package cn.iocoder.yudao.module.haiyu.dal.mysql.finance;

import org.apache.ibatis.annotations.Mapper;
import org.apache.ibatis.annotations.Param;

import java.time.LocalDateTime;

@Mapper
public interface CreditCallbackMapper {

    Long lockEligibleOrder(@Param("tenant") long tenant, @Param("key") String key,
                           @Param("until") LocalDateTime until, @Param("amount") long amount);

}
