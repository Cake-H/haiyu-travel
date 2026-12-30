package cn.iocoder.yudao.module.haiyu.dal.mysql.platform;

import org.apache.ibatis.annotations.Mapper;
import org.apache.ibatis.annotations.Param;

import java.util.List;

/** 平台汇总与目标租户授权。 */
@Mapper
public interface PlatformOverviewMapper {

    record TenantCount(long enterprises, long active, long expiring) {
    }

    record ProviderCount(String service, String provider, long tenants, long accounts, long enabled) {
    }

    record GrantRow(String provider, boolean enabled, int dailyLimit, int usedToday) {
    }

    TenantCount selectTenantCount(@Param("platformTenant") long platformTenant);

    List<ProviderCount> selectProviderCounts();

    List<GrantRow> selectGrants(@Param("tenant") long tenant);

    Long lockTenant(@Param("tenant") long tenant);

    int upsertGrant(@Param("tenant") long tenant, @Param("provider") String provider,
                    @Param("enabled") boolean enabled, @Param("limit") int dailyLimit, @Param("owner") long owner);

    int disableAccounts(@Param("tenant") long tenant, @Param("provider") String provider);
}
