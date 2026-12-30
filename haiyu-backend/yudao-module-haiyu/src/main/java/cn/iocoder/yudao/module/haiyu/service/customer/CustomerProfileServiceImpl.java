package cn.iocoder.yudao.module.haiyu.service.customer;

import cn.iocoder.yudao.module.haiyu.api.customer.CustomerProfileApi;
import cn.iocoder.yudao.module.haiyu.api.customer.StoreStaffApi;
import cn.iocoder.yudao.module.haiyu.dal.mysql.customer.CustomerProfileMapper;
import cn.iocoder.yudao.module.haiyu.framework.security.MiniMemberContext;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.util.List;

import static cn.iocoder.yudao.framework.common.exception.enums.GlobalErrorCodeConstants.FORBIDDEN;
import static cn.iocoder.yudao.framework.common.exception.util.ServiceExceptionUtil.exception;
import static cn.iocoder.yudao.framework.common.exception.util.ServiceExceptionUtil.invalidParamException;

/** 关联会员与租户内的租赁客户档案。 */
@Service
@RequiredArgsConstructor
public class CustomerProfileServiceImpl implements CustomerProfileApi {

    private final CustomerProfileMapper mapper;
    private final StoreStaffApi staff;

    /** 预订时解析客户标识，与只读资料查询分开，避免浏览页面产生档案。 */
    @Override
    @Transactional(rollbackFor = Exception.class)
    public long resolve(long store, long member) {
        var user = MiniMemberContext.require();
        long tenant = user.getTenantId();
        if (!mapper.active(tenant, store)) {
            throw invalidParamException("门店不可用");
        }
        if (member == user.getId()) {
            mapper.createIfAbsent(tenant, store, member);
        } else if (!staff.canServe(store, member)) {
            throw exception(FORBIDDEN);
        }
        return customer(tenant, member);
    }

    /** 在指定门店范围内查询会员租赁档案。 */
    @Override
    public Profile lookup(long store, long member) {
        long tenant = MiniMemberContext.require().getTenantId();
        if (!staff.canServe(store, member)) {
            throw exception(FORBIDDEN);
        }
        long id = customer(tenant, member);
        return new Profile(mapper.summary(tenant, store, id), mapper.orders(tenant, store, id));
    }

    /** 按企业与会员组合定位客户，避免混用同手机号的跨租户档案。 */
    private long customer(long tenant, long member) {
        List<Long> ids = mapper.customers(tenant, member);
        if (ids.size() != 1) {
            throw invalidParamException("暂不满足租车条件，请联系客服");
        }
        return ids.get(0);
    }

}
