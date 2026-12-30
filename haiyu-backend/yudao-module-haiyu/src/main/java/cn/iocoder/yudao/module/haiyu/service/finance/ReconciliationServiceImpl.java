package cn.iocoder.yudao.module.haiyu.service.finance;

import cn.hutool.crypto.digest.DigestUtil;
import cn.iocoder.yudao.framework.tenant.core.context.TenantContextHolder;
import cn.iocoder.yudao.module.haiyu.dal.mysql.finance.ReconciliationMapper.Batch;
import cn.iocoder.yudao.module.haiyu.dal.dataobject.finance.ReconciliationFollowupDO;
import cn.iocoder.yudao.module.haiyu.dal.mysql.finance.ReconciliationFollowupMapper;
import cn.iocoder.yudao.module.haiyu.api.fulfillment.PrivateEvidenceApi;
import cn.iocoder.yudao.module.haiyu.dal.mysql.finance.ReconciliationMapper.Entry;
import cn.iocoder.yudao.module.haiyu.dal.mysql.finance.ReconciliationMapper.GeneratedKey;
import cn.iocoder.yudao.module.haiyu.dal.mysql.finance.ReconciliationMapper.Ledger;
import cn.iocoder.yudao.module.haiyu.dal.mysql.finance.ReconciliationMapper;
import cn.iocoder.yudao.module.haiyu.dal.mysql.finance.RentalRefundMapper;
import cn.iocoder.yudao.module.haiyu.enums.finance.ReconciliationKindEnum;
import cn.iocoder.yudao.module.system.api.permission.PermissionApi;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Isolation;
import org.springframework.transaction.annotation.Transactional;

import java.io.IOException;
import java.time.LocalDate;
import java.time.ZoneOffset;
import java.util.EnumSet;
import java.util.HashSet;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Set;

import static cn.iocoder.yudao.framework.common.exception.util.ServiceExceptionUtil.exception;
import static cn.iocoder.yudao.module.haiyu.enums.ErrorCodeConstants.RECONCILIATION_DAY_OPEN;
import static cn.iocoder.yudao.module.haiyu.enums.finance.ReconciliationKindEnum.*;
import static cn.iocoder.yudao.module.haiyu.service.finance.FinanceValidation.require;

/** 复用渠道日报 UTC 日界，按租户、账号、交易号与原支付行勾稽。只写对账表和审核记录。 */
@Service
@RequiredArgsConstructor
public class ReconciliationServiceImpl implements ReconciliationService {

    private static final int REFUND_SOURCE = 2;
    private static final int TRANSACTION = 1;
    private static final int BANK_STATEMENT = 3;
    private static final int MATCHED = 2;
    private static final int MISMATCH = 3;
    private static final long ACCOUNT_SCOPE = 0L;

    private final PermissionApi permissions;
    private final PrivateEvidenceApi files;
    private final ReconciliationMapper mapper;
    private final RentalRefundMapper audits;
    private final ReconciliationFollowupMapper followups;

    private record Evidence(long entry, Long ledger, Long file, Integer row, Long staff, String trade,
                            int line, String key) {
    }

    private record Key(String trade, int line) {
    }

    /** 跨门店账单和无归属流水仅向本租户财务全量范围开放。 */
    private FinanceOperator operator(String action) {
        Set<String> menus = new HashSet<>(Set.of("haiyu:report:query", "haiyu:report:payment",
                "pay:order:query", "pay:refund:query"));
        if (action != null) {
            menus.add(FinanceReviewer.REVIEW_MENU);
            menus.add(action);
        }
        require(permissions.areTenantPermissionsEnabled(menus), "对账菜单或套餐已停用");
        var actor = FinanceOperator.current();
        var scope = permissions.getDeptDataPermission(actor.id());
        require(scope != null && Boolean.TRUE.equals(scope.getAll()), "无财务全量范围");
        return actor;
    }

    /** 同一账号同日同类仅允许一份账单，解析及本地加密在账号锁前完成。 */
    @Override
    @Transactional(isolation = Isolation.READ_COMMITTED, rollbackFor = Exception.class)
    public Result reconcile(long account, LocalDate day, int type, byte[] content) throws IOException {
        var actor = operator("haiyu:finance:import");
        long tenant = actor.tenant();
        require(type >= TRANSACTION && type <= BANK_STATEMENT && day != null, "账单类型或日期无效");
        if (!day.isBefore(LocalDate.now(ZoneOffset.UTC))) {
            throw exception(RECONCILIATION_DAY_OPEN);
        }
        var rows = StatementLine.parse(content);
        long file = files.archiveStatement(tenant, actor.id(), content);
        require(mapper.lockAccount(tenant, account) != null, "对账账号不存在");
        require(mapper.existing(tenant, account, day, type) == null, "账单已导入");
        var key = new GeneratedKey();
        require(mapper.insertBatch(key, tenant, account, day, type, file) == 1, "对账批次创建失败");
        long batch = key.getId();
        var ledger = mapper.selectLedger(tenant, account, day.atStartOfDay(), day.plusDays(1).atStartOfDay());
        int errors = compare(tenant, batch, type, rows, ledger);
        require(mapper.finish(tenant, batch, rows.size(), errors) == 1, "对账批次冲突");
        audit(actor, null, "RECON_IMPORT", batch, "导入账单");
        return new Result(batch, rows.size(), errors);
    }

    /** 单行只消费一次，重行、缺账及无渠道编号的历史分录均挂账。 */
    private int compare(long tenant, long batch, int type, List<StatementLine> rows, List<Ledger> ledger) {
        var remaining = new LinkedHashMap<Key, Ledger>(ledger.size());
        Set<Key> seen = new HashSet<>(rows.size());
        int index = 0;
        int errors = 0;
        for (Ledger item : ledger) {
            if (item.headerGap() != null) {
                errors += record(tenant, batch, rows.size() + ++index, null, item, TOTAL);
                continue;
            }
            Key key = new Key(item.trade(), item.line());
            if (item.trade() == null || item.trade().isBlank() || remaining.putIfAbsent(key, item) != null) {
                errors += record(tenant, batch, rows.size() + ++index, null, item, ATTRIBUTION);
            }
        }
        int row = 0;
        for (StatementLine line : rows) {
            Key key = new Key(line.trade(), line.line());
            Ledger item = remaining.remove(key);
            var kinds = seen.add(key) ? differences(type, line, item) : EnumSet.of(DUPLICATE);
            errors += record(tenant, batch, ++row, line, item, kinds);
        }
        for (Ledger item : remaining.values()) {
            errors += record(tenant, batch, rows.size() + ++index, null, item,
                    item.id() == null ? MISSING_LEDGER : MISSING_STATEMENT);
        }
        return errors;
    }

    /** 银行到账和渠道金额分别与平台账核对，金额相抵不能掩盖归属错误。 */
    private EnumSet<ReconciliationKindEnum> differences(int type, StatementLine line, Ledger item) {
        if (item == null) {
            return EnumSet.of(MISSING_LEDGER);
        }
        var kinds = EnumSet.noneOf(ReconciliationKindEnum.class);
        if (item.id() == null) {
            kinds.add(MISSING_LEDGER);
        } else if (!item.verified() || !line.order().equals(item.number())) {
            kinds.add(ATTRIBUTION);
        }
        if (!"CNY".equals(line.currency())) {
            kinds.add(CURRENCY);
        }
        if (line.provider() != item.amount()) {
            kinds.add(AMOUNT);
        }
        if ((type == BANK_STATEMENT && line.bank() == null)
                || (line.bank() != null && line.bank() != item.amount())) {
            kinds.add(BANK);
        }
        return kinds;
    }

    /** 单一差异仍通过同一条明细登记逻辑处理。 */
    private int record(long tenant, long batch, int row, StatementLine line, Ledger item,
                       ReconciliationKindEnum kind) {
        return record(tenant, batch, row, line, item, EnumSet.of(kind));
    }

    /** 同一明细可挂多类差异。汇总差额按分项合计减主单，银行与渠道分别比较。 */
    private int record(long tenant, long batch, int row, StatementLine line, Ledger item,
                       Set<ReconciliationKindEnum> kinds) {
        long entry = saveEntry(tenant, batch, row, line, item, kinds);
        if (item != null && item.id() == null) {
            recordGap(tenant, batch, entry, item);
            // 无 ledger_id 可回查时将原业务主键和行号随差异同事务留痕，不伪造渠道流水。
            audit(FinanceOperator.current(), item.store(), "RECON_SOURCE", entry, sourceTrace(item));
        }
        if (line != null && (item == null || item.id() == null)) {
            // 保留缺失流水的原渠道分项，迟到时关联原工单，不能自动核销。
            append(tenant, batch, new Evidence(entry, null, null, row, null, line.trade(), line.line(), "R" + row));
        }
        return kinds.size();
    }

    /** 初次导入和补充核对共用明细、分项差额及工单的写入约束。 */
    private long saveEntry(long tenant, long batch, int row, StatementLine line, Ledger item,
                           Set<ReconciliationKindEnum> kinds) {
        var entry = new Entry(line == null ? item.trade() : line.trade(), item == null ? null : item.orderId(),
                item == null ? null : item.id(), line == null ? 0 : line.provider(), line == null ? null : line.bank(),
                item == null ? null : item.amount(), line == null ? "CNY" : line.currency(),
                item == null ? null : item.bookedAt(), kinds.isEmpty() ? MATCHED : MISMATCH);
        var key = new GeneratedKey();
        require(mapper.insertEntry(key, tenant, batch, row, entry) == 1, "对账明细保存失败");
        for (var kind : kinds) {
            long external = entry.provider();
            if (kind == BANK) {
                external = entry.bank() == null ? 0 : entry.bank();
            }
            long delta = kind == TOTAL ? Math.negateExact(item.headerGap())
                    : Math.subtractExact(external, item == null ? 0 : item.amount());
            require(mapper.insertDifference(tenant, batch, key.getId(), item == null ? null : item.store(),
                    kind.getCode(), delta) == 1, "挂账失败");
        }
        return key.getId();
    }

    /** 差异归属来自台账，不采用文件内门店。 */
    @Override
    public List<Work> list(long after, Long batch, Long store) {
        return mapper.differences(null, operator(null).tenant(), after, batch, store).stream()
                .map(d -> new Work(d.id(), d.store(), d.assignee(), d.status(), d.kind(), d.amount(), d.trade(),
                        d.number(), d.resolution(), d.ledger(), d.platform(), d.provider(), d.bank(), d.currency(),
                        d.batchId(), d.rowNo(), d.accountId(), d.day(), d.billType(), d.lineNo(),
                        d.evidenceId(), d.latestOrder(), d.latestProvider(), d.latestBank(), d.latestCurrency(), d.latePlatform()))
                .toList();
    }

    /** 处置人与理由仅在待处理时可写一次。 */
    @Override
    @Transactional(rollbackFor = Exception.class)
    public void propose(long id, String reason) {
        var actor = operator("haiyu:finance:propose");
        var rows = mapper.differences(id, actor.tenant(), 0, null, null);
        require(rows.size() == 1 && mapper.lockBatch(actor.tenant(), rows.get(0).batchId()) != null,
                "差异批次已变更");
        require(mapper.propose(actor.tenant(), id, actor.id(), reason) == 1,
                "挂账状态冲突");
        audit(actor, rows.get(0).store(), "RECON_PROPOSE", id, reason);
    }

    /** 导入人及处置人均不得核销，历史无导入记录时不推断审批身份。 */
    @Override
    @Transactional(rollbackFor = Exception.class)
    public void resolve(long id, String reason) {
        var actor = operator("haiyu:finance:resolve");
        var rows = mapper.differences(id, actor.tenant(), 0, null, null);
        require(rows.size() == 1 && mapper.lockBatch(actor.tenant(), rows.get(0).batchId()) != null,
                "差异批次已变更");
        require(rows.get(0).importer() > 0 && rows.get(0).importer() != actor.id()
                && mapper.resolve(actor.tenant(), id, actor.id()) == 1, "复核人或挂账状态无效");
        audit(actor, rows.get(0).store(), "RECON_RESOLVE", id, reason);
    }

    /** 无门店的账号级导入和孤立账单使用全域审计范围，不绑定客户工单。 */
    private void audit(FinanceOperator actor, Long store, String action, long id, String reason) {
        require(reason != null && !reason.isBlank() && audits.insertReviewAudit(actor.tenant(),
                store == null ? ACCOUNT_SCOPE : store, actor.id(), action, id, reason) == 1, "请填写审计依据");
    }

    /** 异步核对不接受外部租户参数，不允许忽略租户。 */
    private long currentTenant() {
        require(!TenantContextHolder.isIgnore(), "对账租户不可用");
        return TenantContextHolder.getRequiredTenantId();
    }

    /** 当前批次以外的迟到分录由下一轮继续拾取。 */
    @Override
    public List<Long> pendingBatches(long after) {
        return mapper.pendingBatches(currentTenant(), after);
    }

    /** 锁定批次后重新计算差集，重复调度或跨实例重放不重复挂账。 */
    @Override
    @Transactional(isolation = Isolation.READ_COMMITTED, rollbackFor = Exception.class)
    public int recheck(long batchId) {
        long tenant = currentTenant();
        Batch batch = mapper.lockBatch(tenant, batchId);
        require(batch != null, "已结批次不存在");
        var recorded = new HashSet<>(mapper.recordedLedgers(tenant, batchId));
        Set<String> keys = followups.evidenceKeys(tenant, batchId);
        int row = mapper.lastRow(tenant, batchId);
        int errors = 0;
        for (Ledger item : ledger(tenant, batch)) {
            if (item.id() == null) {
                if (keys.add(gapKey(item))) {
                    var prior = mapper.priorGap(tenant, batchId, item, sourceTrace(item));
                    require(prior.size() <= 1, "历史来源证据不唯一，请核对原批次");
                    if (!prior.isEmpty()) {
                        recordGap(tenant, batchId, prior.get(0), item);
                        continue;
                    }
                    var kind = item.headerGap() == null ? MISSING_LEDGER : TOTAL;
                    long entry = saveEntry(tenant, batchId, ++row, null, item, EnumSet.of(kind));
                    recordGap(tenant, batchId, entry, item);
                    errors++;
                }
                continue;
            }
            if (!recorded.add(item.id())) {
                continue;
            }
            var open = mapper.openEntries(tenant, batchId, item.trade(), item.line());
            long entry;
            if (open.size() == 1 && item.verified()) {
                entry = open.get(0);
            } else {
                var kind = item.verified() && open.isEmpty() ? MISSING_STATEMENT : ATTRIBUTION;
                entry = saveEntry(tenant, batchId, ++row, null, item, EnumSet.of(kind));
                errors++;
            }
            append(tenant, batchId, new Evidence(entry, item.id(), null, null, null,
                    item.trade(), item.line(), "L" + item.id()));
        }
        flag(tenant, batchId, errors);
        return errors;
    }

    /** 使用渠道 UTC 日，不以任务运行日期或门店时区替换历史账日。 */
    private List<Ledger> ledger(long tenant, Batch batch) {
        return mapper.selectLedger(tenant, batch.account(), batch.day().atStartOfDay(),
                batch.day().plusDays(1).atStartOfDay());
    }

    /** 补充文件只接收变动行，按业务字段去重，不重开原批次或自动冲销。 */
    @Override
    @Transactional(isolation = Isolation.READ_COMMITTED, rollbackFor = Exception.class)
    public Result supplement(long batchId, byte[] content) throws IOException {
        var actor = operator("haiyu:finance:import");
        long tenant = actor.tenant();
        var lines = StatementLine.parse(content);
        require(!lines.isEmpty(), "补充账单不能为空");
        Batch batch = mapper.lockBatch(tenant, batchId);
        require(batch != null, "已结批次不存在");
        var keys = followups.evidenceKeys(tenant, batchId);
        StatementLine.parse(files.read(tenant, batch.file(), "text/csv")).forEach(line -> keys.add(fingerprint(line)));
        Set<Key> submitted = new HashSet<>();
        for (StatementLine line : lines) {
            require(submitted.add(new Key(line.trade(), line.line())) && keys.add(fingerprint(line)), "补充账单存在重复行");
        }
        long file = files.archiveStatement(tenant, actor.id(), content);
        int errors = appendStatement(actor, batch, lines, file);
        flag(tenant, batchId, errors);
        audit(actor, null, "RECON_SUPPLEMENT", batchId, "追加渠道证据文件 " + file);
        return new Result(batchId, lines.size(), errors);
    }

    /** 一行只关联唯一的在办差异。已核销、缺少经营账或归属不明时保留新的复核任务。 */
    private int appendStatement(FinanceOperator actor, Batch batch, List<StatementLine> lines, long file) {
        long tenant = actor.tenant();
        int row = mapper.lastRow(tenant, batch.id());
        int errors = 0;
        int fileRow = 0;
        var local = new LinkedHashMap<Key, Ledger>();
        Set<Key> ambiguous = new HashSet<>();
        for (Ledger item : ledger(tenant, batch)) {
            if (item.id() == null || item.trade() == null) {
                continue;
            }
            Key key = new Key(item.trade(), item.line());
            if (local.putIfAbsent(key, item) != null) {
                ambiguous.add(key);
            }
        }
        for (StatementLine line : lines) {
            var open = mapper.openEntries(tenant, batch.id(), line.trade(), line.line());
            long entry;
            if (open.size() == 1) {
                entry = open.get(0);
            } else {
                Key key = new Key(line.trade(), line.line());
                boolean conflict = ambiguous.contains(key) || !open.isEmpty();
                Ledger item = conflict ? null : local.get(key);
                var kinds = conflict ? EnumSet.of(ATTRIBUTION) : differences(batch.type(), line, item);
                entry = saveEntry(tenant, batch.id(), ++row, line, item, kinds);
                errors += kinds.size();
            }
            append(tenant, batch.id(), new Evidence(entry, null, file, ++fileRow, actor.id(),
                    line.trade(), line.line(), fingerprint(line)), line);
        }
        return errors;
    }

    /** 指纹按规范化字段生成，不能通过换行符或整数前导零重复导入。 */
    private String fingerprint(StatementLine line) {
        return "S" + DigestUtil.sha256Hex(line.trade() + "," + line.order() + "," + line.line() + ","
                + line.provider() + "," + line.bank() + "," + line.currency());
    }

    /** 追加证据与工单处于同一事务。 */
    private void append(long tenant, long batch, Evidence evidence) {
        append(tenant, batch, evidence, null);
    }

    /** 保持既有审计格式。匹配旧批次还须同时校验原订单、归属、金额与交易号。 */
    private String sourceTrace(Ledger item) {
        String source = item.sourceType() == REFUND_SOURCE ? "退款单" : "支付单";
        String detail = item.headerGap() == null ? "分项 " + item.line() : "主单合计";
        return source + " " + item.sourceId() + " " + detail;
    }

    /** 主单合计使用行号零，支付和退款的同号主键不能相互去重。 */
    private String gapKey(Ledger item) {
        return "G" + item.sourceType() + ":" + item.sourceId() + ":" + item.line();
    }

    /** 记录无经营流水时的来源，不为后台任务虚构操作人。 */
    private void recordGap(long tenant, long batch, long entry, Ledger item) {
        append(tenant, batch, new Evidence(entry, null, null, null, null,
                item.trade(), item.line(), gapKey(item)));
    }

    /** 与处置和核销共享批次锁，补件或迟到分录到达后必须重新处置。 */
    private void append(long tenant, long batch, Evidence evidence, StatementLine line) {
        var row = new ReconciliationFollowupDO();
        row.setTenantId(tenant);
        row.setBatchId(batch);
        row.setEntryId(evidence.entry());
        row.setLedgerId(evidence.ledger());
        row.setSourceFileId(evidence.file());
        row.setFileRow(evidence.row());
        row.setStaffId(evidence.staff());
        row.setProviderTradeNo(evidence.trade());
        row.setSourceLineNo(evidence.line());
        row.setEvidenceKey(evidence.key());
        if (line != null) {
            row.setProviderCent(line.provider());
            row.setBankCent(line.bank());
            row.setCurrencyCode(line.currency());
            row.setSourceOrderNo(line.order());
        }
        if (line != null || evidence.ledger() != null) {
            mapper.reopen(tenant, batch, evidence.entry());
        }
        require(followups.insert(row) == 1, "追加对账证据失败");
    }

    /** 仅增加新差异计数，不覆盖原始导入行数和核销记录。 */
    private void flag(long tenant, long batch, int errors) {
        if (errors > 0) {
            require(mapper.flag(tenant, batch, errors) == 1, "对账批次状态已变化");
        }
    }

}
