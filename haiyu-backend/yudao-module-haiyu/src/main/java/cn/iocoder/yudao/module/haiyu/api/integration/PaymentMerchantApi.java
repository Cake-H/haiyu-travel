package cn.iocoder.yudao.module.haiyu.api.integration;

/** 支付服务路由。外部模块只可取得当前租户已启用的商户号。 */
public interface PaymentMerchantApi {

    String requireMerchant(long tenant);

}
