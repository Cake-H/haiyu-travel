package cn.iocoder.yudao.module.haiyu.api.finance;

import cn.iocoder.yudao.module.haiyu.api.integration.MiniRequestApi.Work;

import java.time.LocalDateTime;

/** 信用评估与租车押金。违章押金不参与抵扣。 */
public interface CreditDepositApi {

    record Evaluation(long account, String reference, int score, long limit, int threshold, LocalDateTime until) {
    }

    void apply(long customer, long order, String request);

    void reject(Work work);

    boolean evaluate(Work work, Evaluation evaluation);

    void freeze(Work work, long provider, String reference, long amount);

    void release(long provider, String action, String reference, long amount);


    /** 在受信回执事务内核验冻结条件。 */
    boolean canFreeze(String key, LocalDateTime until, long amount);
}
