package cn.iocoder.yudao.module.haiyu.dal.mysql.finance;

import cn.iocoder.yudao.framework.mybatis.core.mapper.BaseMapperX;
import cn.iocoder.yudao.module.haiyu.dal.dataobject.finance.ReconciliationDO;
import org.apache.ibatis.annotations.Mapper;
import org.apache.ibatis.annotations.Param;

import java.time.LocalDate;
import java.time.LocalDateTime;
import java.util.List;

@Mapper
public interface ReconciliationMapper extends BaseMapperX<ReconciliationDO> {

    @lombok.Data
    class GeneratedKey {
        private Long id;
    }

    record Ledger(Long id, long store, long orderId, String number, int line, String trade,
                  long amount, boolean verified, LocalDateTime bookedAt, Long headerGap, long sourceId, int sourceType) {
    }

    record Entry(String trade, Long orderId, Long ledger, long provider, Long bank, Long platform,
                 String currency, LocalDateTime time, int status) {
    }

    record Difference(long id, Long store, Long assignee, int status, int kind, long amount,
                      String trade, String number, String resolution, Long ledger, Long platform,
                      long provider, Long bank, String currency, long importer, long batchId,
                      int rowNo, long accountId, LocalDate day, int billType, Integer lineNo,
                      Long evidenceId, String latestOrder, Long latestProvider, Long latestBank,
                      String latestCurrency, Long latePlatform) {
    }

    /** 锁定当前租户支付账号，串行化账单导入。 */
    Long lockAccount(@Param("tenant") long tenant, @Param("account") long account);

    /** 按账号、渠道日和账单类型排除重复导入。 */
    Long existing(@Param("tenant") long tenant,
            @Param("account") long account,
            @Param("day") LocalDate day,
            @Param("type") int type);

    /** 创建批次并保留私有文件编号。 */
    int insertBatch(@Param("key") GeneratedKey key,
            @Param("tenant") long tenant,
            @Param("account") long account,
            @Param("day") LocalDate day,
            @Param("type") int type,
            @Param("file") long file);

    /** 按 UTC 左闭右开区间核对支付、退款、分项和经营账。 */
    List<Ledger> selectLedger(@Param("tenant") long tenant,
            @Param("account") long account,
            @Param("start") LocalDateTime start,
            @Param("end") LocalDateTime end);

    /** 写入分单位核对明细并返回主键。 */
    int insertEntry(@Param("key") GeneratedKey key,
            @Param("tenant") long tenant,
            @Param("batch") long batch,
            @Param("row") int row,
            @Param("e") Entry e);

    /** 登记渠道减经营账的差额，单位分。 */
    int insertDifference(@Param("tenant") long tenant,
            @Param("batch") long batch,
            @Param("entry") long entry,
            @Param("store") Long store,
            @Param("kind") int kind,
            @Param("amount") long amount);

    /** 记录首次导入结果，禁止覆盖已结束批次。 */
    int finish(@Param("tenant") long tenant,
            @Param("batch") long batch,
            @Param("count") int count,
            @Param("errors") int errors);

    /** 按授权租户、门店和稳定主键查询工单。 */
    List<Difference> differences(@Param("id") Long id,
            @Param("tenant") long tenant,
            @Param("after") long after,
            @Param("batch") Long batch,
            @Param("store") Long store);

    /** 登记核销理由及申请人，仅允许待处置工单。 */
    int propose(@Param("tenant") long tenant,
            @Param("id") long id,
            @Param("actor") long actor,
            @Param("reason") String reason);

    /** 独立复核后核销，排除处置人及补充材料提交人。 */
    int resolve(@Param("tenant") long tenant, @Param("id") long id, @Param("actor") long actor);

    record Batch(long id, long account, LocalDate day, int type, long file) {
    }

    /** 按渠道 UTC 日筛选已结批次中尚无核对记录的支付或退款流水。 */
    List<Long> pendingBatches(@Param("tenant") long tenant, @Param("after") long after);

    /** 与更正文件、迟到流水的追加写串行，禁止重开批次。 */
    Batch lockBatch(@Param("tenant") long tenant, @Param("batch") long batch);

    /** 返回当前批次最大行号，调用时必须持有批次锁。 */
    int lastRow(@Param("tenant") long tenant, @Param("batch") long batch);

    /** 批次内已记录的账本主键，包含晚到匹配。 */
    List<Long> recordedLedgers(@Param("tenant") long tenant, @Param("batch") long batch);

    /** 查找同笔同分项未核销的差异，不能把后续证据覆盖到已结工单。 */
    List<Long> openEntries(@Param("tenant") long tenant, @Param("batch") long batch,
                           @Param("trade") String trade, @Param("line") int line);

    /** 保留原始导入行数，累计新增差异并转入待核对状态。 */
    int flag(@Param("tenant") long tenant, @Param("batch") long batch, @Param("count") int count);


    /** 批次锁内撤销受新证据影响的在办意见，零行表示没有待核销的旧意见。 */
    int reopen(@Param("tenant") long tenant, @Param("batch") long batch, @Param("entry") long entry);


    /** 只匹配同批次原交易、金额、流水号及既有来源审计均一致的历史缺账明细。 */
    List<Long> priorGap(@Param("tenant") long tenant, @Param("batch") long batch,
                        @Param("item") Ledger item, @Param("trace") String trace);

}
