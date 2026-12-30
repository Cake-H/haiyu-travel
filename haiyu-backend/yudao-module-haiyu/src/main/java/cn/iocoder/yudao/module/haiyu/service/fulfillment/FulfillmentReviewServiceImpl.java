package cn.iocoder.yudao.module.haiyu.service.fulfillment;

import cn.iocoder.yudao.module.haiyu.api.rental.RentalReviewApi.Review;
import cn.iocoder.yudao.module.haiyu.api.rental.RentalReviewApi.Template;
import cn.iocoder.yudao.module.haiyu.dal.mysql.fulfillment.ContractSigningMapper;
import cn.iocoder.yudao.module.haiyu.dal.mysql.fulfillment.FulfillmentTaskMapper;
import cn.iocoder.yudao.module.haiyu.dal.mysql.fulfillment.RentalHandoverMapper;
import cn.iocoder.yudao.module.haiyu.service.provider.ProviderRuntime;
import cn.iocoder.yudao.module.haiyu.service.rental.RentalOrderStateService;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Propagation;
import org.springframework.transaction.annotation.Transactional;

import java.util.UUID;

import static cn.iocoder.yudao.module.haiyu.service.rental.RentalCatalog.require;

@Service
@RequiredArgsConstructor
@Transactional(propagation = Propagation.MANDATORY, rollbackFor = Exception.class)
public class FulfillmentReviewServiceImpl implements FulfillmentReviewService {

    private final ProviderRuntime runtime;
    private final RentalHandoverMapper handovers;
    private final FulfillmentTaskMapper tasks;
    private final ContractSigningMapper contracts;
    private final RentalOrderStateService stateService;

    /** 原凭证保留，退回后只允许新版本补正。 */
    @Override
    public int reviewHandover(Review form, long reviewer, boolean approved) {
        long tenant = runtime.tenant();
        return approved
                ? handovers.approveHandover(reviewer, form.reason(), tenant, form.storeId(), form.id())
                : handovers.returnHandover(tenant, form.storeId(), form.id(), reviewer, form.reason());
    }

    /** 费用以分记录，拒绝重复关闭与登记人自审；全部异常闭环后自动清除订单异常标记。 */
    @Override
    public int resolveIncident(Review form, long reviewer) {
        long tenant = runtime.tenant();
        int updated = tasks.resolveIncident(form.reason(), form.charge(), reviewer, tenant, form.storeId(), form.id());
        if (updated == 1) {
            Long orderId = tasks.selectIncidentOrder(tenant, form.storeId(), form.id());
            if (orderId != null && tasks.countOpenIncidents(tenant, orderId) == 0) {
                stateService.clearException(tenant, orderId, reviewer);
            }
        }
        return updated;
    }

    /** 保留已签合同引用的历史模板。 */
    @Override
    public void publishTemplate(Template form) {
        long tenant = runtime.tenant();
        var route = runtime.require("SIGN");
        require(!contracts.selectVehicles(tenant, form.storeId(), form.modelId()).isEmpty(), "请选择本店车型");
        contracts.disableTemplate(tenant, form.storeId(), form.modelId());
        require(contracts.insertTemplate(tenant, form.storeId(), form.modelId(), UUID.randomUUID().toString().replace("-", ""),
                route.id(), form.reference(), form.text()) == 1, "合同模板登记失败");
    }
}
