package cn.iocoder.yudao.module.haiyu.dal.mysql.fulfillment;

import cn.iocoder.yudao.framework.mybatis.core.mapper.BaseMapperX;
import cn.iocoder.yudao.module.haiyu.dal.dataobject.fulfillment.PrivateFileLinkDO;
import org.apache.ibatis.annotations.Mapper;
import org.apache.ibatis.annotations.Param;

@Mapper
public interface PrivateFileLinkMapper extends BaseMapperX<PrivateFileLinkDO> {

    int attach(@Param("tenant") long tenant, @Param("member") long member, @Param("file") long file,
               @Param("entity") String entity, @Param("target") long target, @Param("purpose") String purpose);

}
