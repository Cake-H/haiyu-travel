package cn.iocoder.yudao.module.haiyu.service.fulfillment;

import cn.iocoder.yudao.framework.tenant.core.context.TenantContextHolder;
import cn.iocoder.yudao.module.haiyu.api.fulfillment.ContractSigningApi;
import cn.iocoder.yudao.module.haiyu.api.integration.MiniRequestApi.Work;
import cn.iocoder.yudao.module.haiyu.dal.mysql.fulfillment.AgreementCallbackMapper;
import cn.iocoder.yudao.module.haiyu.dal.mysql.fulfillment.ContractSigningMapper;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Propagation;
import org.springframework.transaction.annotation.Transactional;

import static cn.iocoder.yudao.framework.common.exception.enums.GlobalErrorCodeConstants.FORBIDDEN;
import static cn.iocoder.yudao.framework.common.exception.util.ServiceExceptionUtil.exception;
import static cn.iocoder.yudao.framework.common.exception.util.ServiceExceptionUtil.invalidParamException;

/** 管理合同模板、签署申请及合同归档。 */
@Service
@RequiredArgsConstructor
@Transactional(propagation = Propagation.MANDATORY, rollbackFor = Exception.class)
public class ContractSigningServiceImpl implements ContractSigningApi {

    private final ContractSigningMapper mapper;
    private final AgreementCallbackMapper agreements;

    /** 读取当前订单关联的有效签约信息。 */
    @Override
    public Signed current(long order, int revision) {
        return mapper.current(tenant(), order, revision);
    }

    /** 按车型和门店匹配合同模板。 */
    @Override
    public Template template(long order) {
        return mapper.template(tenant(), order);
    }

    /** 发起签约前检查订单和模板，签署结果另行确认。 */
    @Override
    public Draft prepare(long order, int revision, long template, String digest) {
        long tenant = tenant();
        if (!mapper.lockChanges(tenant, order).isEmpty()) {
            throw invalidParamException("订单变更中或当前不可签约");
        }
        Template current = mapper.template(tenant, order);
        if (current == null) {
            throw invalidParamException("请先配置本店车型合同模板");
        }
        if (current.id() != template || !current.digest().equals(digest)) {
            throw invalidParamException("合同版本已更新，请重新阅读");
        }
        if (!mapper.lockContracts(tenant, order).isEmpty()) {
            throw invalidParamException("已有合同，请刷新签约状态");
        }
        String snapshot = mapper.snapshot(tenant, order, revision);
        if (snapshot == null) {
            throw invalidParamException("订单版本已变化");
        }
        return new Draft(current, snapshot);
    }

    /** 登记签署申请及对应订单版本。 */
    @Override
    public void register(long order, int revision, Template template, String request) {
        long tenant = tenant();
        int count = mapper.reuse(tenant, order, request, template, revision);
        if (count == 0) {
            count = mapper.insertContract(tenant, order, request, template, revision);
        }
        requireOne(count);
    }

    /** 确认合同仍属于待处理的签署请求。 */
    @Override
    public void check(Work work) {
        validate(work);
        requireOne(mapper.valid(tenant(), work.request(), work.entity(), work.customer(), work.provider()));
    }

    /** 处理渠道拒签，不触发履约任务。 */
    @Override
    public void reject(Work work) {
        validate(work);
        requireOne(mapper.reject(tenant(), work.request(), work.entity(), work.provider()));
    }

    /** 保存等待用户签署的中间状态。 */
    @Override
    public void pending(Work work) {
        validate(work);
        if (mapper.pending(tenant(), work.request(), work.entity(), work.provider()) == 0) {
            check(work);
        }
    }

    /** 将已验证合同凭证与订单版本关联。 */
    @Override
    public void archive(Work work, String reference, long file) {
        validate(work);
        requireOne(mapper.archive(tenant(), reference, file, work.request(), work.provider(),
                work.customer(), work.entity()));
    }

    /** 验证签约业务前置条件。 */
    private void validate(Work work) {
        if (work.tenant() != tenant() || !"SIGN".equals(work.type()) || work.provider() == null) {
            throw exception(FORBIDDEN);
        }
    }

    /** 要求恰好更新一条合同记录，避免并发覆盖。 */
    private void requireOne(int count) {
        if (count != 1) {
            throw invalidParamException("订单版本或合同状态已变化");
        }
    }

    /** 校验租户范围后访问合同数据。 */
    private long tenant() {
        if (TenantContextHolder.isIgnore() || TenantContextHolder.getTenantId() == null) {
            throw exception(FORBIDDEN);
        }
        return TenantContextHolder.getRequiredTenantId();
    }

    /** 查找已归档但尚未完成派单的订单，供后台补偿。 */
    @Override
    @Transactional(readOnly = true)
    public java.util.List<Long> pendingDispatch(long cursor) {
        return mapper.pendingDispatch(tenant(), cursor);
    }

    /** 交车前检查签约版本与当前取车时段。 */
    @Override
    public boolean canPickUp(long orderId) {
        return mapper.countSignedForPickup(tenant(), orderId) == 1;
    }

    /** 变更生效必须有与变更申请关联的已签文件。 */
    @Override
    public boolean hasAmendment(long changeId) {
        return mapper.countAmendments(tenant(), changeId) > 0;
    }

    /** 随审批事务固定原合同渠道，不以生成任务视为签署完成。 */
    @Override
    public void registerChange(long changeId) {
        mapper.registerChange(tenant(), changeId);
    }
    /** 锁定变更协议并核对渠道凭据及差额。 */
    @Override
    public Agreement lockAgreement(long id, String number, long account, String reference, long amount, boolean cancel) {
        Agreement agreement = agreements.lockAgreement(tenant(), id, number, account, reference, amount, cancel);
        if (agreement == null) {
            throw invalidParamException("合同变更回执不匹配");
        }
        return agreement;
    }

    /** 将被替换的原合同标记为失效。 */
    @Override
    public void voidContract(Agreement agreement) {
        if (agreements.voidContract(tenant(), agreement) != 1) {
            throw invalidParamException("合同状态已变化");
        }
    }
}
