package cn.iocoder.yudao.module.haiyu.api.customer;

/** 按租户及业务用途派生独立密钥，索引和密文分离。 */
public interface CustomerPrivacyApi {

    byte[] index(long tenant, String purpose, String value);

    byte[] seal(long tenant, String purpose, String text);

    String open(long tenant, String purpose, byte[] data);
}
