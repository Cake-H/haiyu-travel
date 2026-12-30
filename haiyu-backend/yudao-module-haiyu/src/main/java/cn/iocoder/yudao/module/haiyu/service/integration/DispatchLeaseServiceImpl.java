package cn.iocoder.yudao.module.haiyu.service.integration;

import cn.iocoder.yudao.framework.tenant.core.context.TenantContextHolder;
import cn.iocoder.yudao.module.haiyu.api.finance.dto.RecoveryTaskDTO;
import cn.iocoder.yudao.module.haiyu.api.integration.DispatchLeaseApi;
import cn.iocoder.yudao.module.haiyu.dal.mysql.integration.ProviderDispatchMapper;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import static cn.iocoder.yudao.framework.common.exception.enums.GlobalErrorCodeConstants.FORBIDDEN;
import static cn.iocoder.yudao.framework.common.exception.util.ServiceExceptionUtil.exception;

/** 协调文件备份与查单任务的并发领取。 */
@Service
@RequiredArgsConstructor
public class DispatchLeaseServiceImpl implements DispatchLeaseApi {

    private final ProviderDispatchMapper mapper;

    /** 按存储账号及文件编号领取备份任务。 */
    @Override
    @Transactional(rollbackFor = Exception.class)
    public int claimBackup(long account, long file) {
        return claim(tenant(), backupKey(account, file));
    }

    /** 按领取批次确认备份，过期执行者不能覆盖新批次的结果。 */
    @Override
    public void finishBackup(long account, long file, int attempt) {
        mapper.finish(tenant(), backupKey(account, file), attempt);
    }

    /** 构造账号与文件组合键，避免切换存储目标后误用旧进度。 */
    private String backupKey(long account, long file) {
        return "backup:" + account + ":" + file;
    }

    /** 通过条件更新竞争租约，只有成功方可执行外部操作。 */
    private int claim(long tenant, String key) {
        mapper.ensureDispatch(tenant, key);
        return mapper.claim(tenant, key) == 1 ? mapper.attempt(tenant, key) : 0;
    }

    /** 领取应查单的支付或退款任务。 */
    @Override
    @Transactional(rollbackFor = Exception.class)
    public int claimRecovery(RecoveryTaskDTO task) {
        long tenant = checkTask(task);
        int attempt = claim(tenant, task.key());
        if (attempt == 8) {
            mapper.exposeForReview(task);
        }
        return attempt;
    }

    /** 仅允许持有当前批次的执行者结束查单。 */
    @Override
    @Transactional(rollbackFor = Exception.class)
    public void finishRecovery(RecoveryTaskDTO task, int attempt) {
        long tenant = checkTask(task);
        if (mapper.finish(tenant, task.key(), attempt) == 1) {
            mapper.resolveReview(tenant, task.key());
        }
    }

    /** 核对任务标识及所属企业。 */
    private long checkTask(RecoveryTaskDTO task) {
        long tenant = tenant();
        if (task.tenantId() == null || tenant != task.tenantId()
                || !task.key().matches(task.refund() ? "pay-refund:[0-9]+" : "pay-close:[0-9]+")) {
            throw exception(FORBIDDEN);
        }
        return tenant;
    }

    /** 拒绝跨租户领取或完成任务。 */
    private long tenant() {
        if (TenantContextHolder.isIgnore() || TenantContextHolder.getTenantId() == null) {
            throw exception(FORBIDDEN);
        }
        return TenantContextHolder.getRequiredTenantId();
    }

}
