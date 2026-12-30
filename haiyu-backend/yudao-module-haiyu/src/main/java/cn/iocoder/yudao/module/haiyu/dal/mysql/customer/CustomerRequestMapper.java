package cn.iocoder.yudao.module.haiyu.dal.mysql.customer;

import cn.iocoder.yudao.module.haiyu.api.customer.CustomerRequestApi.Heading;
import cn.iocoder.yudao.module.haiyu.api.customer.CustomerRequestApi.Summary;
import java.util.List;
import org.apache.ibatis.annotations.Mapper;
import org.apache.ibatis.annotations.Param;

@Mapper
public interface CustomerRequestMapper {

    List<Summary> requests(@Param("tenant") long tenant, @Param("member") long member);

    List<Heading> headings(@Param("tenant") long tenant, @Param("member") long member);

    String expiry(@Param("tenant") long tenant, @Param("member") long member);

    int owns(@Param("tenant") long tenant, @Param("customer") long customer, @Param("member") long member);

}
