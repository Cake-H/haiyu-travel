package cn.iocoder.yudao.module.haiyu.service.provider;

import cn.hutool.crypto.digest.DigestUtil;
import cn.iocoder.yudao.module.haiyu.service.provider.ProviderAccountService.Provider;
import cn.iocoder.yudao.module.system.framework.sms.core.client.SmsClient;
import cn.iocoder.yudao.module.system.framework.sms.core.client.impl.AliyunSmsClient;
import cn.iocoder.yudao.module.system.framework.sms.core.client.impl.TencentSmsClient;
import cn.iocoder.yudao.module.system.framework.sms.core.property.SmsChannelProperties;

import java.util.Map;
import java.util.concurrent.ConcurrentHashMap;

/**
 * 租户级短信客户端复用工厂：按（供应商、账号 ID、凭据摘要）缓存底层 SmsClient，
 * 避免每次发短信或连通性校验重复新建 HTTP 连接池，同时保证凭据轮换后自动切换新实例且不在缓存键中滞留明文密钥。
 */
public final class TenantSmsClientFactory {

    private static final int MAX_CACHE_SIZE = 256;
    private static final Map<String, SmsClient> CACHE = new ConcurrentHashMap<>();

    private TenantSmsClientFactory() {
    }

    /** 按租户凭据摘要获取或创建复用的短信客户端。 */
    public static SmsClient getOrCreate(Provider provider, long accountId, String apiKey, String apiSecret, String signature) {
        String fingerprint = DigestUtil.sha256Hex(provider.name() + "|" + accountId + "|"
                + safe(apiKey) + "|" + safe(apiSecret) + "|" + safe(signature));
        SmsClient existing = CACHE.get(fingerprint);
        if (existing != null) {
            return existing;
        }
        if (CACHE.size() >= MAX_CACHE_SIZE) {
            CACHE.clear();
        }
        return CACHE.computeIfAbsent(fingerprint, key -> {
            SmsChannelProperties config = new SmsChannelProperties();
            config.setId(accountId);
            config.setApiKey(apiKey);
            config.setApiSecret(apiSecret);
            config.setSignature(signature);
            return provider == Provider.TENCENT ? new TencentSmsClient(config) : new AliyunSmsClient(config);
        });
    }

    /** 凭据摘要空值兜底。 */
    private static String safe(String value) {
        return value == null ? "" : value;
    }

    /** 清空客户端缓存，仅用于测试或显式运维刷新。 */
    public static void clear() {
        CACHE.clear();
    }
}
