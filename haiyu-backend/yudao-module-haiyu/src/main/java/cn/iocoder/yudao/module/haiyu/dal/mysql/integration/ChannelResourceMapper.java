package cn.iocoder.yudao.module.haiyu.dal.mysql.integration;

import org.apache.ibatis.annotations.Mapper;
import org.apache.ibatis.annotations.Param;

import java.util.List;

@Mapper
public interface ChannelResourceMapper {

    List<String> serials(@Param("tenant") long tenant, @Param("store") long store,
                         @Param("vehicle") long vehicle, @Param("account") long account);

    String plate(@Param("tenant") long tenant, @Param("store") long store, @Param("vehicle") long vehicle);

    int heartbeat(@Param("tenant") long tenant, @Param("store") long store, @Param("vehicle") long vehicle,
                  @Param("account") long account, @Param("serial") String serial, @Param("online") boolean online);

    String model(@Param("tenant") long tenant, @Param("store") long store, @Param("item") long item);

    String extra(@Param("tenant") long tenant, @Param("store") long store, @Param("item") long item);

}
