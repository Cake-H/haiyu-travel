package cn.iocoder.yudao.module.haiyu.service.fulfillment;

import cn.iocoder.yudao.framework.common.util.json.JsonUtils;
import cn.iocoder.yudao.module.haiyu.api.fulfillment.DeliveryFeeApi;
import cn.iocoder.yudao.module.haiyu.api.rental.RentalOfferApi.Store;
import cn.iocoder.yudao.module.haiyu.dal.mysql.fulfillment.DeliveryFeeMapper;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.stereotype.Service;

import java.nio.ByteBuffer;
import java.nio.charset.StandardCharsets;
import java.security.GeneralSecurityException;
import java.security.SecureRandom;
import java.util.Base64;
import javax.crypto.Cipher;
import javax.crypto.spec.GCMParameterSpec;
import javax.crypto.spec.SecretKeySpec;

import static cn.iocoder.yudao.module.haiyu.service.rental.RentalCatalog.require;

/** 只接受已配置的径向距离档，区域多边形必须另接地图服务。 */
@Service
public class DeliveryFeeServiceImpl implements DeliveryFeeApi {

    private static final int NONCE_BYTES = 12;
    private final SecureRandom random = new SecureRandom();
    private final String key;
    private final DeliveryFeeMapper mapper;

    public DeliveryFeeServiceImpl(DeliveryFeeMapper mapper, @Value("${haiyu.mini.delivery-key:}") String key) {
        this.mapper = mapper;
        this.key = key;
    }

    /** 以门店为起点匹配配送距离档，费用不能直接采用客户端报价。 */
    @Override
    public Rule match(long tenant, Store store, Destination point) {
        if (point == null) {
            return null;
        }
        require(store.delivery() && !key.isBlank(), "该门店暂未开通送车服务");
        var values = mapper.selectFees(tenant, store.id(), store.longitude(), store.latitude(), point.longitude(),
                point.latitude());
        require(!values.isEmpty(), "地址不在已开通的送车范围内");
        return values.get(0);
    }

    /** 按订单归属加密客户配送位置。 */
    @Override
    public byte[] seal(long tenant, long quote, Destination point) {
        if (point == null) {
            return null;
        }
        byte[] nonce = new byte[NONCE_BYTES];
        random.nextBytes(nonce);
        byte[] bytes = crypt(tenant, quote, nonce, Cipher.ENCRYPT_MODE, JsonUtils.toJsonString(point)
                .getBytes(StandardCharsets.UTF_8));
        return ByteBuffer.allocate(nonce.length + bytes.length).put(nonce).put(bytes).array();
    }

    /** 按对应业务上下文恢复配送信息。 */
    @Override
    public Destination open(long tenant, long quote, byte[] encoded) {
        if (encoded == null) {
            return null;
        }
        ByteBuffer buffer = ByteBuffer.wrap(encoded);
        byte[] nonce = new byte[NONCE_BYTES];
        buffer.get(nonce);
        byte[] data = new byte[buffer.remaining()];
        buffer.get(data);
        byte[] clear = crypt(tenant, quote, nonce, Cipher.DECRYPT_MODE, data);
        return JsonUtils.parseObject(new String(clear, StandardCharsets.UTF_8), Destination.class);
    }

    /** 使用认证加密保护地址及坐标。 */
    private byte[] crypt(long tenant, long quote, byte[] nonce, int mode, byte[] data) {
        try {
            byte[] secret = Base64.getDecoder().decode(key);
            require(secret.length == 32, "送车地址密钥配置错误");
            Cipher cipher = Cipher.getInstance("AES/GCM/NoPadding");
            cipher.init(mode, new SecretKeySpec(secret, "AES"), new GCMParameterSpec(128, nonce));
            cipher.updateAAD(ByteBuffer.allocate(16).putLong(tenant).putLong(quote).array());
            return cipher.doFinal(data);
        } catch (GeneralSecurityException | IllegalArgumentException ex) {
            throw new IllegalStateException("配送地址加解密失败", ex);
        }
    }
}
