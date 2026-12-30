package cn.iocoder.yudao.module.haiyu.service.rental;

import cn.iocoder.yudao.framework.quartz.core.handler.JobHandler;
import cn.iocoder.yudao.framework.tenant.core.context.TenantContextHolder;
import cn.iocoder.yudao.framework.tenant.core.job.TenantJob;
import cn.iocoder.yudao.framework.tenant.core.service.TenantFrameworkService;
import cn.iocoder.yudao.framework.tenant.core.util.TenantUtils;
import cn.iocoder.yudao.module.haiyu.dal.mysql.rental.RentalExpiryMapper;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.scheduling.annotation.Scheduled;
import org.springframework.stereotype.Component;

/** 处理未按时完成预订的订单；生产环境由 Quartz @TenantJob 集群调度。 */
@Component("haiyuRentalExpiryJob")
@RequiredArgsConstructor
@Slf4j
public class RentalExpiry implements JobHandler {

    private final TenantFrameworkService tenants;
    private final RentalExpiryMapper mapper;
    private final RentalExpiryService expiry;
    @Value("${haiyu.scheduling.local-fallback-enabled:true}")
    private boolean localFallbackEnabled = true;

    /** 芋道 Quartz 集群调度入口，按租户释放超时未付预订库存。 */
    @Override
    @TenantJob
    public String execute(String param) {
        long tenant = TenantContextHolder.getRequiredTenantId();
        process(tenant);
        return "tenant=" + tenant;
    }

    /** 按租户分别执行过期检查，库存释放由订单服务统一处理。 */
    @Scheduled(fixedDelay = 60000, initialDelay = 60000)
    public void releaseExpiredBookings() {
        if (!localFallbackEnabled) {
            return;
        }
        for (Long tenant : tenants.getTenantIdList()) {
            try {
                TenantUtils.execute(tenant, () -> process(tenant));
            } catch (RuntimeException ex) {
                log.error("租户 {} 预订超时批次失败", tenant, ex);
            }
        }
    }

    private static final int BATCH_SIZE = 100;
    private static final int MAX_BATCHES_PER_RUN = 20;

    /** 单笔事务交由预订服务处理，失败的记录保留给下轮检查；单轮最多循环 20 批以防止峰值积压。 */
    private void process(long tenant) {
        for (int batch = 0; batch < MAX_BATCHES_PER_RUN; batch++) {
            var rows = mapper.selectExpired(tenant);
            if (rows.isEmpty()) {
                return;
            }
            int claimed = 0;
            for (var row : rows) {
                try {
                    String token = expiry.claim(tenant, row.id());
                    if (token != null) {
                        claimed++;
                        execute(tenant, row, token);
                    }
                } catch (RuntimeException ex) {
                    log.warn("预订超时处理失败，租户 {} 订单 {} 异常类型 {}", tenant, row.id(), ex.getClass().getSimpleName());
                }
            }
            if (rows.size() < BATCH_SIZE || claimed == 0) {
                return;
            }
        }
    }

    /** 先等待业务事务回滚，再登记失败；登记异常由外层隔离，租约到期可接管。 */
    private void execute(long tenant, RentalExpiryMapper.ExpiredOrder row, String token) {
        try {
            expiry.execute(tenant, row, token);
        } catch (RuntimeException ex) {
            expiry.retry(tenant, row.id(), token);
            throw ex;
        }
    }

}
