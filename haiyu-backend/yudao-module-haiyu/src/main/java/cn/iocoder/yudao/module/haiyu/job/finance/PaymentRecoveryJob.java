package cn.iocoder.yudao.module.haiyu.job.finance;

import cn.iocoder.yudao.framework.quartz.core.handler.JobHandler;
import cn.iocoder.yudao.framework.tenant.core.context.TenantContextHolder;
import cn.iocoder.yudao.framework.tenant.core.job.TenantJob;
import cn.iocoder.yudao.framework.tenant.core.service.TenantFrameworkService;
import cn.iocoder.yudao.framework.tenant.core.util.TenantUtils;
import cn.iocoder.yudao.module.haiyu.api.finance.PaymentRecoveryApi;
import cn.iocoder.yudao.module.haiyu.api.finance.RentalPaymentApi;
import cn.iocoder.yudao.module.haiyu.api.finance.RentalRefundApi;
import cn.iocoder.yudao.module.haiyu.api.finance.dto.RecoveryTaskDTO;
import cn.iocoder.yudao.module.pay.api.order.PayOrderApi;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.boot.autoconfigure.condition.ConditionalOnExpression;
import org.springframework.scheduling.annotation.Scheduled;
import org.springframework.stereotype.Component;

/** 租约事务与查单分离，未知结果不释放库存，不重发退款；从 mini 模块收口回核心财务域任务目录。 */
@Component("haiyuPaymentRecoveryJob")
@Slf4j
@RequiredArgsConstructor
@ConditionalOnExpression("${yudao.pay.transactions-enabled:false} || ${yudao.pay.history-reconciliation-enabled:false}")
public class PaymentRecoveryJob implements JobHandler {

    private static final int MAX_ATTEMPTS = 8;

    private final TenantFrameworkService tenants;
    private final PaymentRecoveryApi recovery;
    private final PayOrderApi pay;
    private final RentalPaymentApi payments;
    private final RentalRefundApi refunds;
    @Value("${haiyu.scheduling.local-fallback-enabled:true}")
    private boolean localFallbackEnabled = true;

    /** 芋道 Quartz 集群调度入口，核对当前租户在途及历史支付与退款。 */
    @Override
    @TenantJob
    public String execute(String param) {
        long tenant = TenantContextHolder.getRequiredTenantId();
        process(tenant);
        return "tenant=" + tenant;
    }

    /** 逐个企业核对历史支付与退款，隔离单个企业的失败；生产由 Quartz 接管。 */
    @Scheduled(fixedDelay = 60000, initialDelay = 60000)
    public void reconcile() {
        if (!localFallbackEnabled) {
            return;
        }
        for (long tenant : tenants.getTenantIdList()) {
            try {
                TenantUtils.execute(tenant, () -> process(tenant));
            } catch (RuntimeException ex) {
                log.error("租户 {} 对账批次失败", tenant, ex);
            }
        }
    }

    /** 取得本次查单执行权后再访问支付服务，结果未知时保留后续核对机会。 */
    private void process(long tenant) {
        for (RecoveryTaskDTO task : recovery.pending()) {
            int attempt = 0;
            try {
                attempt = recovery.claim(task);
                if (attempt == 0) {
                    continue;
                }
                if (task.refund()) {
                    refunds.reconcile(task.payId(), task.number());
                } else {
                    pay.closeOrder(task.payId());
                    payments.sync(task.payId(), task.number());
                }
                recovery.complete(task, attempt);
            } catch (RuntimeException ex) {
                if (attempt >= MAX_ATTEMPTS) {
                    log.error("租户 {} 对账任务 {} 已达次数上限，需要人工核对", tenant, task.key(), ex);
                } else {
                    log.warn("租户 {} 对账任务 {} 未确认", tenant, task.key(), ex);
                }
            }
        }
    }
}
