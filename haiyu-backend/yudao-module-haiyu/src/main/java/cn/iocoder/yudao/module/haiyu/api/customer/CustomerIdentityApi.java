package cn.iocoder.yudao.module.haiyu.api.customer;

import java.time.LocalDate;

/** 只接收不可逆索引、脱敏尾号和租户密文。 */
public interface CustomerIdentityApi {

    record Phone(byte[] digest, byte[] cipher, String suffix) {
    }

    record Proof(byte[] name, byte[] number, String suffix, byte[] licence, String category,
                 long front, long back, long driver, long appendix, long provider, String reference,
                 LocalDate validUntil, LocalDate start, LocalDate end) {
    }

    Long lockOwnCustomer();

    void rebind(long customer, Phone previous, Phone current);

    /** 在独立短事务中锁定本人档案并按真实客户主键加密完成号码换绑，避免外层持有数据库连接等待微信网络调用。 */
    void rebindOwn(java.util.function.LongFunction<Phone> previousFactory,
                   java.util.function.LongFunction<Phone> currentFactory);

    void confirm(long customer, Proof proof);

    /** 按租期和车型核验驾驶资质，不接收客户端传入的核验结果。 */
    void checkDriver(long customer, long model, java.time.LocalDate start, java.time.LocalDate end);
}
