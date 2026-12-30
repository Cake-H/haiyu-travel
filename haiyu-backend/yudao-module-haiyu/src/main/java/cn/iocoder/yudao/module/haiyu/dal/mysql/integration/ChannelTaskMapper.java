package cn.iocoder.yudao.module.haiyu.dal.mysql.integration;

import cn.iocoder.yudao.framework.mybatis.core.mapper.BaseMapperX;
import cn.iocoder.yudao.module.haiyu.dal.dataobject.integration.ChannelReceiptDO;
import org.apache.ibatis.annotations.Mapper;
import org.apache.ibatis.annotations.Param;

import java.util.List;

@Mapper
public interface ChannelTaskMapper extends BaseMapperX<ChannelReceiptDO> {

    record TaskRow(long id, String number, String status, String service, String action, String version, int attempts) {
    }

    List<TaskRow> selectTasks(@Param("tenant") long tenant, @Param("after") long after);

    int resetDue(@Param("tenant") long tenant, @Param("id") long id);

    int insertAudit(@Param("tenant") long tenant, @Param("staff") long staff, @Param("id") long id,
                    @Param("reason") String reason);
}
