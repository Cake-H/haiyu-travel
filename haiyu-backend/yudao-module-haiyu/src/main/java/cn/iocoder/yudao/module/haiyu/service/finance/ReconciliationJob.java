package cn.iocoder.yudao.module.haiyu.service.finance;

import cn.iocoder.yudao.framework.quartz.core.handler.JobHandler;
import cn.iocoder.yudao.framework.tenant.core.context.TenantContextHolder;
import cn.iocoder.yudao.framework.tenant.core.job.TenantJob;
import cn.iocoder.yudao.framework.tenant.core.service.TenantFrameworkService;
import cn.iocoder.yudao.framework.tenant.core.util.TenantUtils;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.scheduling.annotation.Scheduled;
import org.springframework.stereotype.Component;

import java.util.concurrent.atomic.AtomicBoolean;

/** 按原账日发现迟到流水，单批次失败不阻塞其他批次和租户；生产统一由 Quartz @TenantJob 集群调度。 */
@Component("haiyuReconciliationJob")
@RequiredArgsConstructor
@Slf4j
public class ReconciliationJob implements JobHandler {

    private final TenantFrameworkService tenants;
    private final ReconciliationService reconciliation;
    private final AtomicBoolean running = new AtomicBoolean(false);
    @Value("${haiyu.scheduling.local-fallback-enabled:true}")
    private boolean localFallbackEnabled = true;

    /** 芋道 Quartz 集群调度入口，按租户核对对账批次中的迟到流水。 */
    @Override
    @TenantJob
    public String execute(String param) {
        long tenant = TenantContextHolder.getRequiredTenantId();
        int checked = scan(tenant);
        return "tenant=" + tenant + ", checkedBatches=" + checked;
    }

    /** 系统任务只登记差异，不提交外部交易或代替财务核销；生产禁用单机兜底。 */
    @Scheduled(fixedDelayString = "${haiyu.finance.recheck-delay-ms:300000}", initialDelay = 60000)
    public void checkLateEntries() {
        if (!localFallbackEnabled || !running.compareAndSet(false, true)) {
            return;
        }
        try {
            for (Long tenant : tenants.getTenantIdList()) {
                try {
                    TenantUtils.execute(tenant, () -> scan(tenant));
                } catch (RuntimeException ex) {
                    log.error("迟到流水扫描失败，租户 {}", tenant, ex);
                }
            }
        } finally {
            running.set(false);
        }
    }

    /** 每轮从头检查，轮内按主键前进，失败批次留到下轮重试。 */
    private int scan(long tenant) {
        int count = 0;
        long after = 0;
        while (true) {
            var batches = reconciliation.pendingBatches(after);
            if (batches.isEmpty()) {
                return count;
            }
            for (long batch : batches) {
                after = batch;
                try {
                    reconciliation.recheck(batch);
                    count++;
                } catch (RuntimeException ex) {
                    log.error("迟到分录核对失败，租户 {} 批次 {}", tenant, batch, ex);
                }
            }
        }
    }
}
