package cn.iocoder.yudao.module.haiyu.service.integration;

import cn.iocoder.yudao.framework.tenant.core.context.TenantContextHolder;
import cn.iocoder.yudao.module.haiyu.api.integration.ProviderQueueApi;
import cn.iocoder.yudao.module.haiyu.dal.mysql.integration.ProviderDispatchMapper;
import cn.iocoder.yudao.module.haiyu.dal.mysql.integration.ProviderQueueMapper;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Propagation;
import org.springframework.transaction.annotation.Transactional;

import java.util.List;

import static cn.iocoder.yudao.framework.common.exception.enums.GlobalErrorCodeConstants.FORBIDDEN;
import static cn.iocoder.yudao.framework.common.exception.util.ServiceExceptionUtil.exception;
import static cn.iocoder.yudao.framework.common.exception.util.ServiceExceptionUtil.invalidParamException;

/** 查询渠道待办并协调异步任务领取。 */
@Service
@RequiredArgsConstructor
public class ProviderQueueServiceImpl implements ProviderQueueApi {

    private final ProviderQueueMapper queue;
    private final ProviderDispatchMapper dispatch;

    /** 选取当前企业已到执行时间的服务请求。 */
    @Override
    public List<Job> jobs() {
        return queue.jobs(tenant());
    }

    /** 读取已提交但尚无可信终态的任务。 */
    @Override
    public List<Pending> pending() {
        return queue.pending(tenant());
    }

    /** 筛选已可执行的合同变更。 */
    @Override
    public List<Amendment> amendments() {
        return queue.amendments(tenant());
    }

    /** 选取待冲正的信用授权。 */
    @Override
    public List<Reversal> reversals() {
        return queue.reversals(tenant());
    }

    /** 选取待解除的押金授权。 */
    @Override
    public List<Release> releases() {
        return queue.releases(tenant());
    }

    /** 读取待开票任务的订单及费用信息。 */
    @Override
    public Invoice invoice(long id) {
        return queue.invoice(tenant(), id);
    }

    /** 读取信用押金申请所需的授权明细。 */
    @Override
    public Deposit deposit(long id) {
        return queue.deposit(tenant(), id);
    }

    /** 复核实名校验与证件识别的版本关联。 */
    @Override
    public boolean identityReady(String key, long account, String version) {
        return queue.identityReady(tenant(), key, account, version) == 1;
    }

    /** 拒绝已经超时且尚未发出的任务。 */
    @Override
    public boolean failExpired(Job job) {
        return queue.failExpired(tenant(), job) == 1;
    }

    /** 外呼前固定本次申请金额和受理状态。 */
    @Override
    public boolean submit(Job job, long amount) {
        return queue.submit(tenant(), job, amount) == 1;
    }

    /** 提交协议变更前复核原请求状态。 */
    @Override
    public boolean amend(Amendment item) {
        return queue.amend(tenant(), item) == 1;
    }

    /** 返回本轮领取标识，完成任务时需携带该标识。 */
    @Override
    @Transactional(rollbackFor = Exception.class)
    public int claim(String key) {
        long tenant = tenant();
        dispatch.ensureDispatch(tenant, key);
        return queue.claim(tenant, key) == 1 ? dispatch.attempt(tenant, key) : 0;
    }

    /** 只结束当前领取批次，过期执行者不得覆盖新任务。 */
    @Override
    public void done(String key, int attempt) {
        dispatch.finish(tenant(), key, attempt);
    }

    /** 将身份核验结论与申请处理结果同步落库。 */
    @Override
    @Transactional(propagation = Propagation.MANDATORY, rollbackFor = Exception.class)
    public void finishIdentity(String request, boolean valid) {
        if (queue.finishIdentity(tenant(), request, valid) != 2) {
            throw invalidParamException("核验任务凭据不完整");
        }
    }

    /** 以原授权和金额登记解冻或冲正，区分两种渠道动作。 */
    @Override
    @Transactional(rollbackFor = Exception.class)
    public boolean release(String key, long account, String version, long amount, boolean reverse) {
        if (amount <= 0 || !key.startsWith(reverse ? "reverse:" : "release:")) {
            throw invalidParamException("解冻指令无效");
        }
        if (!reverse) {
            queue.prepareRelease(tenant(), key, account, version, amount);
        }
        return queue.submitRelease(tenant(), key, account, version, amount, reverse) == 1;
    }

    /** 拒绝在无租户约束的上下文调度任务。 */
    private long tenant() {
        if (TenantContextHolder.isIgnore() || TenantContextHolder.getTenantId() == null) {
            throw exception(FORBIDDEN);
        }
        return TenantContextHolder.getRequiredTenantId();
    }

}
