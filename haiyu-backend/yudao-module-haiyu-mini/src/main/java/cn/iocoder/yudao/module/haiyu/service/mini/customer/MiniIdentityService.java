package cn.iocoder.yudao.module.haiyu.service.mini.customer;

import cn.iocoder.yudao.framework.common.util.json.JsonUtils;
import cn.iocoder.yudao.module.haiyu.api.customer.CustomerAccessApi;
import cn.iocoder.yudao.module.haiyu.api.customer.CustomerIdentityApi;
import cn.iocoder.yudao.module.haiyu.api.customer.CustomerPrivacyApi;
import cn.iocoder.yudao.module.haiyu.api.customer.CustomerProfileApi;
import cn.iocoder.yudao.module.haiyu.api.fulfillment.PrivateEvidenceApi;
import cn.iocoder.yudao.module.haiyu.api.integration.MiniRequestApi.Work;
import cn.iocoder.yudao.module.haiyu.api.integration.MiniRequestApi;
import cn.iocoder.yudao.module.haiyu.api.integration.ProviderQueueApi;
import cn.iocoder.yudao.module.haiyu.api.rental.RentalOfferApi;
import jakarta.validation.constraints.AssertTrue;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Positive;
import jakarta.validation.constraints.Size;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.time.LocalDate;
import java.util.List;
import java.util.UUID;

import static cn.iocoder.yudao.module.haiyu.service.rental.RentalCatalog.require;

/** 处理证件识别、身份确认和微信换绑。 */
@Service
@RequiredArgsConstructor
public class MiniIdentityService {

    private final CustomerAccessApi access;
    private final CustomerPrivacyApi privacy;
    private final PrivateEvidenceApi files;
    private final CustomerProfileApi profiles;
    private final RentalOfferApi catalog;
    private final ProviderQueueApi queue;
    private final MiniRequestApi ledger;
    private final CustomerIdentityApi identities;

    public record Identity(
            @Positive long storeId,
            @NotNull @Size(min = 4, max = 4) List<@NotNull @Positive Long> files,

                           @AssertTrue boolean consent) {}
    public record Confirmation(@NotBlank String request, boolean accept) {}
    public record Documents(String name, String identity, String driverName, String licence, String category,
                            LocalDate validUntil, LocalDate start, LocalDate end, String reference, boolean matched) {

        /** 避免日志打印证件或手机号明文。 */
        @Override
        public String toString() {
            return "Documents[redacted]";
        }
    }

    /** 先在无事务状态下兑换微信授权码（避免持数据库连接等待外网），再进入短事务按真实客户 ID 加密完成客户换绑。 */
    public void rebind(String code) {
        var user = access.account();
        String old = user.mobile().isBlank() ? null : access.phone(user.member());
        access.changePhone(code);
        String updated = access.phone(user.member());
        identities.rebindOwn(
                old == null ? null : customer -> phone(user.tenant(), customer, old),
                customer -> phone(user.tenant(), customer, updated));
    }

    /** 解析微信授权码对应的手机号。 */
    private CustomerIdentityApi.Phone phone(long tenant, long customer, String number) {
        String normalized = "+86" + number;
        return new CustomerIdentityApi.Phone(privacy.index(tenant, "phone", normalized),
                privacy.seal(tenant, "mobile:" + customer, normalized), suffix(number));
    }

    /** 创建识别请求并绑定本人的证件照片。 */
    @Transactional(rollbackFor = Exception.class)
    public String identity(Identity form) {
        var user = access.account();
        catalog.active(form.storeId());
        require(!user.mobile().isBlank(), "请先绑定手机号");
        long customer = profiles.resolve(form.storeId(), user.member());
        require(form.files().stream().distinct().count() == 4, "证件照片不能重复");
        String request = UUID.randomUUID().toString();
        byte[] payload = privacy.seal(user.tenant(), "request:" + request, JsonUtils.toJsonString(form));

        // 证件照片关联到本次识别申请，确认时再按同一申请取回原始资料。
        long id = ledger.create(customer, request, "OCR", customer, payload, null);
        for (int i = 0; i < 4; i++) {
            files.attach(user.tenant(), user.member(), form.files().get(i), "QUALIFICATION", id, "SIDE_" + i);
        }
        return request;
    }

    /** 保存核验结果并结束对应申请。 */
    private void finish(Work work, Object result, int status) {
        ledger.saveResult(work, status, privacy.seal(work.tenant(), "result:" + work.request(),
                JsonUtils.toJsonString(result)));
    }

    /** 提取证件尾号用于脱敏识别。 */
    private String suffix(String number) {
        return number.substring(number.length() - 4);
    }

    /** 仅由实现渠道验签、查单和实名比对的服务端适配器调用，不接受小程序提交核验结论。 */
    @Transactional(rollbackFor = Exception.class)
    public void verifiedDocuments(String request, long provider, Documents d) {
        var w = ledger.lock(request);
        ledger.authorize(w, provider);
        require("OCR".equals(w.type()) && w.status() == 2, "任务状态不符");
        boolean valid = d.matched() && !d.name().isBlank() && d.name().equals(d.driverName())
                && d.identity().equals(d.licence()) && d.identity().matches("[0-9]{17}[0-9X]")
                && d.category().matches("[A-Z0-9]{1,12}") && !d.start().isAfter(LocalDate.now())
                && !d.end().isBefore(LocalDate.now()) && (d.validUntil() == null || !d.validUntil().isBefore(LocalDate.now()));
        finish(w, d, valid ? 3 : 5);
        queue.finishIdentity(request, valid);
    }

    /** 确认时校验识别结果与当前客户的关联，防止引用他人的证件申请。 */
    @Transactional(rollbackFor = Exception.class)
    public void confirm(Confirmation form) {
        access.account();
        Work w = ledger.lock(form.request());
        long tenant = w.tenant();
        long id = w.customer();
        require("OCR".equals(w.type()) && w.status() == 3 && java.util.Objects.equals(identities.lockOwnCustomer(), id),
                "没有待确认的本人证件");
        if (!form.accept()) {
            finish(w, "本人退回", 5);
            return;
        }
        var d = JsonUtils.parseObject(privacy.open(tenant, "result:" + w.request(), w.result()), Documents.class);
        var images = JsonUtils.parseObject(privacy.open(tenant, "request:" + w.request(), w.payload()), Identity.class).files();
        require(!d.end().isBefore(LocalDate.now()) && (d.validUntil() == null || !d.validUntil().isBefore(LocalDate.now())),
                "证件已过期");
        var proof = new CustomerIdentityApi.Proof(privacy.seal(tenant, "name:" + id, d.name()),
                privacy.seal(tenant, "id:" + id, d.identity()), suffix(d.identity()),
                privacy.seal(tenant, "licence:" + id, d.licence()), d.category(),
                images.get(0), images.get(1), images.get(2), images.get(3), w.provider(), d.reference(),
                d.validUntil(), d.start(), d.end());
        identities.confirm(id, proof);
        finish(w, "本人已确认", 4);
    }

    /** 按申请和渠道归属读取待识别的单张证件。 */
    @Transactional(rollbackFor = Exception.class)
    public byte[] document(String request, long provider, int side) throws java.io.IOException {
        var w = ledger.lock(request);
        ledger.authorize(w, provider);
        require(w.status() == 2 && "OCR".equals(w.type()) && side >= 0 && side < 4, "未受理的证件核验任务");
        var form = JsonUtils.parseObject(privacy.open(w.tenant(), "request:" + request, w.payload()), Identity.class);
        return files.read(w.tenant(), form.files().get(side), "image/jpeg");
    }

}
