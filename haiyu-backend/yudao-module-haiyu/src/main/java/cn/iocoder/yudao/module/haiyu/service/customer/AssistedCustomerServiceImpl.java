package cn.iocoder.yudao.module.haiyu.service.customer;

import cn.iocoder.yudao.framework.common.enums.TerminalEnum;
import cn.iocoder.yudao.module.haiyu.dal.mysql.customer.CustomerProfileMapper;
import cn.iocoder.yudao.module.haiyu.service.store.StoreService;
import cn.iocoder.yudao.module.member.api.user.MemberUserApi;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Propagation;
import org.springframework.transaction.annotation.Transactional;

import static cn.iocoder.yudao.framework.common.exception.util.ServiceExceptionUtil.invalidParamException;

@Service
@RequiredArgsConstructor
public class AssistedCustomerServiceImpl implements AssistedCustomerService {

    private final StoreService stores;
    private final MemberUserApi members;
    private final CustomerProfileMapper mapper;

    /** 先校验代客门店，再经会员 API 按手机号建档。 */
    @Override
    public long getOrCreateMember(long store, String mobile, String ip) {
        stores.getStore(store);
        return members.createUserIfAbsent(mobile, ip, TerminalEnum.UNKNOWN.getTerminal());
    }

    /** 并发建档依赖原会员唯一键，禁用或逻辑删除的客户不可复用。 */
    @Override
    @Transactional(propagation = Propagation.MANDATORY, rollbackFor = Exception.class)
    public long resolve(long store, long member) {
        long tenant = stores.getStore(store).getTenantId();
        mapper.createIfAbsent(tenant, store, member);
        var rows = mapper.lockCustomer(tenant, member);
        if (rows.size() != 1) {
            throw invalidParamException("关联的客户档案不可用");
        }
        return rows.get(0);
    }
}
