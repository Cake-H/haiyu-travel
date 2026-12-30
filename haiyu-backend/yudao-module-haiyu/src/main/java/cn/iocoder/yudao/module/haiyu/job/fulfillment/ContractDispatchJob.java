package cn.iocoder.yudao.module.haiyu.job.fulfillment;

import cn.iocoder.yudao.framework.quartz.core.handler.JobHandler;
import cn.iocoder.yudao.framework.tenant.core.context.TenantContextHolder;
import cn.iocoder.yudao.framework.tenant.core.job.TenantJob;
import cn.iocoder.yudao.framework.tenant.core.service.TenantFrameworkService;
import cn.iocoder.yudao.framework.tenant.core.util.TenantUtils;
import cn.iocoder.yudao.module.haiyu.api.fulfillment.ContractDispatchApi;
import cn.iocoder.yudao.module.haiyu.api.fulfillment.ContractSigningApi;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.scheduling.annotation.Scheduled;
import org.springframework.stereotype.Component;

/** 对已签归档、尚未派单的记录做幂等补偿；从 mini 模块收口回核心履约域任务目录。 */
@Component("haiyuContractDispatchJob")
@Slf4j
@RequiredArgsConstructor
public class ContractDispatchJob implements JobHandler {

    private final ContractDispatchApi dispatch;
    private final TenantFrameworkService tenants;
    private final ContractSigningApi contracts;
    @Value("${haiyu.scheduling.local-fallback-enabled:true}")
    private boolean localFallbackEnabled = true;

    /** 芋道 Quartz 集群调度入口，补派当前租户已签约但未生成任务的订单。 */
    @Override
    @TenantJob
    public String execute(String param) {
        long tenant = TenantContextHolder.getRequiredTenantId();
        process(tenant);
        return "tenant=" + tenant;
    }

    /** 对签署归档与任务生成之间的中断进行补偿，避免订单长期等待派单。 */
    @Scheduled(fixedDelay = 60000, initialDelay = 60000)
    public void checkSignedOrders() {
        if (!localFallbackEnabled) {
            return;
        }
        for (long tenant : tenants.getTenantIdList()) {
            try {
                TenantUtils.execute(tenant, () -> process(tenant));
            } catch (RuntimeException failure) {
                log.warn("租户 {} 无法核对已签约订单", tenant, failure);
            }
        }
    }

    /** 仅为当前企业已归档且尚未生成任务的订单补派。 */
    private void process(long tenant) {
        long cursor = 0;
        while (!Thread.currentThread().isInterrupted()) {
            var orders = contracts.pendingDispatch(cursor);
            if (orders.isEmpty()) {
                break;
            }
            for (long id : orders) {
                cursor = id;
                try {
                    dispatch.dispatch(id);
                } catch (RuntimeException failure) {
                    log.warn("租户 {} 订单 {} 派单失败", tenant, id, failure);
                }
            }
        }
    }
}
