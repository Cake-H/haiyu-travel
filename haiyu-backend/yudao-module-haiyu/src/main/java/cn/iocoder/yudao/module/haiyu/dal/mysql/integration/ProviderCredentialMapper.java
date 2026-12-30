package cn.iocoder.yudao.module.haiyu.dal.mysql.integration;

import cn.iocoder.yudao.framework.mybatis.core.mapper.BaseMapperX;
import cn.iocoder.yudao.framework.mybatis.core.query.LambdaQueryWrapperX;
import cn.iocoder.yudao.module.haiyu.dal.dataobject.integration.ProviderCredentialDO;
import org.apache.ibatis.annotations.Mapper;
import org.apache.ibatis.annotations.Param;

@Mapper
public interface ProviderCredentialMapper extends BaseMapperX<ProviderCredentialDO> {

    Integer nextVersion(@Param("tenant") long tenant, @Param("account") long account);

    int pointToVersion(@Param("tenant") long tenant, @Param("account") long account,
                       @Param("reference") String reference);

    default ProviderCredentialDO selectVersion(long tenant, long account, int version) {
        return selectOne(new LambdaQueryWrapperX<ProviderCredentialDO>()
                .select(ProviderCredentialDO::getNonce, ProviderCredentialDO::getCiphertext)
                .eq(ProviderCredentialDO::getTenantId, tenant)
                .eq(ProviderCredentialDO::getAccountId, account)
                .eq(ProviderCredentialDO::getVersionNo, version));
    }

}
