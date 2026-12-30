package cn.iocoder.yudao.module.haiyu.service.provider;

import cn.iocoder.yudao.framework.common.exception.ErrorCode;
import cn.iocoder.yudao.framework.common.exception.ServiceException;
import cn.iocoder.yudao.module.system.framework.sms.core.client.SmsClient;
import org.springframework.core.env.Environment;
import org.springframework.stereotype.Component;

import java.net.URI;
import java.net.http.HttpClient;
import java.net.http.HttpRequest;
import java.net.http.HttpResponse;
import java.time.Duration;

import static cn.iocoder.yudao.framework.common.exception.util.ServiceExceptionUtil.exception;

/** 按供应商和服务类型执行连接检查。 */
@Component
public class ProviderConnectionCheck {

    private static final ErrorCode FAILED = new ErrorCode(1_091_002_004, "连接验证失败，请检查服务权限和凭据");
    private static final ErrorCode MISSING = new ErrorCode(1_091_002_005, "此账号的服务端凭据或模板编号尚未配置");
    private final Environment environment;
    private final HttpClient http = HttpClient.newBuilder().connectTimeout(Duration.ofSeconds(5)).build();

    public ProviderConnectionCheck(Environment environment) {
        this.environment = environment;
    }

    /** 依据接入模式执行非交易性连接校验。 */
    public void verify(
            ProviderAccountService.Provider provider,
            long tenant,
            long account,
            ProviderCredentials stored) {
        String prefix = "HAIYU_T" + tenant + "_P" + account + "_";
        String key = stored == null ? required(prefix + "API_KEY") : stored.apiKey();
        try {
            if (provider == ProviderAccountService.Provider.OPENAI) {
                HttpRequest request = HttpRequest.newBuilder(URI.create("https://api.openai.com/v1/models"))
                        .timeout(Duration.ofSeconds(10)).header("Authorization", "Bearer " + key).GET().build();
                if (http.send(request, HttpResponse.BodyHandlers.discarding()).statusCode() != 200) {
                    throw exception(FAILED);
                }
                return;
            }
            String secret = stored == null ? required(prefix + "API_SECRET") : stored.apiSecret();
            String template = stored == null ? required(prefix + "TEMPLATE_ID") : stored.templateId();
            String signature = stored == null ? null : stored.field("signature");
            SmsClient client = TenantSmsClientFactory.getOrCreate(provider, account, key, secret, signature);
            if (client.getSmsTemplate(template) == null) {
                throw exception(FAILED);
            }
        } catch (ServiceException ex) {
            throw ex;
        } catch (InterruptedException ex) {
            Thread.currentThread().interrupt();
            throw exception(FAILED);
        } catch (Throwable ex) {
            if (ex instanceof Error error) {
                throw error;
            }
            throw exception(FAILED);
        }
    }

    /** 只允许使用服务端登记的网关配置。 */
    public String requireBridge(String type) {
        String target = environment.getProperty("haiyu.provider.bridge." + type.toLowerCase(java.util.Locale.ROOT), "");
        if (!target.matches("https://[a-zA-Z0-9.-]+(:[0-9]{1,5})?/[a-zA-Z0-9_./-]+")) {
            throw cn.iocoder.yudao.framework.common.exception.util.ServiceExceptionUtil
                    .invalidParamException("尚未部署此服务的厂商适配器");
        }
        return target;
    }

    /** 检查连接所必需的配置字段。 */
    private String required(String name) {
        String value = environment.getProperty(name);
        if (value == null || value.isBlank()) {
            throw exception(MISSING);
        }
        return value;
    }
}
