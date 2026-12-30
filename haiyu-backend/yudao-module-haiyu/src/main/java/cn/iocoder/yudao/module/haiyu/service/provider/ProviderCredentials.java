package cn.iocoder.yudao.module.haiyu.service.provider;

import java.util.Map;

/** 新字段和证书也只写入凭据密文。兼容原有三个字段的历史版本。 */
public record ProviderCredentials(String apiKey, String apiSecret, String templateId, Map<String, String> options) {
    public ProviderCredentials {
        options = options == null ? Map.of() : Map.copyOf(options);
    }

    public ProviderCredentials(String apiKey, String apiSecret, String templateId) {
        this(apiKey, apiSecret, templateId, null);
    }

    /** 兼容旧版凭据字段与扩展配置项。 */
    public String field(String name) {
        return switch (name) {
            case "apiKey" -> apiKey;
            case "apiSecret" -> apiSecret;
            case "templateId" -> templateId;
            default -> options.get(name);
        };
    }

    /** 日志输出屏蔽敏感字段，避免对象被拼接进异常信息时泄漏凭据。 */
    @Override
    public String toString() {
        return "ProviderCredentials[redacted]";
    }
}
