package cn.iocoder.yudao.module.haiyu.service.mini.integration;

import cn.iocoder.yudao.framework.common.util.json.JsonUtils;
import cn.iocoder.yudao.framework.tenant.core.context.TenantContextHolder;
import cn.iocoder.yudao.module.haiyu.api.customer.CustomerAccessApi;
import cn.iocoder.yudao.module.haiyu.api.customer.CustomerPrivacyApi;
import cn.iocoder.yudao.module.haiyu.api.customer.CustomerRequestApi;
import cn.iocoder.yudao.module.haiyu.api.finance.CreditDepositApi;
import cn.iocoder.yudao.module.haiyu.api.finance.RentalInvoiceApi;
import cn.iocoder.yudao.module.haiyu.api.fulfillment.ContractSigningApi;
import cn.iocoder.yudao.module.haiyu.api.fulfillment.PrivateEvidenceApi;
import cn.iocoder.yudao.module.haiyu.api.integration.MiniRequestApi.Work;
import cn.iocoder.yudao.module.haiyu.api.integration.MiniRequestApi;
import cn.iocoder.yudao.module.haiyu.api.integration.ProviderQueueApi;
import cn.iocoder.yudao.module.haiyu.api.rental.RentalOrderQueryApi;
import cn.iocoder.yudao.module.haiyu.service.mini.customer.MiniIdentityService.Documents;
import jakarta.validation.constraints.AssertTrue;
import jakarta.validation.constraints.Max;
import jakarta.validation.constraints.Min;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Positive;
import jakarta.validation.constraints.Size;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.util.List;
import java.util.UUID;

import static cn.iocoder.yudao.module.haiyu.service.rental.RentalCatalog.require;

/** 协调免押、签约和开票申请，分离渠道受理与业务确认。 */
@Service
@RequiredArgsConstructor
@Transactional(rollbackFor = Exception.class)
public class MiniProviderService {

    private final CustomerRequestApi customerRequests;
    private final CustomerAccessApi access;
    private final CustomerPrivacyApi privacy;
    private final PrivateEvidenceApi files;
    private final RentalOrderQueryApi orders;
    private final ProviderQueueApi queue;
    private final MiniRequestApi ledger;
    private final CreditDepositApi creditDeposits;
    private final ContractSigningApi contracts;
    private final RentalInvoiceApi invoiceApi;

    public record Order(@NotBlank @Size(max = 40) String number, @AssertTrue boolean consent) {}
    public record Title(@Min(1) @Max(2) int type, @NotBlank @Size(max = 120) String name,
                        @Size(max = 32) String tax) {}
    public record Invoice(@NotBlank String number, @Positive long title, @Positive Long original) {}
    public record Bill(long id, String number, long amount, int status) {}
    public record Heading(long id, String name) {}
    public record State(String request, String type, int status, String summary, Long entity) {}
    public record Overview(List<State> requests, List<Heading> titles, String expiry) {}
    public record Sign(@NotBlank @Size(max = 40) String number, @AssertTrue boolean consent,
                       @Positive long templateId, @Positive int revision, @NotBlank String digest) {}
    public record Contract(int status, String terms, String contractNo, boolean archived, Long templateId,
                           int revision, String digest) {}
    public record Credit(int score, long limit, int threshold, String reference, java.time.LocalDateTime until) {}

    /** 按业务类型建立待执行渠道申请。 */
    private String enqueue(long tenant, long customer, String type, long entity, Object data, Long provider) {
        String number = UUID.randomUUID().toString();
        create(tenant, customer, number, type, entity, data, provider);
        return number;
    }

    /** 保存本次申请与加密载荷并返回业务标识。 */
    private long create(
            long tenant,
            long customer,
            String number,
            String type,
            long entity,
            Object data,
            Long provider) {
        require(tenant == TenantContextHolder.getRequiredTenantId(), "申请租户不符");
        byte[] payload = privacy.seal(tenant, "request:" + number, JsonUtils.toJsonString(data));
        return ledger.create(customer, number, type, entity, payload, provider);
    }

    /** 聚合本人渠道申请、抬头和证件有效期（只读事务）。 */
    @Transactional(readOnly = true)
    public Overview overview() {
        var user = access.account();
        long tenant = user.tenant();
        var requests = customerRequests.requests().stream().map(item -> {
            String no = item.number();
            boolean credit = "CREDIT".equals(item.type());
            String summary = credit && item.authorized() ? "租车押金已授权" : "";
            if (item.status() == 3 && "OCR".equals(item.type())) {
                var d = JsonUtils.parseObject(privacy.open(tenant, "result:" + no, item.result()), Documents.class);
                summary = d.name().substring(0, 1) + "** · " + suffix(d.identity()) + " · " + d.category()
                        + " · 驾照有效至 " + d.end();
            }
            return new State(no, item.type(), item.status(), summary, credit ? item.entity() : null);
        }).toList();
        var titles = customerRequests.headings().stream().map(item ->
                new Heading(item.id(), privacy.open(tenant, "title:" + item.customer(), item.name()))).toList();
        return new Overview(requests, titles, customerRequests.expiry());
    }

    /** 仅服务端适配器可领取任务。适配器须以 request 作为外部幂等号。 */
    public String claim(String request, long provider) {
        var work = ledger.lock(request);
        require(work.status() <= 2, "任务已完成");
        if ("SIGN".equals(work.type())) {
            contracts.check(work);
        }
        if ("INVOICE".equals(work.type())) {
            invoiceApi.check(work);
        }
        ledger.claim(work, provider);
        return privacy.open(work.tenant(), "request:" + request, work.payload());
    }

    /** 只有尚未提交渠道的押金申请可以本地终止。 */
    public boolean expireCredit(ProviderQueueApi.Job job) {
        if (!queue.failExpired(job)) {
            return false;
        }
        reject(job.request(), job.account());
        return true;
    }

    /** 按申请类型处理明确拒绝，禁止使用未知结果推断失败。 */
    public void reject(String request, long provider) {
        var w = ledger.lock(request);
        ledger.authorize(w, provider);
        require(w.status() == 2, "任务已处理");
        switch (w.type()) {
            case "INVOICE" -> invoiceApi.reject(w);
            case "SIGN" -> contracts.reject(w);
            case "CREDIT" -> creditDeposits.reject(w);
            default -> require("OCR".equals(w.type()),"任务类型无效");
        }
        finish(w, "渠道未通过", 5);
        if ("OCR".equals(w.type())) {
            queue.finishIdentity(request, false);
        }
    }

    /** 记录授权或签约中间状态以及用户操作入口。 */
    public void pending(String request, long provider, String path) {
        var w = ledger.lock(request);
        ledger.authorize(w, provider);
        require(w.status() == 2, "任务状态已变更");
        if ("SIGN".equals(w.type())) {
            contracts.pending(w);
        }
        if (path.matches("pages/[a-zA-Z0-9_/?=&.%-]{1,900}")) {
            finish(w, path, 2);
        }
    }

    public record Launch(String appId, String path) {

        /** 禁止把渠道敏感载荷写入日志。 */
        @Override
        public String toString() {
            return "Launch[redacted]";
        }
    }

    /** 按申请定位授权或签约入口，打开外部页面不代表业务完成；只读加载凭据避免行锁内嵌 REQUIRES_NEW 与重复扣配额。 */
    @Transactional(readOnly = true)
    public Launch launch(String request, cn.iocoder.yudao.module.haiyu.service.provider.ProviderRuntime runtime) {
        access.account();
        var w = ledger.find(request);
        require(w.status() == 2 && ("SIGN".equals(w.type()) || "CREDIT".equals(w.type()))
                && w.result() != null && customerRequests.owns(w.customer()), "请稍后刷新办理进度");
        var route = runtime.inspect(w.type());
        require(route.route().id() == w.provider(), "渠道已变更");
        return new Launch(route.data().field("launchAppId"),
                JsonUtils.parseObject(privacy.open(w.tenant(),"result:"+request, w.result()), String.class));
    }

    /** 将最终结果按原申请编号加密保存。 */
    private void finish(Work work, Object result, int status) {
        ledger.saveResult(work, status, privacy.seal(work.tenant(), "result:" + work.request(),
                JsonUtils.toJsonString(result)));
    }

    /** 截取用于展示的脱敏尾号。 */
    private String suffix(String number) {
        return number.substring(number.length() - 4);
    }

    /** 在用户同意后为本人订单申请信用评估。 */
    public String credit(Order form) {
        var o = orders.lock(null, form.number());
        require(o.status() == 1 && o.deposit() > 0, "当前订单无需评估");
        String no = enqueue(o.tenant(), o.customer(), "CREDIT", o.id(), form, null);
        creditDeposits.apply(o.customer(), o.id(), no);
        return no;
    }

    /** 应用已核实且仍有效的冻结授权，保留违章押金要求。 */
    public void applyCredit(String request, long provider, Credit credit, String reference, long amount) {
        verifiedCredit(request, provider, credit);
        if (ledger.lock(request).status() != 4) {
            require(amount == 0, "评估未通过，不应存在冻结");
        } else {
            require(amount > 0 && !reference.isBlank(), "等待冻结确认");
            authorized(request, provider, reference, amount);
        }
    }

    /** 核实授权条件与本地押金记录是否匹配。 */
    public void verifiedCredit(String request, long provider, Credit credit) {
        var w = ledger.lock(request);
        ledger.authorize(w, provider);
        require("CREDIT".equals(w.type()) && w.status() == 2, "评估任务状态不符");
        boolean ok = creditDeposits.evaluate(w, new CreditDepositApi.Evaluation(provider, credit.reference(),
                credit.score(), credit.limit(), credit.threshold(), credit.until()));
        finish(w, credit, ok ? 4 : 5);
    }

    /** 已验签的冻结回执。仅抵租车押金，违章押金仍收实款。失败或过期不改变应付额。 */
    public void authorized(String request, long provider, String reference, long amount) {
        var w = ledger.lock(request);
        ledger.authorize(w, provider);
        creditDeposits.freeze(w, provider, reference, amount);
    }

    /** 核对原授权账号和金额后处理解冻回执。 */
    public void released(long provider, String action, String reference, long amount) {
        creditDeposits.release(provider, action, reference, amount);
    }

    /** 按订单归属只读查询已归档合同或待签模板，避免查询持有主单行锁。 */
    @Transactional(readOnly = true)
    public Contract contract(String number, Long storeId) {
        var o = orders.find(storeId, number);
        var signed = contracts.current(o.id(), o.revision());
        if (signed != null) {
            return new Contract(signed.status(), signed.terms(), signed.number(), signed.archived(),
                    null, o.revision(), null);
        }
        var template = contracts.template(o.id());
        return template == null ? new Contract(0, "", "", false, null, o.revision(), null)
                : new Contract(0, template.text(), "", false, template.id(), o.revision(), template.digest());
    }

    /** 根据本人订单和可用模板提交签署申请。 */
    public String sign(Sign form) {
        var order = orders.lock(null, form.number());
        require(order.status() == 2, "订单变更中或当前不可签约");
        require(form.revision() == order.revision(), "合同版本已更新，请重新阅读");
        var draft = contracts.prepare(order.id(), order.revision(), form.templateId(), form.digest());
        String no = enqueue(order.tenant(), order.customer(), "SIGN", order.id(),
                java.util.Map.of("template", draft.template(), "fields", JsonUtils.parseObject(draft.fields(), Object.class)),
                draft.template().account());
        contracts.register(order.id(), order.revision(), draft.template(), no);
        return no;
    }

    /** 将已验签的文档绑定到原始合同或开票申请。 */
    public void archived(String request, long provider, String reference, byte[] pdf, String invoiceCode)
            throws java.io.IOException {
        var w = ledger.lock(request);
        ledger.authorize(w, provider);
        require(w.status() == 2 && ("SIGN".equals(w.type()) || "INVOICE".equals(w.type())), "归档请求无效");

        // 先归档私有文件，再将同一申请关联到合同或发票，不能共用其他客户的凭证。
        long file = files.archive(w.tenant(), request, w.customer(), pdf);
        if ("SIGN".equals(w.type())) {
            contracts.archive(w, reference, file);
        } else {
            invoiceApi.archive(w, reference, file, invoiceCode);
        }
        finish(w, reference, 4);
    }

    /** 保存当前客户的开票抬头。 */
    public long title(Title form) {
        var user = access.account();
        long tenant = user.tenant();
        long customer = invoiceApi.customer();
        String name = form.name().trim();
        String tax = form.type() == 2 ? form.tax() : "";
        require(tax != null && (form.type() == 1 || tax.matches("[0-9A-Z]{15,20}")), "请核对税号");
        var title = new RentalInvoiceApi.Title(form.type(), privacy.seal(tenant, "title:" + customer, name),
                tax.isEmpty() ? null : privacy.seal(tenant, "tax:" + customer, tax));
        return invoiceApi.save(customer, title, privacy.index(tenant, "title", name + "|" + tax));
    }

    /** 仅返回本人指定订单的发票记录。 */
    public List<Bill> invoices(String number) {
        var order = orders.lock(null, number);
        return invoiceApi.bills(order.id(), order.customer()).stream()
                .map(item -> new Bill(item.id(), item.number(), item.amount(), item.status())).toList();
    }

    /** 提交开票申请，后续按订单查询实际发票状态。 */
    public String invoice(Invoice form) {
        var order = orders.lock(null, form.number());
        require(order.status() == 7, "请先完成订单");
        long tenant = order.tenant();
        long customer = order.customer();
        var stored = invoiceApi.title(customer, form.title());
        var heading = new Title(stored.type(), privacy.open(tenant, "title:" + customer, stored.name()),
                stored.tax() == null ? null : privacy.open(tenant, "tax:" + customer, stored.tax()));
        String no = UUID.randomUUID().toString();
        long id = invoiceApi.submit(order.id(), customer, no, form.title(), form.original(),
                privacy.seal(tenant, "invoice:" + no, JsonUtils.toJsonString(heading)));
        return enqueue(tenant, customer, "INVOICE", id, heading, null);
    }

}
