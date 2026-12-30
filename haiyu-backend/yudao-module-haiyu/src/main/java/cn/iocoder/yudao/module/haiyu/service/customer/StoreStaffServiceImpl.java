package cn.iocoder.yudao.module.haiyu.service.customer;

import cn.iocoder.yudao.module.haiyu.framework.security.MiniMemberContext;
import cn.iocoder.yudao.framework.security.core.LoginUser;
import cn.iocoder.yudao.module.haiyu.api.customer.StoreStaffApi;
import cn.iocoder.yudao.module.haiyu.api.customer.dto.StaffBranchDTO;
import cn.iocoder.yudao.module.haiyu.api.customer.dto.StoreStaffDTO;
import cn.iocoder.yudao.module.haiyu.dal.dataobject.customer.MiniStaffDO;
import cn.iocoder.yudao.module.haiyu.dal.mysql.customer.MiniStaffMapper;
import cn.iocoder.yudao.module.system.api.permission.PermissionApi;
import cn.iocoder.yudao.module.system.api.user.AdminUserApi;
import cn.iocoder.yudao.module.system.api.user.dto.AdminUserRespDTO;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;

import java.util.ArrayList;
import java.util.List;
import java.util.Objects;
import java.util.Optional;

import static cn.iocoder.yudao.framework.common.exception.enums.GlobalErrorCodeConstants.FORBIDDEN;
import static cn.iocoder.yudao.framework.common.exception.util.ServiceExceptionUtil.exception;

/** 可见范围取当前绑定、在职状态、岗位权限、部门范围和营业门店的交集。 */
@Service
@RequiredArgsConstructor
public class StoreStaffServiceImpl implements StoreStaffApi {

    private final MiniStaffMapper mapper;
    private final AdminUserApi employees;
    private final PermissionApi permissions;

    /** 将会员绑定、在职状态和岗位授权合并为当前作业身份。 */
    @Override
    public Optional<StoreStaffDTO> current() {
        LoginUser user = MiniMemberContext.require();
        MiniStaffDO link = mapper.selectEnabled(user.getTenantId(), user.getId());
        if (link == null || activeEmployee(link.getStaffId()) == null) {
            return Optional.empty();
        }
        List<StaffBranchDTO> branches = branches(user.getTenantId(), link.getStaffId());
        if (branches.isEmpty()) {
            return Optional.empty();
        }
        boolean fleet = permissions.hasAnyPermissions(link.getStaffId(), "haiyu:operations:fleet");
        return Optional.of(new StoreStaffDTO(link.getStaffId(), Boolean.TRUE.equals(link.getIsDispatcher()),
                fleet, List.copyOf(branches)));
    }

    /** 派单候选人必须满足门店和当班条件，候选列表本身不授予接单权限。 */
    @Override
    public List<Operator> onDuty(long storeId) {
        LoginUser user = MiniMemberContext.require();
        if (!hasStore(storeId)) {
            throw exception(FORBIDDEN);
        }
        List<Operator> operators = new ArrayList<>();
        for (Long id : mapper.selectOnDuty(user.getTenantId(), storeId)) {
            AdminUserRespDTO employee = activeEmployee(id);
            if (employee != null && branches(user.getTenantId(), id).stream().anyMatch(branch -> branch.id() == storeId)) {
                operators.add(new Operator(id, employee.getNickname()));
            }
        }
        return operators;
    }

    /** 判断目标会员能否在该店办理业务。 */
    @Override
    public boolean canServe(long storeId, long memberId) {
        return current().filter(StoreStaffDTO::dispatcher)
                .filter(staff -> staff.branches().stream().anyMatch(branch -> branch.id() == storeId))
                .isPresent() && mapper.hasCustomer(MiniMemberContext.require().getTenantId(), storeId, memberId);
    }

    /** 核验客户有效证件及租赁资格。 */
    @Override
    public boolean qualified(long memberId) {
        return mapper.isQualified(MiniMemberContext.require().getTenantId(), memberId);
    }

    /** 核对员工的可见门店集合。 */
    private boolean hasStore(long storeId) {
        return current().stream().flatMap(staff -> staff.branches().stream()).anyMatch(branch -> branch.id() == storeId);
    }

    /** 过滤未绑定或已离职、停用的后台账号。 */
    private AdminUserRespDTO activeEmployee(long staff) {
        AdminUserRespDTO employee = employees.getUser(staff);
        if (employee == null || !Objects.equals(employee.getStatus(), 0)
                || !permissions.hasAnyPermissions(staff, "haiyu:operations:order")) {
            return null;
        }
        return employee;
    }

    /** 按岗位权限与部门范围筛选营业门店。 */
    private List<StaffBranchDTO> branches(long tenant, long staff) {
        var permission = permissions.getDeptDataPermission(staff);
        if (permission == null) {
            return List.of();
        }
        if (Boolean.TRUE.equals(permission.getAll())) {
            return mapper.selectBranches(tenant, null);
        }
        if (permission.getDeptIds() == null || permission.getDeptIds().isEmpty()) {
            return List.of();
        }
        return mapper.selectBranches(tenant, permission.getDeptIds());
    }

}
