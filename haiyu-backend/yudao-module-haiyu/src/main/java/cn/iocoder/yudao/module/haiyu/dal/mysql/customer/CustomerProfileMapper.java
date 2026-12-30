package cn.iocoder.yudao.module.haiyu.dal.mysql.customer;

import cn.iocoder.yudao.module.haiyu.api.customer.CustomerProfileApi.Summary;
import org.apache.ibatis.annotations.Mapper;
import org.apache.ibatis.annotations.Param;

import java.util.List;

@Mapper
public interface CustomerProfileMapper {

    boolean active(@Param("tenant") long tenant, @Param("store") long store);

    int createIfAbsent(@Param("tenant") long tenant, @Param("store") long store, @Param("member") long member);

    List<Long> customers(@Param("tenant") long tenant, @Param("member") long member);

    List<String> orders(@Param("tenant") long tenant, @Param("store") long store, @Param("customer") long customer);

    Summary summary(@Param("tenant") long tenant, @Param("store") long store, @Param("customer") long customer);

    List<Long> lockCustomer(@Param("tenant") Long tenant, @Param("member") Long member);
}
