package cn.iocoder.yudao.module.pay.api.channel;

import cn.iocoder.yudao.framework.common.enums.UserTypeEnum;
import cn.iocoder.yudao.framework.security.core.util.SecurityFrameworkUtils;
import cn.iocoder.yudao.framework.tenant.core.context.TenantContextHolder;
import cn.iocoder.yudao.module.pay.dal.mysql.channel.TenantChannelProvisionMapper;
import cn.iocoder.yudao.module.pay.enums.PayChannelEnum;
import cn.iocoder.yudao.module.pay.framework.pay.core.client.impl.NonePayClientConfig;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Propagation;
import org.springframework.transaction.annotation.Transactional;

import java.util.Set;

import static cn.iocoder.yudao.framework.common.exception.enums.GlobalErrorCodeConstants.FORBIDDEN;
import static cn.iocoder.yudao.framework.common.exception.util.ServiceExceptionUtil.exception;
import static cn.iocoder.yudao.framework.common.exception.util.ServiceExceptionUtil.invalidParamException;

/** 账号管理在外层校验租户套餐、操作权限和商户身份，本层拒绝覆盖已有自管渠道。 */
@Service
@RequiredArgsConstructor
public class TenantPayChannelApiImpl implements TenantPayChannelApi {

    private static final String MARKER = "{\"@class\":\"" + NonePayClientConfig.class.getName() + "\"}";

    private final TenantChannelProvisionMapper provisionMapper;

    @Override
    @Transactional(propagation = Propagation.MANDATORY)
    public void provision(String appKey, String name, String channelCode, String orderNotifyUrl, String refundNotifyUrl) {
        var user = SecurityFrameworkUtils.getLoginUser();
        Long tenant = TenantContextHolder.getTenantId();
        if (tenant == null || TenantContextHolder.isIgnore() || user == null || user.getVisitTenantId() != null
                || !tenant.equals(user.getTenantId()) || !UserTypeEnum.ADMIN.getValue().equals(user.getUserType())
                || !Set.of(PayChannelEnum.WX_LITE.getCode(), PayChannelEnum.ALIPAY_WAP.getCode()).contains(channelCode)
                || !orderNotifyUrl.startsWith("https://") || !refundNotifyUrl.startsWith("https://")) {
            throw exception(FORBIDDEN);
        }
        provisionMapper.saveApp(tenant, appKey, name, orderNotifyUrl, refundNotifyUrl);
        var configs = provisionMapper.lockConfig(tenant, appKey, channelCode);
        if (configs.size() > 1 || (!configs.isEmpty() && !MARKER.equals(configs.get(0)))) {
            throw invalidParamException("原支付渠道已配置，请先完成历史商户迁移");
        }
        provisionMapper.enable(tenant, appKey, channelCode, MARKER);
    }

    @Override
    @Transactional(propagation = Propagation.MANDATORY)
    public void disable(String appKey, String channelCode) {
        var user = SecurityFrameworkUtils.getLoginUser();
        Long tenant = TenantContextHolder.getTenantId();
        if (tenant == null || TenantContextHolder.isIgnore() || user == null || user.getVisitTenantId() != null
                || !tenant.equals(user.getTenantId()) || !UserTypeEnum.ADMIN.getValue().equals(user.getUserType())
                || !Set.of(PayChannelEnum.WX_LITE.getCode(), PayChannelEnum.ALIPAY_WAP.getCode()).contains(channelCode)) {
            throw exception(FORBIDDEN);
        }
        provisionMapper.disable(tenant, appKey, channelCode);
    }

}
