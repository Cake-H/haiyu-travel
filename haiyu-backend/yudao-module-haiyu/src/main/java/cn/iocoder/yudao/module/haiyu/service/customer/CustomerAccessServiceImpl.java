package cn.iocoder.yudao.module.haiyu.service.customer;

import cn.iocoder.yudao.framework.tenant.core.context.TenantContextHolder;
import cn.iocoder.yudao.module.haiyu.api.customer.CustomerAccessApi;
import cn.iocoder.yudao.module.haiyu.api.customer.StoreStaffApi;
import cn.iocoder.yudao.module.haiyu.framework.security.MiniMemberContext;
import cn.iocoder.yudao.module.member.api.auth.MemberMiniApi;
import cn.iocoder.yudao.module.member.api.user.MemberUserApi;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;

import java.util.List;
import java.util.Objects;

import static cn.iocoder.yudao.framework.common.exception.enums.GlobalErrorCodeConstants.FORBIDDEN;
import static cn.iocoder.yudao.framework.common.exception.util.ServiceExceptionUtil.exception;

/** 移动作业授权取会员绑定、在职状态、功能权限和门店部门范围的交集。 */
@Service
@RequiredArgsConstructor
public class CustomerAccessServiceImpl implements CustomerAccessApi {

    private final MemberUserApi members;
    private final MemberMiniApi sessions;
    private final StoreStaffApi staffApi;

    /** 仅列出本店当班且仍拥有移动作业权限的员工。派单时再次检查。 */
    @Override
    public List<Operator> onDuty(long storeId) {
        account();
        return staffApi.onDuty(storeId).stream().map(item -> new Operator(item.id(), item.name())).toList();
    }

    /** 从登录上下文解析当前企业会员并拒绝停用账号。 */
    @Override
    public Account account() {
        var user = MiniMemberContext.require();
        Long tenant = user.getTenantId();
        var member = members.getUser(user.getId());
        if (member == null || !Objects.equals(0, member.getStatus())) {
            throw exception(FORBIDDEN);
        }
        String phone = member.getMobile();
        return new Account(tenant, user.getId(), member.getNickname(),
                phone != null && phone.matches("[0-9]{11}") ? phone.substring(0, 3) + "****" + phone.substring(7) : "");
    }

    /** 按当前绑定和岗位组装个人页可见入口。 */
    @Override
    public Profile profile() {
        Account account = account();
        Staff staff = resolve();
        return new Profile(account.nickname(), account.mobile(), qualified(account),
                staff == null ? List.of() : staff.branches(), staff != null && staff.fleet(), staff != null && staff.dispatcher());
    }

    /** 读取指定会员已绑定的有效手机号。 */
    @Override
    public String phone(long memberId) {
        var member = members.getUser(memberId);
        if (member == null || !Objects.equals(member.getStatus(), 0) || member.getMobile() == null
                || !member.getMobile().matches("[0-9]{11}")) {
            throw exception(FORBIDDEN);
        }
        return member.getMobile();
    }

    /** 使用微信授权结果更新绑定手机号。 */
    @Override
    public void changePhone(String code) {
        sessions.updateOwnMobile(code);
    }

    /** 只允许本店调度员按手机号查询可服务的客户。 */
    @Override
    public Account customer(long store, String phone) {
        // 代客查询要求当前门店的调度权限，手机号不能作为访问授权。
        if (!requireStaff(store).dispatcher() || phone == null || !phone.matches("[0-9]{11}")) {
            throw exception(FORBIDDEN);
        }
        var member = members.getUserByMobile(phone);
        if (member == null || !Objects.equals(member.getStatus(), 0) || !staffApi.canServe(store, member.getId())) {
            throw exception(FORBIDDEN);
        }
        return new Account(account().tenant(), member.getId(), member.getNickname(),
                phone.substring(0, 3) + "****" + phone.substring(7));
    }

    /** 禁止跨企业使用其他客户的资质。 */
    @Override
    public boolean qualified(Account customer) {
        if (!Objects.equals(TenantContextHolder.getTenantId(), customer.tenant())) {
            throw exception(FORBIDDEN);
        }
        return staffApi.qualified(customer.member());
    }

    /** 每次作业都按当前门店重新核验员工身份，不能依赖个人页入口的显示状态。 */
    @Override
    public Staff requireStaff(long storeId) {
        account();
        Staff staff = resolve();
        if (staff == null || staff.branches().stream().noneMatch(branch -> branch.id() == storeId)) {
            throw exception(FORBIDDEN);
        }
        return staff;
    }

    /** 将员工绑定、岗位和营业门店整合为作业身份。 */
    private Staff resolve() {
        return staffApi.current().map(staff -> new Staff(staff.id(), staff.dispatcher(), staff.fleet(),
                staff.branches().stream().map(branch -> new Branch(branch.id(), branch.name(), branch.department()))
                        .toList())).orElse(null);
    }

}
