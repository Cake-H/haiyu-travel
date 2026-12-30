package cn.iocoder.yudao.module.pay.service.channel;

import cn.iocoder.yudao.module.pay.dal.dataobject.channel.PayChannelDO;
import cn.iocoder.yudao.module.pay.framework.pay.core.client.PayClientConfig;

/** 仅供支付客户端构造时使用，不写回渠道 DO。 */
public interface TenantPayConfig {
    PayClientConfig resolve(PayChannelDO channel, boolean notification);

    default PayClientConfig previousForNotification(PayChannelDO channel) {
        return null;
    }
}
