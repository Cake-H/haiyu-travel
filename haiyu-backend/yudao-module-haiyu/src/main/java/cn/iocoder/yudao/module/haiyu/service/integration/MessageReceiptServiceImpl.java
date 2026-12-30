package cn.iocoder.yudao.module.haiyu.service.integration;

import cn.iocoder.yudao.framework.common.enums.UserTypeEnum;
import cn.iocoder.yudao.framework.security.core.util.SecurityFrameworkUtils;
import cn.iocoder.yudao.framework.tenant.core.context.TenantContextHolder;
import cn.iocoder.yudao.module.haiyu.api.integration.MessageReceiptApi;
import cn.iocoder.yudao.module.haiyu.dal.dataobject.integration.ChannelReceiptDO;
import cn.iocoder.yudao.module.haiyu.dal.mysql.integration.ChannelReceiptMapper;
import cn.iocoder.yudao.module.haiyu.enums.integration.MessageState;
import com.baomidou.mybatisplus.core.conditions.update.LambdaUpdateWrapper;
import lombok.RequiredArgsConstructor;
import org.springframework.dao.DuplicateKeyException;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.util.LinkedHashMap;
import java.util.Map;
import java.util.Set;

import static cn.iocoder.yudao.framework.common.exception.enums.GlobalErrorCodeConstants.FORBIDDEN;
import static cn.iocoder.yudao.framework.common.exception.util.ServiceExceptionUtil.exception;
import static cn.iocoder.yudao.module.haiyu.enums.integration.MessageState.ACCEPTED;
import static cn.iocoder.yudao.module.haiyu.enums.integration.MessageState.READY;
import static cn.iocoder.yudao.module.haiyu.enums.integration.MessageState.REJECTED;
import static cn.iocoder.yudao.module.haiyu.enums.integration.MessageState.SUBMITTING;
import static cn.iocoder.yudao.module.haiyu.enums.integration.MessageState.UNKNOWN;

/** 真实调用在占位事务提交后执行，异步回执优先级高于同步受理。 */
@Service
@RequiredArgsConstructor
public class MessageReceiptServiceImpl implements MessageReceiptApi {

    private final ChannelReceiptMapper mapper;

    /** 依据登录会员核对消息关联订单。 */
    @Override
    public long requireOrder(String number) {
        Long id = mapper.selectPendingOrder(tenant(UserTypeEnum.MEMBER), SecurityFrameworkUtils.getLoginUserId(), number);
        if (id == null) {
            throw exception(FORBIDDEN);
        }
        return id;
    }

    /** 按渠道查询订单最后一次确认的投递状态。 */
    @Override
    public Map<String, String> delivery(String number) {
        Map<String, String> result = new LinkedHashMap<>();
        mapper.selectDelivery(tenant(UserTypeEnum.MEMBER), SecurityFrameworkUtils.getLoginUserId(), number)
                .forEach(row -> result.put(row.type(), row.state()));
        return result;
    }

    /** 在外呼前固定消息账号和版本，阻止同渠道重复发送。 */
    @Override
    @Transactional(rollbackFor = Exception.class)
    public boolean claim(String number, String type, Long accountId, String version) {
        requireOrder(number);
        if (!Set.of("NOTICE", "SMS").contains(type)) {
            throw exception(FORBIDDEN);
        }
        ChannelReceiptDO row = new ChannelReceiptDO();
        row.setTenantId(tenant(UserTypeEnum.MEMBER));
        row.setActionCode("MESSAGE");
        row.setJobKey(type + ":" + number);
        row.setServiceType(type);
        row.setAccountId(accountId);
        row.setVersionRef(version);
        row.setState(SUBMITTING.name());
        try {
            return mapper.insert(row) == 1;
        } catch (DuplicateKeyException duplicate) {
            // 人工核准后也只能使用原账号与凭据版本，并重新检查订单和客户身份。
            return mapper.update(null, pending(row.getTenantId(), row.getJobKey(), READY)
                    .eq(ChannelReceiptDO::getAccountId, accountId)
                    .eq(ChannelReceiptDO::getVersionRef, version)
                    .set(ChannelReceiptDO::getState, SUBMITTING.name())) == 1;
        }
    }

    /** 写入本次受理结果，不覆盖已收到的终态回执。 */
    @Override
    public void record(String number, String type, MessageState state, String serial) {
        if (!Set.of(ACCEPTED, REJECTED, UNKNOWN).contains(state)) {
            throw exception(FORBIDDEN);
        }
        // 回调可能已经先到，此时条件更新为零，禁止覆盖终态。
        mapper.update(null, pending(tenant(UserTypeEnum.MEMBER), type + ":" + number, SUBMITTING)
                .set(ChannelReceiptDO::getState, state.name())
                .set(serial != null, ChannelReceiptDO::getMessageSerial, serial));
    }

    /** 区分待确认与已终结的投递记录。 */
    private LambdaUpdateWrapper<ChannelReceiptDO> pending(Long tenant, String key, MessageState state) {
        return new LambdaUpdateWrapper<ChannelReceiptDO>()
                .eq(ChannelReceiptDO::getTenantId, tenant).eq(ChannelReceiptDO::getJobKey, key)
                .eq(ChannelReceiptDO::getActionCode, "MESSAGE").eq(ChannelReceiptDO::getState, state.name())
                .isNull(ChannelReceiptDO::getDigest).isNull(ChannelReceiptDO::getMessageSerial);
    }

    /** 依据已有消息记录判断能否重试，防止将等待回执的消息重复发送。 */
    @Override
    @PreAuthorize("@ss.hasPermission('haiyu:review:dispatch') and @ss.hasPermission('haiyu:provider:update')")
    @Transactional(rollbackFor = Exception.class)
    public boolean allowRetry(long id, String reason) {
        Long tenant = tenant(UserTypeEnum.ADMIN);
        if (mapper.allowRetry(tenant, id) == 0) {
            return false;
        }
        if (mapper.recordRetry(tenant, id, SecurityFrameworkUtils.getLoginUserId(), reason) != 1) {
            throw exception(FORBIDDEN);
        }
        return true;
    }

    /** 读取当前消息所属企业并确保租户过滤生效。 */
    private Long tenant(UserTypeEnum type) {
        var user = SecurityFrameworkUtils.getLoginUser();
        Long tenant = TenantContextHolder.getTenantId();
        if (tenant == null || TenantContextHolder.isIgnore() || user == null || user.getVisitTenantId() != null
                || !type.getValue().equals(user.getUserType()) || !tenant.equals(user.getTenantId())) {
            throw exception(FORBIDDEN);
        }
        return tenant;
    }

}
