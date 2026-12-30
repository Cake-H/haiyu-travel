package cn.iocoder.yudao.module.haiyu.service.integration;

import cn.iocoder.yudao.framework.tenant.core.context.TenantContextHolder;
import cn.iocoder.yudao.module.haiyu.api.integration.MiniRequestApi;
import cn.iocoder.yudao.module.haiyu.dal.dataobject.integration.ChannelReceiptDO;
import cn.iocoder.yudao.module.haiyu.dal.dataobject.integration.MiniRequestDO;
import cn.iocoder.yudao.module.haiyu.dal.mysql.integration.ChannelReceiptMapper;
import cn.iocoder.yudao.module.haiyu.dal.mysql.integration.MiniRequestMapper;
import com.baomidou.mybatisplus.core.conditions.update.LambdaUpdateWrapper;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Propagation;
import org.springframework.transaction.annotation.Transactional;

import java.util.List;
import java.util.Set;

import static cn.iocoder.yudao.framework.common.exception.enums.GlobalErrorCodeConstants.FORBIDDEN;
import static cn.iocoder.yudao.framework.common.exception.util.ServiceExceptionUtil.exception;
import static cn.iocoder.yudao.framework.common.exception.util.ServiceExceptionUtil.invalidParamException;

/** 维护小程序外部服务申请和执行状态。 */
@Service
@RequiredArgsConstructor
@Transactional(propagation = Propagation.MANDATORY, rollbackFor = Exception.class)
public class MiniRequestServiceImpl implements MiniRequestApi {

    private final MiniRequestMapper requests;
    private final ChannelReceiptMapper receipts;

    /** 创建业务申请并固定关联渠道，避免同一实体并行重复申请。 */
    @Override
    public long create(long customer, String number, String type, long entity, byte[] payload, Long preferred) {
        long tenant = tenant();
        if (!Set.of("SIGN", "INVOICE", "CREDIT", "OCR").contains(type)) {
            throw invalidParamException("服务类型无效");
        }
        if (!requests.lockActive(tenant, customer, type, entity).isEmpty()) {
            throw invalidParamException("已有申请，请查看办理进度");
        }
        long account = pin(tenant, number, type, preferred);

        // 证件识别和身份核对可能使用不同账号，需要分别保存凭据版本。
        if ("OCR".equals(type)) {
            pin(tenant, "identity:" + number, "IDENTITY", null);
        }
        MiniRequestDO row = new MiniRequestDO();
        row.setTenantId(tenant);
        row.setRequestNo(number);
        row.setCustomerId(customer);
        row.setEntityId(entity);
        row.setServiceType(type);
        row.setProviderAccountId(account);
        row.setPayloadCipher(payload);
        if (requests.insert(row) != 1 || row.getId() == null) {
            throw invalidParamException("申请未保存");
        }
        return row.getId();
    }

    /** 固定申请使用的服务账号和凭据版本，后续回执按该版本核验。 */
    private long pin(long tenant, String key, String type, Long preferred) {
        List<MiniRequestMapper.Binding> available = requests.lockBindings(tenant, type);
        if (available.size() != 1 || (preferred != null && preferred != available.get(0).id())) {
            throw invalidParamException("渠道未开通或账号不匹配，请联系企业管理员");
        }
        MiniRequestMapper.Binding selected = available.get(0);
        ChannelReceiptDO row = new ChannelReceiptDO();
        row.setTenantId(tenant);
        row.setJobKey(key);
        row.setServiceType(type);
        row.setAccountId(selected.id());
        row.setVersionRef(selected.version());
        row.setActionCode("SUBMIT");
        if (receipts.insert(row) != 1) {
            throw invalidParamException("渠道凭据未登记");
        }
        return selected.id();
    }

    /** 按租户和业务编号锁定申请。 */
    @Override
    public Work lock(String number) {
        Work work = requests.lockRequest(tenant(), number);
        if (work == null) {
            throw invalidParamException("申请不存在");
        }
        return work;
    }

    /** 只读查询申请，不持有行锁，供只读事务中的拉起入口使用。 */
    @Override
    @Transactional(readOnly = true)
    public Work find(String number) {
        Work work = requests.selectRequest(tenant(), number);
        if (work == null) {
            throw invalidParamException("申请不存在");
        }
        return work;
    }

    /** 核验执行账号与申请固定的账号是否一致。 */
    @Override
    public void authorize(Work request, long account) {
        long tenant = tenant();
        if (request.tenant() != tenant || (request.provider() != null && request.provider() != account)
                || !requests.authorized(tenant, account, request.type())) {
            throw invalidParamException("服务账户未授权");
        }
    }

    /** 领取仍可执行的申请并验证账号。 */
    @Override
    public void claim(Work request, long account) {
        authorize(request, account);
        if (request.status() != 1 && request.status() != 2) {
            throw invalidParamException("任务已完成");
        }
        if (request.status() == 2 && request.provider() != null) {
            return;
        }
        write(request, current(request).set(MiniRequestDO::getStatus, 2)
                .set(MiniRequestDO::getProviderAccountId, account));
    }

    /** 保存加密处理结果及申请状态。 */
    @Override
    public void saveResult(Work request, int status, byte[] result) {
        boolean allowed = switch (request.status()) {
            case 2 -> switch (request.type()) {
                case "OCR" -> status == 3 || status == 5;
                case "SIGN", "CREDIT" -> status == 2 || status == 4 || status == 5;
                case "INVOICE" -> status == 4 || status == 5;
                default -> false;
            };
            case 3 -> "OCR".equals(request.type()) && (status == 4 || status == 5);
            default -> false;
        };
        if (!allowed) {
            throw invalidParamException("任务状态已变更");
        }
        write(request, current(request).set(MiniRequestDO::getStatus, status)
                .set(MiniRequestDO::getResultCipher, result));
    }

    /** 构建包含租户和原状态的条件更新范围。 */
    private LambdaUpdateWrapper<MiniRequestDO> current(Work request) {
        return new LambdaUpdateWrapper<MiniRequestDO>()
                .eq(MiniRequestDO::getTenantId, tenant()).eq(MiniRequestDO::getRequestNo, request.request())
                .eq(MiniRequestDO::getServiceType, request.type()).eq(MiniRequestDO::getStatus, request.status())
                .eq(MiniRequestDO::getCustomerId, request.customer()).eq(MiniRequestDO::getEntityId, request.entity());
    }

    /** 条件更新必须命中原状态，避免并发处理覆盖已写入的结果。 */
    private void write(Work request, LambdaUpdateWrapper<MiniRequestDO> update) {
        if (request.tenant() != tenant() || requests.update(null, update) != 1) {
            throw invalidParamException("任务状态已变更");
        }
    }

    /** 在当前企业内处理渠道申请。 */
    private long tenant() {
        if (TenantContextHolder.isIgnore() || TenantContextHolder.getTenantId() == null) {
            throw exception(FORBIDDEN);
        }
        return TenantContextHolder.getRequiredTenantId();
    }

}
