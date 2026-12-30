package cn.iocoder.yudao.module.haiyu.service.finance;

import cn.iocoder.yudao.framework.tenant.core.context.TenantContextHolder;
import cn.iocoder.yudao.module.haiyu.api.finance.RentalInvoiceApi;
import cn.iocoder.yudao.module.haiyu.api.integration.MiniRequestApi.Work;
import cn.iocoder.yudao.module.haiyu.dal.mysql.finance.RentalInvoiceMapper;
import cn.iocoder.yudao.module.haiyu.framework.security.MiniMemberContext;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Propagation;
import org.springframework.transaction.annotation.Transactional;

import java.util.List;

import static cn.iocoder.yudao.framework.common.exception.enums.GlobalErrorCodeConstants.FORBIDDEN;
import static cn.iocoder.yudao.framework.common.exception.util.ServiceExceptionUtil.exception;
import static cn.iocoder.yudao.module.haiyu.enums.ErrorCodeConstants.FINANCE_REQUEST_INVALID;

/** 管理发票抬头、开票请求与归档结果。 */
@Service
@RequiredArgsConstructor
@Transactional(propagation = Propagation.MANDATORY, rollbackFor = Exception.class)
public class RentalInvoiceServiceImpl implements RentalInvoiceApi {

    private static final int FAILED = 4;
    private static final int VOIDED = 5;

    private final RentalInvoiceMapper mapper;

    /** 定位当前会员所属的开票客户。 */
    @Override
    public long customer() {
        var user = MiniMemberContext.require();
        List<Long> customers = mapper.customers(user.getTenantId(), user.getId());
        if (customers.size() != 1) {
            throw exception(FINANCE_REQUEST_INVALID, "请先创建租车订单");
        }
        return customers.get(0);
    }

    /** 保存本人发票抬头，敏感字段沿用加密存储。 */
    @Override
    public long save(long customer, Title title, byte[] digest) {
        requireCustomer(customer);
        var row = new RentalInvoiceMapper.Generated();
        mapper.save(tenant(), customer, title, digest, row);
        if (row.getId() == null) {
            throw exception(FINANCE_REQUEST_INVALID, "发票抬头未保存");
        }
        return row.getId();
    }

    /** 按订单读取客户的开票记录。 */
    @Override
    public List<Bill> bills(long order, long customer) {
        requireCustomer(customer);
        return mapper.bills(tenant(), order, customer);
    }

    /** 校验所选抬头的客户归属。 */
    @Override
    public Title title(long customer, long id) {
        requireCustomer(customer);
        Title title = mapper.title(tenant(), customer, id);
        if (title == null) {
            throw exception(FINANCE_REQUEST_INVALID, "请选择本人抬头");
        }
        return title;
    }

    /** 提交开票申请时记录抬头和订单关联，实际出票由后续回执确认。 */
    @Override
    public long submit(long order, long customer, String number, long title, Long original, byte[] snapshot) {
        List<Bill> existing = bills(order, customer);
        if (existing.isEmpty() ? original != null : !java.util.Objects.equals(original, existing.get(0).id())
                || (existing.get(0).status() != FAILED && existing.get(0).status() != VOIDED)) {
            throw exception(FINANCE_REQUEST_INVALID, "已有有效开票申请或原发票尚未作废");
        }
        var row = new RentalInvoiceMapper.Generated();
        if (mapper.submit(tenant(), order, customer, number, title, original, snapshot, row) != 1 || row.getId() == null) {
            throw exception(FINANCE_REQUEST_INVALID, "没有可开票的已结清费用");
        }
        return row.getId();
    }

    /** 核对开票任务与原申请是否一致。 */
    @Override
    public void check(Work work) {
        validate(work);
        if (mapper.processing(tenant(), work.entity(), work.customer()) != 1) {
            throw exception(FINANCE_REQUEST_INVALID, "发票尚未审核");
        }
    }

    /** 处理开票拒绝结果，不产生成功凭证。 */
    @Override
    public void reject(Work work) {
        validate(work);
        if (mapper.reject(tenant(), work.entity(), work.customer()) != 1) {
            throw exception(FINANCE_REQUEST_INVALID, "开票状态已变化");
        }
    }

    /** 保存已核对的开票结果，供订单查询使用。 */
    @Override
    public void archive(Work work, String reference, long file, String invoiceCode) {
        validate(work);
        if (invoiceCode == null || invoiceCode.isBlank() || mapper.archive(tenant(), work.entity(), work.customer(),
                work.provider(), reference, file, invoiceCode) != 1) {
            throw exception(FINANCE_REQUEST_INVALID, "开票状态已变化");
        }
    }

    /** 校验开票所需订单状态及业务数据。 */
    private void validate(Work work) {
        if (work.tenant() != tenant() || !"INVOICE".equals(work.type()) || work.provider() == null) {
            throw exception(FORBIDDEN);
        }
    }

    /** 要求当前登录会员与开票客户匹配。 */
    private void requireCustomer(long id) {
        if (id != customer()) {
            throw exception(FORBIDDEN);
        }
    }

    /** 拒绝无租户范围的开票操作。 */
    private long tenant() {
        if (TenantContextHolder.isIgnore() || TenantContextHolder.getTenantId() == null) {
            throw exception(FORBIDDEN);
        }
        return TenantContextHolder.getRequiredTenantId();
    }

    /** 限定企业、门店和原申请状态，避免重复审核。 */
    @Override
    public int approveInvoice(long store, long invoice) {
        return mapper.approveInvoice(tenant(), store, invoice);
    }
}
