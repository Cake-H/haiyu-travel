package cn.iocoder.yudao.module.haiyu.service.finance;

import java.io.IOException;
import java.math.BigInteger;
import java.time.LocalDate;
import java.util.List;

/** 财务全域对账。账单按渠道日导入，查询可限定门店。 */
public interface ReconciliationService {

    record Result(long batchId, int imported, int differences) {
    }

    record Work(long id, Long storeId, Long assignee, int status, int kind, long amount,
                String trade, String number, String resolution, Long ledger, Long platform,
                long provider, Long bank, String currency, long batchId, int rowNo, long accountId,
                LocalDate day, int billType, Integer lineNo,
                      Long evidenceId, String latestOrder, Long latestProvider, Long latestBank,
                      String latestCurrency, Long latePlatform) {

        /** 补件与可比经营账之间的分差。无同单人民币证据时不推算。 */
        public BigInteger latestProviderDifference() {
            return difference(latestProvider);
        }

        /** 缺失银行栏保持为空，不能当作零到账。 */
        public BigInteger latestBankDifference() {
            return difference(latestBank);
        }

        /** 优先采用迟到分录，按外部金额减经营账金额计算，避免长整型相减溢出。 */
        private BigInteger difference(Long external) {
            Long local = latePlatform != null ? latePlatform : ledger == null ? null : platform;
            if (local == null || external == null || !"CNY".equals(latestCurrency)
                    || number == null || !number.equals(latestOrder)) {
                return null;
            }
            return BigInteger.valueOf(external).subtract(BigInteger.valueOf(local));
        }
    }

    /** 解析账单并登记所有双向差异。 */
    Result reconcile(long account, LocalDate day, int type, byte[] content) throws IOException;

    /** 按稳定主键读取差异工单。 */
    List<Work> list(long after, Long batch, Long store);

    /** 记录人工核销申请，不修改已入账金额。 */
    void propose(long id, String reason);

    /** 由另一名财务核销并记审计。 */
    void resolve(long id, String reason);

    /** 仅扫描当前租户的已结批次，按主键翻页。 */
    List<Long> pendingBatches(long after);

    /** 复查已结批次的迟到分录，返回新增工单数，不触发支付或核销。 */
    int recheck(long batchId);

    /** 追加渠道补充文件，保留原始证据及已核销结论。 */
    Result supplement(long batchId, byte[] content) throws IOException;

}
