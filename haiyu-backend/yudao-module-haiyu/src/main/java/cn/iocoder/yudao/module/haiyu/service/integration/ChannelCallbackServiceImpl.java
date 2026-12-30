package cn.iocoder.yudao.module.haiyu.service.integration;

import cn.iocoder.yudao.framework.tenant.core.context.TenantContextHolder;
import cn.iocoder.yudao.module.haiyu.api.integration.ChannelCallbackApi;
import cn.iocoder.yudao.module.haiyu.dal.dataobject.integration.ChannelReceiptDO;
import cn.iocoder.yudao.module.haiyu.dal.mysql.integration.ChannelReceiptMapper;
import cn.iocoder.yudao.module.haiyu.dal.mysql.integration.ProviderDispatchMapper;
import com.baomidou.mybatisplus.core.conditions.query.LambdaQueryWrapper;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Propagation;
import org.springframework.transaction.annotation.Transactional;

import java.util.List;

import static cn.iocoder.yudao.framework.common.exception.util.ServiceExceptionUtil.invalidParamException;

/** 按渠道业务键核对回执与原始请求。 */
@Service
@RequiredArgsConstructor
@Transactional(propagation = Propagation.MANDATORY, rollbackFor = Exception.class)
public class ChannelCallbackServiceImpl implements ChannelCallbackApi {

    private final ChannelReceiptMapper receipts;
    private final ProviderDispatchMapper dispatch;
    private final ReceiptOutboxService outbox;

    /** 按短信渠道账号和流水反查原请求号。 */
    @Override
    public String resolveSms(long account, String serial) {
        List<ChannelReceiptDO> rows = receipts.selectList(new LambdaQueryWrapper<ChannelReceiptDO>()
                .select(ChannelReceiptDO::getJobKey)
                .eq(ChannelReceiptDO::getTenantId, tenant()).eq(ChannelReceiptDO::getAccountId, account)
                .eq(ChannelReceiptDO::getMessageSerial, serial).eq(ChannelReceiptDO::getServiceType, "SMS")
                .eq(ChannelReceiptDO::getActionCode, "MESSAGE"));
        if (rows.size() != 1) {
            throw invalidParamException("短信流水尚未匹配");
        }
        return rows.get(0).getJobKey();
    }

    /** 锁定原始渠道记录，让并发回执按顺序判断当前状态。 */
    @Override
    public Ticket lock(String key) {
        Ticket ticket = receipts.lockTicket(tenant(), key);
        if (ticket == null) {
            throw invalidParamException("无待处理回执");
        }
        return ticket;
    }

    /** 先登记冲正请求，实际冲正结果由后续回执确认。 */
    @Override
    public void reserveReversal(String key, Ticket ticket, byte[] cipher) {
        ChannelReceiptDO row = new ChannelReceiptDO();
        row.setTenantId(tenant());
        row.setJobKey(key);
        row.setServiceType("CREDIT");
        row.setAccountId(ticket.account());
        row.setVersionRef(ticket.version());
        row.setActionCode("REVERSE");
        row.setAmountCent(ticket.amount());
        row.setAuthorizationCipher(cipher);
        if (receipts.insert(row) != 1) {
            throw invalidParamException("未能登记解冻任务");
        }
    }

    /** 条件写入回执摘要和终态，在原事务内登记待发布事件。 */
    @Override
    public void finish(String key, String state, byte[] digest) {
        long tenant = tenant();
        if (receipts.complete(tenant, key, state, digest) != 1) {
            throw invalidParamException("终态回执冲突");
        }
        dispatch.finishByCallback(tenant, key);
        outbox.capture(key);
    }

    /** 确定受理回执的企业边界。 */
    private long tenant() {
        if (TenantContextHolder.isIgnore() || TenantContextHolder.getTenantId() == null) {
            throw invalidParamException("缺少回执租户");
        }
        return TenantContextHolder.getRequiredTenantId();
    }

}
