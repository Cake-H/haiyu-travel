package cn.iocoder.yudao.module.haiyu.service.mini.integration;

import cn.iocoder.yudao.framework.quartz.core.handler.JobHandler;
import cn.iocoder.yudao.framework.tenant.core.context.TenantContextHolder;
import cn.iocoder.yudao.framework.tenant.core.job.TenantJob;
import cn.iocoder.yudao.framework.tenant.core.service.TenantFrameworkService;
import cn.iocoder.yudao.framework.tenant.core.util.TenantUtils;
import cn.iocoder.yudao.module.haiyu.api.customer.CustomerPrivacyApi;
import cn.iocoder.yudao.module.haiyu.api.integration.ProviderQueueApi.Job;
import cn.iocoder.yudao.module.haiyu.api.integration.ProviderQueueApi;
import cn.iocoder.yudao.module.haiyu.service.provider.ProviderRuntime;
import com.fasterxml.jackson.databind.ObjectMapper;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.scheduling.annotation.Scheduled;
import org.springframework.stereotype.Component;

import java.util.Map;

/** 领取事务提交后调用渠道。外部系统以企业、账号、动作和业务号幂等，待签约和待授权通过同号查单；生产由 Quartz @TenantJob 调度。 */
@Component("haiyuProviderDispatchJob")
@RequiredArgsConstructor
@Slf4j
public class MiniProviderJob implements JobHandler {

    private final TenantFrameworkService tenants;
    private final ProviderQueueApi queue;
    private final MiniProviderService tasks;
    private final MiniDocumentAdapter documents;
    private final MiniVendorHttp http;
    private final ProviderRuntime runtime;
    private final ObjectMapper mapper;
    private final CustomerPrivacyApi privacy;
    @Value("${haiyu.scheduling.local-fallback-enabled:true}")
    private boolean localFallbackEnabled = true;

    /** 芋道 Quartz 集群调度入口，推进当前租户三方任务与协议变更。 */
    @Override
    @TenantJob
    public String execute(String param) {
        long tenant = TenantContextHolder.getRequiredTenantId();
        process(tenant);
        return "tenant=" + tenant;
    }

    /** 遍历待调度企业，单个企业异常不阻塞其他企业；生产环境禁用单机兜底。 */
    @Scheduled(fixedDelayString = "${haiyu.provider.delay-ms:20000}", initialDelay = 45000)
    public void run() {
        if (!localFallbackEnabled) {
            return;
        }
        for (long tenant : tenants.getTenantIdList()) {
            try {
                TenantUtils.execute(tenant, () -> process(tenant));
            } catch (RuntimeException ex) {
                log.warn("企业 {} 第三方任务未就绪", tenant, ex);
            }
        }
    }

    /** 领取企业内任务，在本地事务之外调用服务商。 */
    public void process(long tenant) {
        if (tenant != runtime.tenant()) {
            return;
        }
        for (Job job : queue.jobs()) {
            try {
                // 只有本轮领取成功的执行者才能提交渠道请求。
                int attempt = queue.claim(job.request());
                if (attempt == 0 || runtime.require(job.type()).id() != job.account()) {
                    continue;
                }
                if (handle(job)) {
                    queue.done(job.request(), attempt);
                }
            } catch (InterruptedException ex) {
                Thread.currentThread().interrupt();
                return;
            } catch (Exception ex) {
                log.warn("企业 {} 的 {} 任务 {} 暂未取得有效结果，稍后重试", tenant, job.type(), job.request(), ex);
            }
        }
        release(tenant);
        reverse(tenant);
        agreements(tenant);
        queryPending(tenant);
    }

    /** 按原请求查询签约和授权进度，查询响应不入账，租约到期也不重发资金或签约指令。 */
    private void queryPending(long tenant) {
        for (var item : queue.pending()) {
            try {
                if (queue.claim(item.key()) > 0) {
                    http.bridge(item.type(), item.account(), "QUERY", item.key(),
                            Map.of("originalAction", item.action()), item.version());
                }
            } catch (RuntimeException ex) {
                log.warn("租户 {} 渠道等待回执 {}", tenant, item.key());
            }
        }
    }

    /** 在已领取任务上调用适配器，业务状态由对应渠道结果决定。 */
    private boolean handle(Job job) throws Exception {
        String request = job.request();
        long account = job.account();
        String raw = tasks.claim(request, account);
        if ("OCR".equals(job.type())) {
            var identity = runtime.require("IDENTITY");
            if (!queue.identityReady("identity:" + request, identity.id(), identity.version())) {
                return false;
            }
            documents.process(request, account, job.version(), identity);
            return true;
        }
        var payload = mapper.createObjectNode();
        payload.set("form", mapper.readTree(raw));
        long amount = 0;
        if ("INVOICE".equals(job.type())) {
            var invoice = queue.invoice(job.entity());
            if (invoice == null) {
                return false;
            }
            amount = invoice.amountCent();
            payload.set("invoice", mapper.valueToTree(invoice));
        }
        if ("CREDIT".equals(job.type())) {
            var deposit = queue.deposit(job.entity());
            if (deposit == null) {
                return tasks.expireCredit(job);
            }
            amount = deposit.amountCent();
            payload.set("deposit", mapper.valueToTree(deposit));
        }

        // 在发出请求前固定待核对的金额，避免回执先于同步响应到达时找不到对应记录。
        if (!queue.submit(job, amount)) {
            return false;
        }
        var result = http.bridge(job.type(), account,"SUBMIT", request, payload, job.version());
        if ("PENDING".equals(result.path("status").asText())) {
            tasks.pending(request, account, result.path("path").asText());
        }
        // 同步响应仅表示提交，不凭提交响应写终态。
        return false;
    }

    /** 按协议版本领取待补签或作废任务。 */
    private void agreements(long tenant) {
        for (var item : queue.amendments()) {
            try {
                if (queue.claim(item.jobKey()) > 0 && queue.amend(item)) {
                    http.bridge("SIGN", item.accountId(), item.actionCode(), item.jobKey(), item, item.versionRef());
                }
            } catch (RuntimeException ex) {
                log.warn("租户 {} 合同变更待回执 {}", tenant, item.jobKey());
            }
        }
    }

    /** 对未能用于订单的冻结授权安排原路冲正。 */
    private void reverse(long tenant) {
        for (var item : queue.reversals()) {
            try {
                if (queue.claim(item.key()) > 0) {
                    String auth = privacy.open(tenant, item.key(), item.cipher());
                    releaseRequest(item.key(), item.account(), item.amount(), auth, true);
                }
            } catch (RuntimeException ex) {
                log.warn("租户 {} 迟到冻结待补偿 {}", tenant, item.key());
            }
        }
    }

    /** 以固定业务号向原授权渠道申请释放或冲正。 */
    private void releaseRequest(String key, long account, long amount, String auth, boolean reverse) {
        var route = runtime.require("CREDIT");
        if (route.id() == account && auth != null && !auth.isBlank()
                && queue.release(key, account, route.version(), amount, reverse)) {
            http.bridge("CREDIT", account, reverse ? "REVERSE" : "RELEASE", key,
                    Map.of("amountCent", amount, "authorization", auth), route.version());
        }
    }

    /** 领取需解冻的授权并保持原请求标识。 */
    private void release(long tenant) {
        for (var item : queue.releases()) {
            String key = "release:" + item.number();
            try {
                if (queue.claim(key) > 0) {
                    releaseRequest(key, item.account(), item.amount(), item.reference(), false);
                }
            } catch (RuntimeException ex) {
                log.warn("企业 {} 待解冻动作 {} 等待重试", tenant, item.number());
            }
        }
    }

}
