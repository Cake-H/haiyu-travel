package cn.iocoder.yudao.module.haiyu.dal.mysql.integration;

import cn.iocoder.yudao.framework.mybatis.core.mapper.BaseMapperX;
import cn.iocoder.yudao.module.haiyu.api.integration.MiniRequestApi.Work;
import cn.iocoder.yudao.module.haiyu.dal.dataobject.integration.MiniRequestDO;
import org.apache.ibatis.annotations.Mapper;
import org.apache.ibatis.annotations.Param;

import java.util.List;

@Mapper
public interface MiniRequestMapper extends BaseMapperX<MiniRequestDO> {

    record Binding(long id, String version) {
    }

    List<Long> lockActive(@Param("tenant") long tenant, @Param("customer") long customer,
                          @Param("type") String type, @Param("entity") long entity);

    List<Binding> lockBindings(@Param("tenant") long tenant, @Param("type") String type);

    Work lockRequest(@Param("tenant") long tenant, @Param("number") String number);

    /** 只读查询申请记录，不持有 FOR UPDATE 行锁。 */
    Work selectRequest(@Param("tenant") long tenant, @Param("number") String number);

    boolean authorized(@Param("tenant") long tenant, @Param("account") long account, @Param("type") String type);

}
