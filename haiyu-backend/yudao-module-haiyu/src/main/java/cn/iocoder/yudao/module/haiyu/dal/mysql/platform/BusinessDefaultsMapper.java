package cn.iocoder.yudao.module.haiyu.dal.mysql.platform;

import org.apache.ibatis.annotations.Mapper;
import org.apache.ibatis.annotations.Param;

@Mapper
public interface BusinessDefaultsMapper {

    int insertConfig(@Param("tenantId") long tenantId);

    int insertDictionary(@Param("tenantId") long tenantId);
}
