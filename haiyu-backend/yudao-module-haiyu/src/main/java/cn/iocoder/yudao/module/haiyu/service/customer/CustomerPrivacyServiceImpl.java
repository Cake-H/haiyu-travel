package cn.iocoder.yudao.module.haiyu.service.customer;

import cn.iocoder.yudao.module.haiyu.api.customer.CustomerPrivacyApi;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.stereotype.Service;

import java.nio.ByteBuffer;
import java.nio.charset.StandardCharsets;
import java.security.GeneralSecurityException;
import java.security.SecureRandom;
import java.util.Base64;
import javax.crypto.Cipher;
import javax.crypto.Mac;
import javax.crypto.spec.GCMParameterSpec;
import javax.crypto.spec.SecretKeySpec;

import static cn.iocoder.yudao.module.haiyu.service.rental.RentalCatalog.require;

/** 按租户及业务用途派生独立密钥，索引和密文分离。 */
@Service
public class CustomerPrivacyServiceImpl implements CustomerPrivacyApi {

    private final SecureRandom random = new SecureRandom();
    private final String master;

    public CustomerPrivacyServiceImpl(@Value("${haiyu.mini.privacy-key:}") String master) {
        this.master = master;
    }

    /** 为用途派生和检索生成带密钥的摘要。 */
    private byte[] hmac(byte[] key, String value) {
        try {
            Mac mac = Mac.getInstance("HmacSHA256");
            mac.init(new SecretKeySpec(key, "HmacSHA256"));
            return mac.doFinal(value.getBytes(StandardCharsets.UTF_8));
        } catch (GeneralSecurityException ex) {
            throw new IllegalStateException("摘要计算失败", ex);
        }
    }

    /** 按当前企业和业务用途派生独立密钥。 */
    private byte[] key(long tenant, String purpose) {
        byte[] bytes = Base64.getDecoder().decode(master);
        require(bytes.length == 32, "请先配置敏感信息密钥");
        return hmac(bytes, tenant + ":" + purpose);
    }

    /** 用于等值检索的索引与用于展示还原的密文分开存放。 */
    @Override
    public byte[] index(long tenant, String purpose, String value) {
        return hmac(key(tenant, "index:" + purpose), value);
    }

    /** 使用随机数加密隐私字段并保留解密所需信息。 */
    @Override
    public byte[] seal(long tenant, String purpose, String text) {
        byte[] nonce = new byte[12];
        random.nextBytes(nonce);
        byte[] cipher = crypt(tenant, purpose, nonce, text.getBytes(StandardCharsets.UTF_8), Cipher.ENCRYPT_MODE);
        return ByteBuffer.allocate(12 + cipher.length).put(nonce).put(cipher).array();
    }

    /** 核验密文后恢复原始业务数据。 */
    @Override
    public String open(long tenant, String purpose, byte[] data) {
        ByteBuffer buffer = ByteBuffer.wrap(data);
        byte[] nonce = new byte[12];
        buffer.get(nonce);
        byte[] body = new byte[buffer.remaining()];
        buffer.get(body);
        return new String(crypt(tenant, purpose, nonce, body, Cipher.DECRYPT_MODE), StandardCharsets.UTF_8);
    }

    /** 将企业和用途绑定到认证加密上下文。 */
    private byte[] crypt(long tenant, String purpose, byte[] nonce, byte[] bytes, int mode) {
        try {
            Cipher cipher = Cipher.getInstance("AES/GCM/NoPadding");
            cipher.init(mode, new SecretKeySpec(key(tenant, purpose), "AES"), new GCMParameterSpec(128, nonce));
            return cipher.doFinal(bytes);
        } catch (GeneralSecurityException ex) {
            throw new IllegalStateException("敏感信息校验失败", ex);
        }
    }
}
