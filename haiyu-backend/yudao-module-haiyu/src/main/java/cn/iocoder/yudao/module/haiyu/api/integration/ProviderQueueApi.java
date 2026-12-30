package cn.iocoder.yudao.module.haiyu.api.integration;

import com.fasterxml.jackson.databind.PropertyNamingStrategies;
import com.fasterxml.jackson.databind.annotation.JsonNaming;

import java.time.LocalDateTime;
import java.util.List;

/** 仅投递当前租户的任务。外部调用在领取事务结束之后执行。 */
public interface ProviderQueueApi {

    record Job(String request, String type, long entity, long account, String version) {
    }

    record Pending(String key, long account, String type, String action, String version) {
    }

    @JsonNaming(PropertyNamingStrategies.SnakeCaseStrategy.class)
    record Amendment(String jobKey, long accountId, String actionCode, String versionRef, String providerRef,
                     String changeNo, long amountDiffCent, int fromRevisionNo, int toRevisionNo,
                     int changeType, String changeSnapshot) {
        @Override
        public String toString() {
            return "Amendment";
        }
    }

    record Reversal(String key, long account, long amount, byte[] cipher) {
    }

    record Release(String number, long account, long amount, String reference) {
        @Override
        public String toString() {
            return "Release";
        }
    }

    @JsonNaming(PropertyNamingStrategies.SnakeCaseStrategy.class)
    record Invoice(long amountCent, String requestNo, Long originalInvoiceId) {
    }

    @JsonNaming(PropertyNamingStrategies.SnakeCaseStrategy.class)
    record Deposit(long amountCent, LocalDateTime rentEndAt) {
    }

    /** 按租户查询渠道任务。 */
    List<Job> jobs();

    /** 取得到期的待处理请求。 */
    List<Pending> pending();

    /** 查询待更正的请求。 */
    List<Amendment> amendments();

    /** 查询待冲正的渠道记录。 */
    List<Reversal> reversals();

    /** 查询待释放的授权。 */
    List<Release> releases();

    /** 定位原发票请求。 */
    Invoice invoice(long id);

    /** 定位原押金请求。 */
    Deposit deposit(long id);

    /** 核对证件核验前置条件。 */
    boolean identityReady(String key, long account, String version);

    /** 标记已过期的请求。 */
    boolean failExpired(Job job);

    /** 登记提交结果，不能以提交代替终态。 */
    boolean submit(Job job, long amount);

    /** 登记渠道更正动作。 */
    boolean amend(Amendment item);

    /** 按当前状态领取渠道请求。 */
    int claim(String key);

    /** 记录处理结果。 */
    void done(String key, int attempt);

    /** 在回执事务中同时校验并更新身份凭据。 */
    void finishIdentity(String request, boolean valid);

    /** 按原授权登记释放或冲正。 */
    boolean release(String key, long account, String version, long amount, boolean reverse);

}
