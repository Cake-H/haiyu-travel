package cn.iocoder.yudao.module.haiyu.job.integration;

import cn.iocoder.yudao.framework.quartz.core.handler.JobHandler;
import cn.iocoder.yudao.framework.tenant.core.context.TenantContextHolder;
import cn.iocoder.yudao.framework.tenant.core.job.TenantJob;
import cn.iocoder.yudao.framework.tenant.core.service.TenantFrameworkService;
import cn.iocoder.yudao.framework.tenant.core.util.TenantUtils;
import cn.iocoder.yudao.module.haiyu.service.integration.ReceiptEventPublisher;
import cn.iocoder.yudao.module.haiyu.service.integration.ReceiptOutboxService;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.boot.autoconfigure.condition.ConditionalOnProperty;
import org.springframework.scheduling.annotation.Scheduled;
import org.springframework.stereotype.Component;

/** 渠道回执事务发件箱投递任务：生产环境由 Quartz @TenantJob 集群调度，本地无 Quartz 时可走兜底调度。 */
@Component("haiyuReceiptOutboxJob")
@Slf4j
@RequiredArgsConstructor
@ConditionalOnProperty(prefix = "haiyu.outbox", name = "publish-enabled", havingValue = "true")
public class ReceiptOutboxJob implements JobHandler {

    private final TenantFrameworkService tenants;
    private final ReceiptOutboxService outbox;
    private final ReceiptEventPublisher publisher;
    @Value("${haiyu.scheduling.local-fallback-enabled:true}")
    private boolean localFallbackEnabled = true;

    /** 芋道 Quartz 集群调度入口，自动按租户遍历并隔离异常。 */
    @Override
    @TenantJob
    public String execute(String param) {
        long tenant = TenantContextHolder.getRequiredTenantId();
        int sent = process(tenant);
        return "tenant=" + tenant + ", sent=" + sent;
    }

    /** 本地开发环境未启用 Quartz 时的单机兜底调度，生产环境通过配置关闭。 */
    @Scheduled(fixedDelayString = "${haiyu.outbox.delay-ms:20000}")
    public void run() {
        if (!localFallbackEnabled) {
            return;
        }
        for (Long tenant : tenants.getTenantIdList()) {
            try {
                TenantUtils.execute(tenant, () -> process(tenant));
            } catch (RuntimeException failure) {
                log.warn("租户 {} 回执发件箱不可用", tenant, failure);
            }
        }
    }

    /** 领取并投递当前租户待发送的回执事件，失败保留堆栈便于排查。 */
    private int process(long tenant) {
        int count = 0;
        for (Long id : outbox.pending()) {
            try {
                var event = outbox.claim(id);
                if (event == null) {
                    continue;
                }
                boolean sent = false;
                try {
                    sent = publisher.publish(event);
                    if (sent) {
                        count++;
                    }
                } finally {
                    if (!outbox.finish(event, sent) || !sent) {
                        log.warn("租户 {} 回执事件 {} 第 {} 次投递未确认", tenant, event.uid(), event.attempt());
                    }
                }
            } catch (RuntimeException failure) {
                log.warn("租户 {} 发件箱任务 {} 暂未完成", tenant, id, failure);
            }
        }
        return count;
    }

}
