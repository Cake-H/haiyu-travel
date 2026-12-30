package cn.iocoder.yudao.module.haiyu.dal.mysql.integration;

import cn.iocoder.yudao.framework.mybatis.core.mapper.BaseMapperX;
import cn.iocoder.yudao.module.haiyu.dal.dataobject.integration.EventOutboxDO;
import org.apache.ibatis.annotations.Mapper;
import org.apache.ibatis.annotations.Param;

import java.util.List;

@Mapper
public interface EventOutboxMapper extends BaseMapperX<EventOutboxDO> {

    int capture(@Param("tenant") long tenant, @Param("key") String key, @Param("uid") String uid);

    List<Long> pending(@Param("tenant") long tenant);

    int claim(@Param("tenant") long tenant, @Param("id") long id);

    int finish(@Param("tenant") long tenant, @Param("id") long id, @Param("attempt") int attempt,
               @Param("sent") boolean sent);

    int exhaust(@Param("tenant") long tenant, @Param("id") long id);

}
