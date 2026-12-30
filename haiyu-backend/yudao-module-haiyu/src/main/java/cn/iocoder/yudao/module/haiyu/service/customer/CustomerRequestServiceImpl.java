package cn.iocoder.yudao.module.haiyu.service.customer;

import cn.iocoder.yudao.module.haiyu.api.customer.CustomerRequestApi;
import cn.iocoder.yudao.module.haiyu.dal.mysql.customer.CustomerRequestMapper;
import cn.iocoder.yudao.module.haiyu.framework.security.MiniMemberContext;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;

import java.util.List;

/** 查询客户提交的渠道申请和开票资料。 */
@Service
@RequiredArgsConstructor
public class CustomerRequestServiceImpl implements CustomerRequestApi {

    private final CustomerRequestMapper mapper;

    /** 查询客户本人提交的渠道申请和进度。 */
    @Override
    public List<Summary> requests() {
        var member = MiniMemberContext.require();
        return mapper.requests(member.getTenantId(), member.getId());
    }

    /** 列出客户可用的发票抬头。 */
    @Override
    public List<Heading> headings() {
        var member = MiniMemberContext.require();
        return mapper.headings(member.getTenantId(), member.getId());
    }

    /** 查询客户已登记证件的有效期限。 */
    @Override
    public String expiry() {
        var member = MiniMemberContext.require();
        return mapper.expiry(member.getTenantId(), member.getId());
    }

    /** 检查业务记录的客户归属，不能仅凭申请编号放行。 */
    @Override
    public boolean owns(long customer) {
        var member = MiniMemberContext.require();
        return mapper.owns(member.getTenantId(), customer, member.getId()) == 1;
    }

}
