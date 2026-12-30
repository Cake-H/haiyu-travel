package cn.iocoder.yudao.module.haiyu.service.customer;

import cn.iocoder.yudao.module.haiyu.framework.security.MiniMemberContext;
import cn.iocoder.yudao.module.haiyu.api.customer.CustomerCenterApi;
import cn.iocoder.yudao.module.haiyu.api.customer.StoreStaffApi;
import cn.iocoder.yudao.module.haiyu.api.customer.dto.StoreStaffDTO;
import cn.iocoder.yudao.module.haiyu.dal.mysql.customer.CustomerCenterMapper;
import cn.iocoder.yudao.module.haiyu.dal.mysql.customer.CustomerCenterMapper.Recipient;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.util.List;

import static cn.iocoder.yudao.framework.common.exception.enums.GlobalErrorCodeConstants.FORBIDDEN;
import static cn.iocoder.yudao.framework.common.exception.util.ServiceExceptionUtil.exception;
import static cn.iocoder.yudao.framework.common.exception.util.ServiceExceptionUtil.invalidParamException;

/** 会员通知、门店活动与员工待办。 */
@Service
@RequiredArgsConstructor
public class CustomerCenterServiceImpl implements CustomerCenterApi {

    private final CustomerCenterMapper mapper;
    private final StoreStaffApi staff;

    /** 查询当前收件身份可见的通知。 */
    @Override
    public List<Notice> notices(Long store) {
        return mapper.notices(recipient(store));
    }

    /** 仅更新本人或所选岗位的已读标记。 */
    @Override
    @Transactional(rollbackFor = Exception.class)
    public void read(Long store, long id) {
        Recipient owner = recipient(store);
        Notice notice = mapper.notices(owner).stream().filter(item -> item.id() == id)
                .findFirst().orElseThrow(() -> invalidParamException("消息不存在"));
        if (!notice.read() && mapper.markRead(owner, id) != 1
                && mapper.notices(owner).stream().noneMatch(row -> row.id() == id && row.read())) {
            throw invalidParamException("消息不存在");
        }
    }

    /** 列出当前门店已发布且在有效期内的活动。 */
    @Override
    public List<Campaign> campaigns(long store) {
        return mapper.campaigns(MiniMemberContext.require().getTenantId(), store);
    }

    /** 按当前员工的派单权限限定待办范围，避免把全店任务展示给普通作业员。 */
    @Override
    public List<Item> queue(long store) {
        var user = MiniMemberContext.require();
        StoreStaffDTO operator = requireStore(store);
        return mapper.queue(user.getTenantId(), store, operator.id(), operator.dispatcher());
    }

    /** 读取门店发布的问答配置，供本地知识库筛选。 */
    @Override
    public List<String> publishedFaq(long store) {
        return mapper.publishedFaq(MiniMemberContext.require().getTenantId(), store);
    }

    /** 区分顾客收件人与门店员工收件人。 */
    private Recipient recipient(Long store) {
        var user = MiniMemberContext.require();
        return new Recipient(user.getTenantId(), user.getId(), store, store == null ? null : requireStore(store).id());
    }

    /** 校验通知和活动引用的门店是否可用。 */
    private StoreStaffDTO requireStore(long store) {
        return staff.current().filter(operator -> operator.branches().stream().anyMatch(branch -> branch.id() == store))
                .orElseThrow(() -> exception(FORBIDDEN));
    }

}
