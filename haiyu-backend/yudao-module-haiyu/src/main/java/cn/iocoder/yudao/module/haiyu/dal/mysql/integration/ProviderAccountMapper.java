package cn.iocoder.yudao.module.haiyu.dal.mysql.integration;

import cn.iocoder.yudao.framework.mybatis.core.mapper.BaseMapperX;
import cn.iocoder.yudao.framework.mybatis.core.query.LambdaQueryWrapperX;
import cn.iocoder.yudao.module.haiyu.dal.dataobject.integration.ProviderAccountDO;
import com.baomidou.mybatisplus.core.metadata.IPage;
import org.apache.ibatis.annotations.Mapper;
import org.apache.ibatis.annotations.Param;

import java.time.LocalDateTime;
import java.util.List;

@Mapper
public interface ProviderAccountMapper extends BaseMapperX<ProviderAccountDO> {

    record Summary(long id, String serviceType, String providerCode, String accountCode, boolean enabled,
                   boolean granted, int version, int usedToday, int dailyLimit) {
    }

    record Audit(Long operatorId, String actionCode, Integer versionNo, LocalDateTime created) {
    }

    default ProviderAccountDO account(long tenant, long id, boolean lock) {
        return selectOne(new LambdaQueryWrapperX<ProviderAccountDO>().eq(ProviderAccountDO::getTenantId, tenant)
                .eq(ProviderAccountDO::getId, id).last(lock, "FOR UPDATE"));
    }

    default List<ProviderAccountDO> lockAccounts(long tenant, String type) {
        return selectList(new LambdaQueryWrapperX<ProviderAccountDO>()
                .eq(ProviderAccountDO::getTenantId, tenant).eq(ProviderAccountDO::getServiceType, type)
                .orderByAsc(ProviderAccountDO::getId).last("FOR UPDATE"));
    }

    default long countMini(long tenant, String app) {
        return selectCount(new LambdaQueryWrapperX<ProviderAccountDO>().eq(ProviderAccountDO::getTenantId, tenant)
                .eq(ProviderAccountDO::getServiceType, "MINI").eq(ProviderAccountDO::getIsEnabled, true)
                .eq(ProviderAccountDO::getExternalAccountRef, app));
    }

    IPage<Summary> selectSummary(IPage<Summary> page, @Param("tenant") long tenant);

    List<Audit> selectAudit(@Param("tenant") long tenant, @Param("id") long id);

    int logAction(@Param("tenant") long tenant, @Param("id") long id, @Param("operator") Long operator,
                  @Param("action") String action);

    List<ProviderAccountDO> active(@Param("tenant") long tenant, @Param("type") String type);

    Long grantTenant(@Param("tenant") long tenant, @Param("code") String code, @Param("lock") boolean lock);

    int reserve(@Param("tenant") long tenant, @Param("code") String code);

    int external(@Param("tenant") long tenant, @Param("id") long id, @Param("ref") String ref);

    int enable(@Param("tenant") long tenant, @Param("id") long id, @Param("enabled") boolean enabled,
               @Param("version") String version);

    boolean knownReceipt(@Param("tenant") long tenant, @Param("id") long id,
                         @Param("type") String type, @Param("version") String version);

    List<Integer> previousVersions(@Param("tenant") long tenant, @Param("account") long account,
                                   @Param("app") long app, @Param("version") String version,
                                   @Param("minutes") int minutes);

    boolean isRentalApp(@Param("tenant") long tenant, @Param("app") long app);

}
