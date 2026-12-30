package cn.iocoder.yudao.module.haiyu.service.finance;

import lombok.extern.slf4j.Slf4j;
import org.springframework.beans.factory.annotation.Value;
import cn.iocoder.yudao.framework.tenant.core.context.TenantContextHolder;
import cn.iocoder.yudao.module.haiyu.api.finance.PaymentRecoveryApi;
import cn.iocoder.yudao.module.haiyu.api.finance.dto.RecoveryTaskDTO;
import cn.iocoder.yudao.module.haiyu.dal.mysql.finance.PaymentRecoveryMapper;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;
import cn.iocoder.yudao.module.haiyu.api.integration.DispatchLeaseApi;

import java.util.ArrayList;
import java.util.List;

import static cn.iocoder.yudao.framework.common.exception.enums.GlobalErrorCodeConstants.FORBIDDEN;
import static cn.iocoder.yudao.framework.common.exception.util.ServiceExceptionUtil.exception;

/** 协调支付及退款查单任务。 */
@Service
@Slf4j
@RequiredArgsConstructor
public class PaymentRecoveryServiceImpl implements PaymentRecoveryApi {

    @Value("${haiyu.finance.refund-alert-minutes:30}")
    private int alertMinutes;

    private final PaymentRecoveryMapper mapper;
    private final DispatchLeaseApi leases;

    /** 选取当前租户已到重试时间的待核对交易。 */
    @Override
    public List<RecoveryTaskDTO> pending() {
        long tenant = tenant();
        List<RecoveryTaskDTO> tasks = new ArrayList<>(mapper.selectPayments(tenant));
        tasks.addAll(mapper.selectRefunds(tenant));
        Long overdue = mapper.oldestUnbound(tenant, alertMinutes);
        if (overdue != null) {
            log.warn("退款意图超龄未关联，租户 {} 最早退款单 {}，请查证，禁止重复提交", tenant, overdue);
        }
        return tasks;
    }

    /** 先领取查单任务，避免多个工作线程同时向渠道核对同一笔交易。 */
    @Override
    public int claim(RecoveryTaskDTO task) {
        return leases.claimRecovery(task);
    }

    /** 此处结束的是查单任务，资金状态由核对结果决定。 */
    @Override
    public void complete(RecoveryTaskDTO task, int attempt) {
        leases.finishRecovery(task, attempt);
    }

    /** 检查租户上下文，避免跨企业领取查单任务。 */
    private long tenant() {
        if (TenantContextHolder.isIgnore() || TenantContextHolder.getTenantId() == null) {
            throw exception(FORBIDDEN);
        }
        return TenantContextHolder.getRequiredTenantId();
    }

}
