package cn.iocoder.yudao.module.haiyu.service.rental;

import cn.iocoder.yudao.framework.security.core.util.SecurityFrameworkUtils;
import cn.iocoder.yudao.module.haiyu.api.finance.RentalInvoiceApi;
import cn.iocoder.yudao.module.haiyu.api.finance.SettlementPostingApi;
import cn.iocoder.yudao.module.haiyu.api.fulfillment.ContractSigningApi;
import cn.iocoder.yudao.module.haiyu.api.fulfillment.PrivateEvidenceApi;
import cn.iocoder.yudao.module.haiyu.api.rental.RentalChangeApi;
import cn.iocoder.yudao.module.haiyu.api.rental.RentalReviewApi;
import cn.iocoder.yudao.module.haiyu.dal.mysql.rental.RentalReviewMapper;
import cn.iocoder.yudao.module.haiyu.enums.rental.RentalChangeStatusEnum;
import cn.iocoder.yudao.module.haiyu.service.fulfillment.FulfillmentReviewService;
import cn.iocoder.yudao.module.haiyu.service.provider.ProviderRuntime;
import cn.iocoder.yudao.module.haiyu.service.store.StoreService;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.io.IOException;
import java.util.List;

import static cn.iocoder.yudao.module.haiyu.service.rental.RentalCatalog.require;

/** 后台处理订单变更、事故及退款审核。 */
@Service
@RequiredArgsConstructor
public class RentalReviewServiceImpl implements RentalReviewApi {

    private final SettlementPostingApi posting;
    private final StoreService stores;
    private final ProviderRuntime runtime;
    private final RentalReviewMapper mapper;
    private final RentalChangeApi changes;
    private final PrivateEvidenceApi files;
    private final RentalInvoiceApi invoices;
    private final ContractSigningApi contracts;
    private final FulfillmentReviewService fulfillment;

    /** 保存分段取消费率并检查各档时间及比例。 */
    @Override
    @Transactional(rollbackFor = Exception.class)
    public void cancellation(Cancellation form) {
        long tenant = scope(form.storeId());
        var hours = form.tiers().stream().map(Tier::hours).collect(java.util.stream.Collectors.toSet());
        require(hours.contains(0) && hours.size()==form.tiers().size(),"取消规则必须包含0小时且时段不能重复");
        mapper.saveCancellation(tenant, form.storeId(),
                cn.iocoder.yudao.framework.common.util.json.JsonUtils.toJsonString(form.tiers()));
        record(tenant, form.storeId(),"CANCELLATION", form.storeId(),"更新取消规则，共"+hours.size()+"档");
    }

    /** 按授权门店查询费用规则、车型和合同配置。 */
    @Override
    public Configuration configuration(long store) {
        long tenant = scope(store);
        var rates = mapper.selectRates(tenant, store);
        var models = mapper.selectModels(store, tenant);
        var tiers = mapper.selectTiers(tenant, store);
        return new Configuration(rates.isEmpty() ? "{}" : rates.get(0), models, tiers.isEmpty() ? "[]" : tiers.get(0));
    }

    /** 核对操作员工所属企业和门店范围。 */
    private long scope(long store) {
        long tenant = runtime.tenant();
        require(stores.getStore(store).getTenantId() == tenant,"门店不可用");
        return tenant;
    }

    /** 从指定审核类型的固定查询中读取待处理记录。 */
    @Override
    public List<ReviewRow> list(long store, Kind kind, long after) {
        long tenant = scope(store);
        return mapper.selectReviews(tenant, store, after, kind.name());
    }

    /** 仅允许按交接照片槽位读取审核证据。 */
    @Override
    public byte[] photo(long store, long id, int slot) throws IOException {
        require(slot>=0 && slot<6,"照片位置无效");
        long tenant = scope(store);
        var ids = mapper.selectPhoto(tenant, store, id, slot);
        require(ids.size()==1,"凭证不可用");
        return files.read(tenant, ids.get(0),"image/jpeg");
    }

    /** 记录当前操作人、审核对象和处理原因。 */
    private void record(long tenant, long store, String action, long id, String reason) {
        require(mapper.insertReview(tenant, store, SecurityFrameworkUtils.getLoginUserId(), action, id, reason) == 1, "写入审核记录失败");
    }

    /** 按事项类型校验原状态，拒绝重复审批及申请人自审。 */
    @Override
    @Transactional(rollbackFor = Exception.class)
    public void operate(Review form, Kind kind) {
        long tenant = scope(form.storeId());
        long staff = SecurityFrameworkUtils.getLoginUserId();
        int updated = switch(kind) {
            case HANDOVER -> fulfillment.reviewHandover(form, staff, true);
            case INCIDENT -> fulfillment.resolveIncident(form, staff);
            case INVOICE -> invoices.approveInvoice(form.storeId(), form.id());
            case CHANGE -> approveChange(tenant, form, staff);
            case REFUND -> 0;
        };
        require(updated==1,"状态已变更、申请人自审或计费类型不允许，请核对");
        record(tenant, form.storeId(), kind.name(), form.id(), form.reason());
    }

    /** 锁定尚未审核的变更，拒绝后记录操作原因。 */
    @Override
    @Transactional(rollbackFor = Exception.class)
    public void decline(Review form) {
        long tenant = scope(form.storeId());
        require(!mapper.lockDeclinable(tenant, form.storeId(), form.id(), SecurityFrameworkUtils.getLoginUserId()).isEmpty(),
                "没有可驳回的申请");
        changes.decline(tenant, form.id(), RentalChangeStatusEnum.PENDING_CONFIRMATION.getStatus());
        record(tenant, form.storeId(),"DECLINE", form.id(), form.reason());
    }

    /** 核对原订单版本及签约状态，审批通过时预占目标库存并登记协议处理任务。 */
    private int approveChange(long tenant, Review form, long staff) {
        int updated = mapper.approveChange(tenant, form.storeId(), form.id(), staff);
        if (updated == 1) {
            changes.holdTargetStock(tenant, form.id());
            contracts.registerChange(form.id());
            for (Long order : mapper.selectReleaseOrders(tenant, form.id())) {
                posting.requestRelease(tenant, order);
            }
        }
        return updated;
    }

    /** 仅允许已经获批且满足生效条件的变更推进订单。 */
    @Override
    @Transactional(rollbackFor = Exception.class)
    public void apply(Review form) {
        long tenant = scope(form.storeId());
        require(mapper.countApproved(tenant, form.id(), form.storeId())==1,"无可生效变更");
        changes.effective(form.id());
        record(tenant, form.storeId(),"EFFECTIVE", form.id(), form.reason());
    }

    /** 维护门店还车计价参数。 */
    @Override
    @Transactional(rollbackFor = Exception.class)
    public void rates(Rate form) {
        long tenant = scope(form.storeId());
        mapper.saveRates(tenant, form.storeId(), form.hourly(), form.cap(), form.energy(), form.includedKm(),
                form.excessKm());
        record(tenant, form.storeId(),"RATE", form.storeId(), form.toString());
    }

    /** 核验门店车型后维护签约模板引用。 */
    @Override
    @Transactional(rollbackFor = Exception.class)
    public void template(Template form) {
        long tenant = scope(form.storeId());
        fulfillment.publishTemplate(form);
        record(tenant, form.storeId(),"TEMPLATE", form.modelId(), form.reference());
    }

    /** 退回保留原凭证和原因，不能由作业人自审。 */
    @Override
    @Transactional(rollbackFor = Exception.class)
    public void returnHandover(Review form) {
        long tenant = scope(form.storeId());
        require(fulfillment.reviewHandover(form, SecurityFrameworkUtils.getLoginUserId(), false) == 1, "交接已审核或无权退回");
        record(tenant, form.storeId(), "HANDOVER_RETURN", form.id(), form.reason());
    }
}
