package cn.iocoder.yudao.module.haiyu.service.provider;

import cn.iocoder.yudao.framework.common.pojo.PageResult;
import com.fasterxml.jackson.annotation.JsonProperty;

import java.time.LocalDateTime;
import java.util.List;

/** 管理本企业的第三方账号和凭据生命周期。 */
public interface ProviderAccountService {

    enum Provider {
        OPENAI, TENCENT, ALIYUN, WECHAT, ALIPAY, CREDIT, INVOICE, GPS, VIOLATION, MODEL, EXTRA
    }

    record Account(long id, String serviceType, String providerCode, String accountCode, boolean enabled,
                          boolean granted, int version, int usedToday, int dailyLimit) {}

    record Audit(@JsonProperty("operator_id") Long operatorId, @JsonProperty("action_code") String actionCode,
                 @JsonProperty("version_no") Integer versionNo, @JsonProperty("gmt_create") LocalDateTime created) {
    }

    /** 分页查询企业账号，返回脱敏信息。 */
    PageResult<Account> page(int page, int size);

    /** 查询指定账号的操作记录。 */
    List<Audit> audit(long id);

    /** 登记服务账号并校验企业能力授权。 */
    void create(Provider provider, String code);

    /** 登记服务账号并校验企业能力授权。 */
    void create(Provider provider, String code, String type);

    /** 轮换凭据时保留历史请求核验所需的版本信息。 */
    void rotate(long id, ProviderCredentials credentials, Integer expectedVersion);

    /** 检查账号连接，不触发真实交易。 */
    String verifyConnection(long id);

    /** 切换账号可用状态。 */
    void setEnabled(long id, boolean enabled);

}
