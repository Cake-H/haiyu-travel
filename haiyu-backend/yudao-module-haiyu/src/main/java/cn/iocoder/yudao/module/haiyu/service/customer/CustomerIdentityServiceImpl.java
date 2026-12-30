package cn.iocoder.yudao.module.haiyu.service.customer;

import cn.iocoder.yudao.framework.tenant.core.context.TenantContextHolder;
import cn.iocoder.yudao.module.haiyu.framework.security.MiniMemberContext;
import cn.iocoder.yudao.module.haiyu.api.customer.CustomerIdentityApi;
import cn.iocoder.yudao.module.haiyu.dal.mysql.customer.CustomerIdentityMapper;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Propagation;
import org.springframework.transaction.annotation.Transactional;

import java.util.List;
import java.util.Objects;

import static cn.iocoder.yudao.framework.common.exception.util.ServiceExceptionUtil.invalidParamException;

/** 管理会员换绑与证件确认。 */
@Service
@RequiredArgsConstructor
@Transactional(propagation = Propagation.MANDATORY, rollbackFor = Exception.class)
public class CustomerIdentityServiceImpl implements CustomerIdentityApi {

    private final CustomerIdentityMapper mapper;

    /** 修改资料前锁定本人客户记录，后续写入沿用同一客户标识。 */
    @Override
    public Long lockOwnCustomer() {
        var user = MiniMemberContext.require();
        List<Long> customers = mapper.lockOwner(user.getTenantId(), user.getId());
        if (customers.size() > 1) {
            throw invalidParamException("存在多个客户档案，请提交客服复核");
        }
        return customers.isEmpty() ? null : customers.get(0);
    }

    /** 在同一事务中修改会员绑定及客户资料，防止两端手机号不一致。 */
    @Override
    public void rebind(long customer, Phone previous, Phone current) {
        long tenant = requireOwner(customer);
        if (previous != null) {
            updatePhone(tenant, customer, previous, 2);
        }
        updatePhone(tenant, customer, current, 1);
    }

    /** 在独立短事务中锁定本人客户并按真实客户 ID 加密更新联系电话（供微信换绑外网调用返回后调用）。 */
    @Override
    @Transactional(propagation = Propagation.REQUIRED, rollbackFor = Exception.class)
    public void rebindOwn(java.util.function.LongFunction<Phone> previousFactory,
                          java.util.function.LongFunction<Phone> currentFactory) {
        Long customer = lockOwnCustomer();
        if (customer != null) {
            Phone previous = previousFactory == null ? null : previousFactory.apply(customer);
            Phone current = currentFactory.apply(customer);
            rebind(customer, previous, current);
        }
    }

    /** 按客户归属更新联系电话，未命中则中断换绑。 */
    private void updatePhone(long tenant, long customer, Phone phone, int status) {
        mapper.reserve(tenant, customer, phone, status);
        if (!Objects.equals(mapper.lockPhone(tenant, phone.digest()), customer)) {
            throw invalidParamException("该号码关联其他档案，请提交客服复核");
        }
        if (mapper.change(tenant, customer, phone.digest(), status) != 1) {
            throw invalidParamException("号码绑定状态已变化");
        }
    }

    /** 锁定本人档案后替换有效证件，拒绝确认其他客户的申请。 */
    @Override
    public void confirm(long customer, Proof proof) {
        long tenant = requireOwner(customer);
        mapper.expireIdentities(tenant, customer);
        mapper.expireLicences(tenant, customer);
        if (mapper.insertIdentity(tenant, customer, proof) != 1 || mapper.insertLicence(tenant, customer, proof) != 1) {
            throw invalidParamException("证件登记失败");
        }
    }

    /** 核对登录会员与客户档案的关联。 */
    private long requireOwner(long customer) {
        if (!Objects.equals(lockOwnCustomer(), customer)) {
            throw invalidParamException("客户档案不匹配");
        }
        return MiniMemberContext.require().getTenantId();
    }

    /** 检查限制名单，并锁定与准驾车型匹配的有效证件。 */
    @Override
    public void checkDriver(long customer, long model, java.time.LocalDate start, java.time.LocalDate end) {
        long tenant = TenantContextHolder.getRequiredTenantId();
        if (TenantContextHolder.isIgnore() || !mapper.lockRestrictions(tenant, customer).isEmpty()) {
            throw invalidParamException("暂不满足租车条件，请联系客服");
        }
        if (mapper.lockLicenses(model, tenant, customer, start, end).isEmpty()) {
            throw invalidParamException("请先完成实名和驾照核验，并确认准驾车型及证件有效期覆盖租期");
        }
    }
}
