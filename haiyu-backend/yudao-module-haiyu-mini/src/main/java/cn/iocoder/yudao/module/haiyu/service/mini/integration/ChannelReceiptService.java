package cn.iocoder.yudao.module.haiyu.service.mini.integration;

import cn.iocoder.yudao.module.haiyu.api.customer.CustomerPrivacyApi;
import cn.iocoder.yudao.module.haiyu.api.finance.CreditDepositApi;
import cn.iocoder.yudao.module.haiyu.api.finance.SettlementPostingApi;
import cn.iocoder.yudao.module.haiyu.api.fulfillment.ContractSigningApi;
import cn.iocoder.yudao.module.haiyu.api.fulfillment.PrivateEvidenceApi;
import cn.iocoder.yudao.module.haiyu.api.fulfillment.PrivateFileApi;
import cn.iocoder.yudao.module.haiyu.api.integration.ChannelCallbackApi.Ticket;
import cn.iocoder.yudao.module.haiyu.api.integration.ChannelCallbackApi;
import cn.iocoder.yudao.module.haiyu.api.rental.RentalChangeApi;
import cn.iocoder.yudao.module.haiyu.enums.integration.MessageState;
import cn.iocoder.yudao.module.haiyu.enums.rental.RentalChangeStatusEnum;
import cn.iocoder.yudao.module.haiyu.service.provider.ProviderRuntime;
import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.ObjectMapper;
import javax.crypto.Mac;
import javax.crypto.spec.SecretKeySpec;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.security.MessageDigest;
import java.time.Instant;
import java.time.LocalDateTime;
import java.util.Base64;
import java.util.HexFormat;
import java.util.Set;

import static cn.iocoder.yudao.module.haiyu.service.rental.RentalCatalog.require;
import static java.nio.charset.StandardCharsets.UTF_8;

/** 归一化适配器回执。只有与发送前固定的业务键、账号和版本匹配的回执可推进状态。 */
@Service
@RequiredArgsConstructor
public class ChannelReceiptService {

    private static final String CHANGE_PREFIX = "change:";

    private final SettlementPostingApi posting;
    private final RentalChangeApi changes;
    private final ProviderRuntime runtime;
    private final ChannelCallbackApi callbacks;
    private final PrivateFileApi metadata;
    private final MiniProviderService tasks;
    private final CustomerPrivacyApi privacy;
    private final ObjectMapper mapper;
    private final PrivateEvidenceApi files;
    private final ContractSigningApi contracts;
    private final CreditDepositApi deposits;

    /** 业务键、渠道账号和凭据版本共同定位原请求，核验通过后才处理对应业务结果。 */
    @Transactional(rollbackFor = Exception.class)
    public void accept(long timestamp, String signature, byte[] body) throws Exception {
        long tenant = runtime.tenant();
        require(timestamp > 0 && Math.abs(Instant.now().getEpochSecond() - timestamp) <= 300
                && signature.matches("[A-Fa-f0-9]{64}") && body.length <= 24 * 1024 * 1024, "回执已过期或格式错误");
        JsonNode event = mapper.readTree(body);
        String key = event.path("request").asText();
        String ref = event.path("reference").asText("");
        require(!ref.isBlank() && ref.length() <= 96, "缺少渠道流水号");
        if ("SMS".equals(event.path("service").asText()) && key.isEmpty()) {
            key = callbacks.resolveSms(cents(event, "account"), ref);
        }
        require(key.matches("[a-zA-Z0-9:_-]{1,80}") && cents(event,"tenant") == tenant, "回执归属无效");
        Ticket t = callbacks.lock(key);
        require(t.account() == cents(event,"account") && t.type().equals(event.path("service").asText())
                && t.action().equals(event.path("action").asText()), "回执归属无效");

        byte[] digest = verifySignature(t, timestamp, signature, body);

        // 同一终态仅接受内容一致的重投，冲突回执不能覆盖已入账结果。
        if (t.digest() != null) {
            require(MessageDigest.isEqual(t.digest(), digest), "终态回执冲突");
            return;
        }
        require("MESSAGE".equals(t.action()) ? MessageState.canReceive(t.state()) : "WAIT".equals(t.state()),
                "尚未提交渠道");
        String status = event.path("status").asText();
        require(Set.of("SUCCESS","REJECTED").contains(status), "需要最终回执");
        String state = "SUCCESS".equals(status) ? "SUCCESS" : "FAILED";
        if ("MESSAGE".equals(t.action())) {
            require(!"SMS".equals(t.type()) || ref.equals(t.serial()),"短信流水不匹配");
            require(!"SUCCESS".equals(status) || "DELIVERED".equals(event.path("delivery").asText()), "尚无送达凭证");
        } else if ("RELEASE".equals(t.action()) || "REVERSE".equals(t.action())) {
            require(t.amount() == cents(event,"amountCent") && t.amount() > 0, "解冻金额不符");
            if ("SUCCESS".equals(status) && "RELEASE".equals(t.action())) {
                tasks.released(t.account(), key.substring("release:".length()), ref, t.amount());
            }
        } else if (Set.of("AMEND","VOID").contains(t.action())) {
            if ("SUCCESS".equals(status)) {
                agreement(tenant, key, t, event);
            } else {
                require(cents(event,"amountCent")==t.amount(),"合同差额不匹配");
                changes.decline(tenant, changeId(key), RentalChangeStatusEnum.APPROVED.getStatus());
            }
        } else if ("REJECTED".equals(status)) {
            tasks.reject(key, t.account());
        } else if ("CREDIT".equals(t.type())) {
            state = processCredit(tenant, key, t, event, ref);
        } else {
            require(Set.of("SIGN","INVOICE").contains(t.type()),"回执类型不支持");
            if ("INVOICE".equals(t.type())) {
                require(cents(event,"amountCent") == t.amount() && t.amount() > 0,"发票金额不符");
            }
            tasks.archived(key, t.account(), ref, Base64.getDecoder().decode(event.path("pdf").asText()),
                    event.path("invoiceCode").asText());
        }
        callbacks.finish(key, state, digest);
    }

    /** 核对协议变更金额、版本和签署文档，避免旧合同覆盖现有合同。 */
    private void agreement(long tenant, String key, Ticket ticket, JsonNode event) throws java.io.IOException {
        long amount = cents(event, "amountCent");
        require(amount == ticket.amount(), "合同差额不匹配");
        boolean cancel = "VOID".equals(ticket.action());
        var agreement = contracts.lockAgreement(changeId(key), event.path("changeNo").asText(),
                ticket.account(), event.path("contractRef").asText(), amount, cancel);
        long file = files.archive(tenant, java.util.UUID.randomUUID().toString(), agreement.customerId(),
                Base64.getDecoder().decode(event.path("pdf").asText()));
        metadata.link(file, "RENT_CHANGE", agreement.id(), cancel ? "VOID" : "SIGNED", 0);
        if (cancel) {
            contracts.voidContract(agreement);
            posting.requestRelease(tenant, agreement.orderId());
        }
    }

    /** 核对信用授权期限、额度和订单可用状态，失败时由调用方发起冲正。 */
    private boolean eligible(String key, MiniProviderService.Credit credit, long amount) {
        return credit.score() >= credit.threshold() && credit.limit() >= amount
                && deposits.canFreeze(key, credit.until(), amount);
    }

    /** 金额和标识必须为非负整数，拒绝浮点截断和溢出。 */
    private static long cents(JsonNode event, String field) {
        JsonNode node = event.path(field);
        require(node.isIntegralNumber() && node.canConvertToLong() && node.longValue() >= 0, "回执数值格式无效");
        return node.longValue();
    }

    /** 已验签的变更任务只接受登记时生成的正整数业务键。 */
    private long changeId(String key) {
        require(key.startsWith(CHANGE_PREFIX), "合同变更任务无效");
        try {
            long id = Long.parseLong(key.substring(CHANGE_PREFIX.length()));
            require(id > 0, "合同变更编号无效");
            return id;
        } catch (NumberFormatException ex) {
            throw cn.iocoder.yudao.framework.common.exception.util.ServiceExceptionUtil
                    .invalidParamException("合同变更编号无效");
        }
    }

    /** 发送时固定的账号和密钥版本决定验签凭据，返回用于终态去重的摘要。 */
    private byte[] verifySignature(Ticket t, long timestamp, String signature, byte[] body)
            throws java.security.GeneralSecurityException {
        var credentials = runtime.receipt(t.account(), t.type(), t.version());
        String secret = "MESSAGE".equals(t.action()) ? credentials.field("receiptSecret") : credentials.apiSecret();
        byte[] digest = MessageDigest.getInstance("SHA-256").digest(body);
        Mac mac = Mac.getInstance("HmacSHA256");
        mac.init(new SecretKeySpec(secret.getBytes(UTF_8),"HmacSHA256"));
        String signed = "callback\n" + timestamp + "\n" + HexFormat.of().formatHex(digest);
        require(MessageDigest.isEqual(mac.doFinal(signed.getBytes(UTF_8)), HexFormat.of().parseHex(signature)),
                "回执校验失败");
        return digest;
    }

    /** 渠道已经冻结但订单不再满足条件时，保留冲正任务，不能改写原订单。 */
    private String processCredit(long tenant, String key, Ticket t, JsonNode event, String ref) {
        long frozen = cents(event, "frozenCent");
        String auth = event.path("authorization").asText("");
        require(frozen > 0 && frozen == t.amount() && !auth.isBlank() && auth.length() <= 128, "冻结金额或凭证无效");
        var credit = new MiniProviderService.Credit(Math.toIntExact(cents(event, "score")), cents(event, "limit"),
                Math.toIntExact(cents(event, "threshold")), ref, LocalDateTime.parse(event.path("untilUtc").asText()));
        if (eligible(key, credit, frozen)) {
            tasks.applyCredit(key, t.account(), credit, auth, frozen);
            return "SUCCESS";
        }
        String undo = "reverse:" + key;
        callbacks.reserveReversal(undo, t, privacy.seal(tenant, undo, auth));
        tasks.reject(key, t.account());
        return "REVERSE";
    }
}
