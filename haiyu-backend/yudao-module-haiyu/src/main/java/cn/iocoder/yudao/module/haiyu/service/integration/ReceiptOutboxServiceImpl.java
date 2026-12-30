package cn.iocoder.yudao.module.haiyu.service.integration;

import cn.iocoder.yudao.framework.tenant.core.context.TenantContextHolder;
import cn.iocoder.yudao.module.haiyu.dal.mysql.integration.EventOutboxMapper;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Propagation;
import org.springframework.transaction.annotation.Transactional;

import java.util.List;
import java.util.UUID;

import static cn.iocoder.yudao.framework.common.exception.enums.GlobalErrorCodeConstants.FORBIDDEN;
import static cn.iocoder.yudao.framework.common.exception.util.ServiceExceptionUtil.exception;
import static cn.iocoder.yudao.framework.common.exception.util.ServiceExceptionUtil.invalidParamException;

/** 协调回执事件的领取、重发和确认。 */
@Service
public class ReceiptOutboxServiceImpl implements ReceiptOutboxService {

    private final EventOutboxMapper mapper;
    private final boolean captureEnabled;

    public ReceiptOutboxServiceImpl(EventOutboxMapper mapper,
                                    @Value("${haiyu.outbox.capture-enabled:false}") boolean captureEnabled) {
        this.mapper = mapper;
        this.captureEnabled = captureEnabled;
    }

    /** 开启发布功能后在回执事务内登记事件，登记失败回滚原事务。 */
    @Override
    @Transactional(propagation = Propagation.MANDATORY, rollbackFor = Exception.class)
    public void capture(String key) {
        if (captureEnabled && mapper.capture(tenant(), key, UUID.randomUUID().toString().replace("-", "")) != 1) {
            throw invalidParamException("回执事件未登记");
        }
    }

    /** 只选取当前企业已到重试时间的内部事件。 */
    @Override
    public List<Long> pending() {
        return mapper.pending(tenant());
    }

    /** 领取时区分首次发送和超时接管，重试沿用原事件号。 */
    @Override
    @Transactional(rollbackFor = Exception.class)
    public Event claim(long id) {
        long tenant = tenant();
        if (mapper.claim(tenant, id) != 1) {
            mapper.exhaust(tenant, id);
            return null;
        }

        // 仅发布租户内部事件，带目标应用的记录不能进入该通道。
        var row = mapper.selectById(id);
        if (row == null || tenant != row.getTenantId() || row.getAudienceAppId() != null) {
            throw exception(FORBIDDEN);
        }
        return new Event(id, tenant, row.getEventUid(), row.getEventType(), row.getAggregateId(),
                row.getPayload(), row.getRetryCount());
    }

    /** 使用领取批次匹配当前任务，防止迟到的发送结果覆盖新一轮处理。 */
    @Override
    public boolean finish(Event event, boolean sent) {
        long tenant = tenant();
        if (event.tenant() != tenant) {
            throw exception(FORBIDDEN);
        }
        return mapper.finish(tenant, event.id(), event.attempt(), sent) == 1;
    }

    /** 检查消息发布使用的租户上下文。 */
    private long tenant() {
        if (TenantContextHolder.isIgnore() || TenantContextHolder.getTenantId() == null) {
            throw exception(FORBIDDEN);
        }
        return TenantContextHolder.getRequiredTenantId();
    }

}
