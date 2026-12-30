package cn.iocoder.yudao.module.haiyu.service.provider;

import cn.iocoder.yudao.module.pay.dal.dataobject.channel.PayChannelDO;
import cn.iocoder.yudao.module.pay.framework.pay.core.client.PayClientConfig;
import cn.iocoder.yudao.module.pay.framework.pay.core.client.impl.alipay.AlipayPayClientConfig;
import cn.iocoder.yudao.module.pay.framework.pay.core.client.impl.weixin.WxPayClientConfig;
import cn.iocoder.yudao.module.pay.service.channel.TenantPayConfig;
import lombok.RequiredArgsConstructor;
import cn.iocoder.yudao.module.haiyu.dal.mysql.integration.ProviderAccountMapper;
import org.springframework.stereotype.Component;
import org.springframework.transaction.annotation.Propagation;
import org.springframework.transaction.annotation.Transactional;

import static cn.iocoder.yudao.framework.common.exception.util.ServiceExceptionUtil.invalidParamException;

/** 按支付渠道解析当前配置和历史通知配置。 */
@Component
@RequiredArgsConstructor
public class ProviderPayConfig implements TenantPayConfig {

    private final ProviderRuntime runtime;
    private final ProviderAccountMapper accounts;
    @org.springframework.beans.factory.annotation.Value("${haiyu.provider.callback-grace-minutes:0}")
    private int graceMinutes;

    /** 旧凭据仅用于校验历史通知，不用于发起新交易。 */
    @Override
    public PayClientConfig previousForNotification(PayChannelDO channel) {
        if (graceMinutes <= 0 || !"wx_lite".equals(channel.getCode()) || channel.getTenantId() != runtime.tenant()) {
            return null;
        }
        var route = runtime.require("PAY");
        var versions = accounts.previousVersions(route.tenant(), route.id(), channel.getAppId(), route.version(),
                -Math.min(1440, graceMinutes));
        if (versions.size() != 1) {
            return null;
        }
        var previous = runtime.previous(route, versions.get(0));
        if (!previous.apiKey().equals(route.external()) ||
                !previous.field("appId").equals(runtime.open(route, false).data().field("appId"))) return null;
        return build(previous, true, true);
    }

    /** 按通知或新交易用途选择可用凭据。 */
    @Override
    @Transactional(propagation = Propagation.REQUIRES_NEW, rollbackFor = Exception.class)
    public PayClientConfig resolve(PayChannelDO channel, boolean notification) {
        if (!"wx_lite".equals(channel.getCode()) && !"alipay_wap".equals(channel.getCode())) {
            return null;
        }
        if (channel.getTenantId() != runtime.tenant()) {
            throw invalidParamException("支付渠道不匹配");
        }
        if (!accounts.isRentalApp(channel.getTenantId(), channel.getAppId())) {
            return null;
        }
        boolean wx = "wx_lite".equals(channel.getCode());
        var route = runtime.require(wx ? "PAY" : "ALIPAY");
        // 支付/退款渠道已通过 runtime.require 校验租户授权与账号启用，不再扣减与 MINI 登录共享的 WECHAT 日配额，防止匿名登录探测打爆交易链路。
        var c = runtime.open(route, false).data();
        if (!c.apiKey().equals(route.external())) {
            throw invalidParamException("商户绑定不匹配");
        }
        return build(c, wx, notification);
    }

    /** 构建芋道支付客户端配置，区分验签与交易用途。 */
    private PayClientConfig build(ProviderCredentials c, boolean wx, boolean notification) {
        if (wx) {
            if (!notification && !c.field("appId").equals(runtime.require("MINI").external())) {
                throw invalidParamException("小程序与商户不匹配");
            }
            WxPayClientConfig config = new WxPayClientConfig();
            config.setApiVersion(WxPayClientConfig.API_VERSION_V3);
            config.setRequireCallback(true);
            config.setAppId(c.field("appId"));
            config.setMchId(c.apiKey());
            config.setApiV3Key(c.apiSecret());
            config.setPrivateKeyContent(c.field("privateKey"));
            config.setPublicKeyContent(c.field("publicKey"));
            config.setCertSerialNo(c.field("serial"));
            config.setPublicKeyId(c.field("publicKeyId"));
            return config;
        }
        AlipayPayClientConfig config = new AlipayPayClientConfig();
        config.setServerUrl("https://openapi.alipay.com/gateway.do");
        config.setAppId(c.apiKey());
        config.setMode(AlipayPayClientConfig.MODE_PUBLIC_KEY);
        config.setSignType(AlipayPayClientConfig.SIGN_TYPE_DEFAULT);
        config.setPrivateKey(strip(c.field("privateKey")));
        config.setAlipayPublicKey(strip(c.field("publicKey")));
        return config;
    }

    /** 清理证书文本的包装标记。 */
    private String strip(String pem) {
        return pem.replaceAll("-----[A-Z ]+-----|\\s", "");
    }
}
