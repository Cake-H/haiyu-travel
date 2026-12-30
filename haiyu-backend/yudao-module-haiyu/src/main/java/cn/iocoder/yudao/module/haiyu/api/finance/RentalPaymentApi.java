package cn.iocoder.yudao.module.haiyu.api.finance;

/** 收款准备与可信通知入口。会员身份从登录上下文读取。 */
public interface RentalPaymentApi {

    long prepare(String number, String merchant, String ip);

    long supplement(String number, String merchant, String ip);

    long difference(String number, String merchant, String ip, int revision, String changeNo);

    void sync(long payId, String number);
}
