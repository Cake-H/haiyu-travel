package cn.iocoder.yudao.module.haiyu.dal.mysql.customer;

import cn.iocoder.yudao.module.haiyu.api.customer.CustomerCenterApi.Campaign;
import cn.iocoder.yudao.module.haiyu.api.customer.CustomerCenterApi.Item;
import cn.iocoder.yudao.module.haiyu.api.customer.CustomerCenterApi.Notice;
import org.apache.ibatis.annotations.Mapper;
import org.apache.ibatis.annotations.Param;

import java.util.List;

@Mapper
public interface CustomerCenterMapper {

    record Recipient(long tenant, long member, Long store, Long staff) {
    }

    List<Notice> notices(@Param("owner") Recipient owner);

    int markRead(@Param("owner") Recipient owner, @Param("id") long id);

    List<Campaign> campaigns(@Param("tenant") long tenant, @Param("store") long store);

    List<Item> queue(@Param("tenant") long tenant, @Param("store") long store, @Param("staff") long staff,
                     @Param("dispatcher") boolean dispatcher);

    List<String> publishedFaq(@Param("tenant") long tenant, @Param("store") long store);

}
