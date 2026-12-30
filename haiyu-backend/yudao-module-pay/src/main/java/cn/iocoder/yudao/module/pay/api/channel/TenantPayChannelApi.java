package cn.iocoder.yudao.module.pay.api.channel;

public interface TenantPayChannelApi {

    /** 仅登记托管渠道标记，不传输商户凭据。 */
    void provision(String appKey, String name, String channelCode, String orderNotifyUrl, String refundNotifyUrl);

    /** 停用托管支付渠道，保持原生 pay_channel 状态与供应商账号一致。 */
    void disable(String appKey, String channelCode);

}
