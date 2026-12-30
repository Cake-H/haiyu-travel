package cn.iocoder.yudao.module.pay.dal.mysql.channel;

import org.apache.ibatis.annotations.Mapper;
import org.apache.ibatis.annotations.Param;

import java.util.List;

@Mapper
public interface TenantChannelProvisionMapper {

    int saveApp(@Param("tenant") Long tenant, @Param("app") String app, @Param("name") String name,
                @Param("orderUrl") String orderUrl, @Param("refundUrl") String refundUrl);

    List<String> lockConfig(@Param("tenant") Long tenant, @Param("app") String app, @Param("code") String code);

    int enable(@Param("tenant") Long tenant, @Param("app") String app,
               @Param("code") String code, @Param("marker") String marker);

    int disable(@Param("tenant") Long tenant, @Param("app") String app, @Param("code") String code);

}
