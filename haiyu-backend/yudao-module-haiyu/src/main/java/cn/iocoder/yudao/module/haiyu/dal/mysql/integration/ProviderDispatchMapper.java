package cn.iocoder.yudao.module.haiyu.dal.mysql.integration;

import cn.iocoder.yudao.framework.mybatis.core.mapper.BaseMapperX;
import cn.iocoder.yudao.module.haiyu.api.finance.dto.RecoveryTaskDTO;
import cn.iocoder.yudao.module.haiyu.dal.dataobject.integration.ProviderDispatchDO;
import org.apache.ibatis.annotations.Mapper;
import org.apache.ibatis.annotations.Param;


@Mapper
public interface ProviderDispatchMapper extends BaseMapperX<ProviderDispatchDO> {

    int ensureDispatch(@Param("tenant") long tenant, @Param("key") String key);

    int claim(@Param("tenant") long tenant, @Param("key") String key);

    int attempt(@Param("tenant") long tenant, @Param("key") String key);

    int exposeForReview(@Param("task") RecoveryTaskDTO task);

    int resolveReview(@Param("tenant") long tenant, @Param("key") String key);

    int finish(@Param("tenant") long tenant, @Param("key") String key, @Param("attempt") int attempt);

    int finishByCallback(@Param("tenant") long tenant, @Param("key") String key);

}
