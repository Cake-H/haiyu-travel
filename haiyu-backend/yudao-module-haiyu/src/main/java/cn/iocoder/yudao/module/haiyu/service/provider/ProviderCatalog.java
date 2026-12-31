package cn.iocoder.yudao.module.haiyu.service.provider;

import cn.iocoder.yudao.module.haiyu.service.provider.ProviderAccountService.Provider;
import java.util.Arrays;
import java.util.List;
import java.util.Map;

import static cn.iocoder.yudao.framework.common.exception.util.ServiceExceptionUtil.invalidParamException;

/** 由服务端约束能力、厂商、必填字段及接入模式，不接受租户填写请求地址。 */
public final class ProviderCatalog {

    public record Field(String key, String label, boolean secret, boolean multiline) {}
    public record Entry(String type, String name, Provider provider, String mode, List<Field> fields) {}

    private static final List<Entry> ALL = List.of(
            entry("MINI", "微信小程序登录与手机号", Provider.WECHAT, "SDK", "apiKey:AppID", "apiSecret:AppSecret"),
            entry("NOTICE", "微信订阅消息", Provider.WECHAT, "SDK", "apiKey:AppID", "templateId:订单受理模板 ID",
                    "orderField:订单号字段", "receiptSecret:回执适配器密钥（至少32字符）"),
            entry("PAY", "微信支付 V3", Provider.WECHAT, "SDK", "apiKey:商户号", "appId:AppID",
                    "apiSecret:APIv3 密钥", "serial:商户证书序列号", "privateKey:商户私钥 PEM",
                    "publicKeyId:微信支付公钥 ID", "publicKey:微信支付公钥 PEM"),
            entry("ALIPAY", "支付宝网页支付", Provider.ALIPAY, "SDK", "apiKey:应用 ID",
                    "privateKey:应用私钥 PEM", "publicKey:支付宝公钥 PEM"),
            entry("OCR", "身份证与驾驶证识别", Provider.TENCENT, "API", "apiKey:SecretId", "apiSecret:SecretKey"),
            entry("IDENTITY", "实名二要素核验", Provider.TENCENT, "API", "apiKey:SecretId", "apiSecret:SecretKey"),
            entry("SMS", "订单短信", Provider.TENCENT, "SDK", "apiKey:SecretId 空格 SDKAppID", "apiSecret:SecretKey",
                    "templateId:模板 ID", "signature:短信签名", "receiptSecret:回执适配器密钥（至少32字符）"),
            entry("SMS", "订单短信", Provider.ALIYUN, "SDK", "apiKey:AccessKey ID", "apiSecret:AccessKey Secret",
                    "templateId:模板 ID", "signature:短信签名", "receiptSecret:回执适配器密钥（至少32字符）"),
            entry("GPT", "智能客服", Provider.OPENAI, "API", "apiKey:API Key", "model:模型 ID"),
            entry("MAP", "地图逆地址解析", Provider.TENCENT, "API", "apiKey:WebService Key"),
            entry("STORAGE", "私有文件备份 OSS", Provider.ALIYUN, "S3", "apiKey:AccessKey ID",
                    "apiSecret:AccessKey Secret", "bucket:Bucket", "region:地域"),
            entry("STORAGE", "私有文件备份 COS", Provider.TENCENT, "S3", "apiKey:SecretId",
                    "apiSecret:SecretKey", "bucket:Bucket 含 APPID", "region:地域"),
            bridge("SIGN", "电子签约", Provider.TENCENT),
            bridge("CREDIT", "信用评估与押金授权", Provider.CREDIT),
            bridge("INVOICE", "电子发票", Provider.INVOICE),
            bridge("GPS", "车辆定位设备", Provider.GPS),
            bridge("VIOLATION", "车辆违章", Provider.VIOLATION),
            bridge("MODEL", "外部车型库", Provider.MODEL),
            bridge("EXTRA", "增值服务", Provider.EXTRA));

    private ProviderCatalog() {}

    /** 定义需要服务端适配器的渠道能力。 */
    private static Entry bridge(String type, String title, Provider provider) {
        if ("SIGN".equals(type) || "CREDIT".equals(type)) {
            return entry(type, title, provider,"BRIDGE","apiKey:接入 ID","apiSecret:适配服务签名密钥",
                    "launchAppId:渠道小程序 AppID");
        }
        return entry(type, title, provider, "BRIDGE", "apiKey:接入 ID", "apiSecret:适配服务签名密钥");
    }

    /** 组合厂商、字段约束及接入模式。 */
    private static Entry entry(String type, String name, Provider provider, String mode, String... fields) {
        return new Entry(type, name, provider, mode, Arrays.stream(fields).map(item -> {
            String[] parts = item.split(":", 2);
            return new Field(parts[0], parts[1], List.of("apiKey", "apiSecret", "privateKey", "receiptSecret").contains(parts[0]),
                    parts[0].endsWith("Key") && !"apiKey".equals(parts[0]));
        }).toList());
    }

    /** 返回允许企业配置的服务目录。 */
    public static List<Entry> list() {
        return ALL;
    }

    /** 按服务类型读取固定接入规则。 */
    public static Entry get(String type, Provider provider) {
        return ALL.stream().filter(e -> e.provider() == provider && e.type().equals(type)).findFirst()
                .orElseThrow(() -> invalidParamException("服务商与业务类型不匹配"));
    }

    /** 根据服务能力和供应商组合校验配置，拦截不受支持的接入方式。 */
    public static void validate(Entry entry, ProviderCredentials value) {
        if (value == null) {
            throw invalidParamException("请先设置凭据");
        }
        List<String> allowed = entry.fields().stream().map(Field::key).toList();
        if (!allowed.containsAll(value.options().keySet())
                || value.options().keySet().stream().anyMatch(k -> List.of("apiKey","apiSecret","templateId").contains(k))
                || (!allowed.contains("apiSecret") && value.apiSecret() != null)
                || (!allowed.contains("templateId") && value.templateId() != null)) {
            throw invalidParamException("凭据字段不匹配");
        }
        for (Field field : entry.fields()) {
            String text = value.field(field.key());
            if (text == null || text.isBlank() || text.length() > (field.multiline() ? 16384 : 512)
                    || (!field.multiline() && text.chars().anyMatch(Character::isISOControl))) {
                throw invalidParamException("请检查字段 " + field.label());
            }
        }
        Map<String, String> options = value.options();
        boolean valid = switch (entry.type()) {
            case "SIGN", "CREDIT" -> options.get("launchAppId").matches("wx[a-zA-Z0-9]{16}");
            case "MINI", "NOTICE" -> value.apiKey().matches("wx[a-zA-Z0-9]{16}");
            case "PAY" -> value.apiKey().matches("[0-9]{6,20}") && value.apiSecret().matches("[a-zA-Z0-9]{32}")
                    && options.get("appId").matches("wx[a-zA-Z0-9]{16}")
                    && options.get("serial").matches("[0-9a-fA-F]{1,64}")
                    && options.get("publicKeyId").matches("PUB_KEY_ID_[0-9]+");
            case "ALIPAY" -> value.apiKey().matches("[0-9]{10,32}");
            case "STORAGE" -> options.get("bucket").matches("[a-z0-9][a-z0-9-]{2,62}")
                    && options.get("region").matches("[a-z][a-z0-9-]{1,40}");
            default -> true;
        };
        if (!valid || (options.containsKey("receiptSecret") && options.get("receiptSecret").length() < 32)) {
            throw invalidParamException("标识、地域或密钥格式不正确");
        }
        if (options.containsKey("privateKey")) {
            try {
                var rsa = java.security.KeyFactory.getInstance("RSA");
                rsa.generatePrivate(new java.security.spec.PKCS8EncodedKeySpec(pem(options.get("privateKey"), "PRIVATE")));
                rsa.generatePublic(new java.security.spec.X509EncodedKeySpec(pem(options.get("publicKey"), "PUBLIC")));
            } catch (Exception ex) {
                throw invalidParamException("请提供 RSA PKCS8 私钥与 X509 公钥 PEM");
            }
        }
    }

    /** 检查证书与密钥的文本格式。 */
    private static byte[] pem(String text, String type) {
        return java.util.Base64.getDecoder().decode(text.replace("-----BEGIN " + type + " KEY-----", "")
                .replace("-----END " + type + " KEY-----", "").replaceAll("\\s", ""));
    }
}
