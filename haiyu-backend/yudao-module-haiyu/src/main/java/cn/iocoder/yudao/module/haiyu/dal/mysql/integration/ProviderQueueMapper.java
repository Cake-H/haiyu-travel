package cn.iocoder.yudao.module.haiyu.dal.mysql.integration;

import cn.iocoder.yudao.module.haiyu.api.integration.ProviderQueueApi.Amendment;
import cn.iocoder.yudao.module.haiyu.api.integration.ProviderQueueApi.Deposit;
import cn.iocoder.yudao.module.haiyu.api.integration.ProviderQueueApi.Invoice;
import cn.iocoder.yudao.module.haiyu.api.integration.ProviderQueueApi.Job;
import cn.iocoder.yudao.module.haiyu.api.integration.ProviderQueueApi.Pending;
import cn.iocoder.yudao.module.haiyu.api.integration.ProviderQueueApi.Release;
import cn.iocoder.yudao.module.haiyu.api.integration.ProviderQueueApi.Reversal;
import org.apache.ibatis.annotations.Mapper;
import org.apache.ibatis.annotations.Param;

import java.util.List;

@Mapper
public interface ProviderQueueMapper {

    List<Job> jobs(@Param("tenant") long tenant);

    List<Pending> pending(@Param("tenant") long tenant);

    List<Amendment> amendments(@Param("tenant") long tenant);

    List<Reversal> reversals(@Param("tenant") long tenant);

    List<Release> releases(@Param("tenant") long tenant);

    Invoice invoice(@Param("tenant") long tenant, @Param("id") long id);

    Deposit deposit(@Param("tenant") long tenant, @Param("id") long id);

    long identityReady(@Param("tenant") long tenant, @Param("key") String key, @Param("account") long account, @Param("version") String version);

    int failExpired(@Param("tenant") long tenant, @Param("job") Job job);

    int submit(@Param("tenant") long tenant, @Param("job") Job job, @Param("amount") long amount);

    int amend(@Param("tenant") long tenant, @Param("item") Amendment item);

    int finishIdentity(@Param("tenant") long tenant, @Param("request") String request, @Param("valid") boolean valid);

    int claim(@Param("tenant") long tenant, @Param("key") String key);

    int prepareRelease(@Param("tenant") long tenant, @Param("key") String key, @Param("account") long account,
                       @Param("version") String version, @Param("amount") long amount);

    int submitRelease(@Param("tenant") long tenant, @Param("key") String key, @Param("account") long account,
                      @Param("version") String version, @Param("amount") long amount, @Param("reverse") boolean reverse);

}
