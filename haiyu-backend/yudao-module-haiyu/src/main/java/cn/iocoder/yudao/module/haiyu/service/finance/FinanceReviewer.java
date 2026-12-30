package cn.iocoder.yudao.module.haiyu.service.finance;

import java.util.Set;
import static cn.iocoder.yudao.framework.common.exception.util.ServiceExceptionUtil.exception;
import static cn.iocoder.yudao.module.haiyu.enums.ErrorCodeConstants.APPROVAL_ACCESS_REVOKED;
import cn.iocoder.yudao.framework.common.enums.CommonStatusEnum;
import cn.iocoder.yudao.module.haiyu.enums.finance.ApprovalStageEnum;
import cn.iocoder.yudao.module.system.api.permission.PermissionApi;
import cn.iocoder.yudao.module.system.api.user.AdminUserApi;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Component;

/** 在当前租户内复查审批人账号、动作权限及门店所属部门。本人范围不授权门店。 */
@Component
@RequiredArgsConstructor
public class FinanceReviewer {

    static final String REVIEW_MENU = "haiyu:review:query";

    private final AdminUserApi users;
    private final PermissionApi permissions;

    /** 当前人与历史审批人共用同一授权口径，缺少账号或数据范围即拒绝。 */
    public boolean authorized(long reviewer, Long orgId, ApprovalStageEnum stage, boolean deduction) {
        Set<String> required = deduction
                ? Set.of(REVIEW_MENU, stage.getPermission(), stage.getDepositPermission())
                : Set.of(REVIEW_MENU, stage.getPermission());
        if (!permissions.areTenantPermissionsEnabled(required)) {
            return false;
        }
        var user = users.getUser(reviewer);
        if (user == null || !Long.valueOf(reviewer).equals(user.getId()) || !CommonStatusEnum.isEnable(user.getStatus())
                || !permissions.hasAnyPermissions(reviewer, stage.getPermission())
                || (deduction && !permissions.hasAnyPermissions(reviewer, stage.getDepositPermission()))) {
            return false;
        }
        var scope = permissions.getDeptDataPermission(reviewer);
        return scope != null && (Boolean.TRUE.equals(scope.getAll())
                || (orgId != null && scope.getDeptIds() != null && scope.getDeptIds().contains(orgId)));
    }

    /** 非投票入口按各自动作复查套餐，不以角色或超管身份代替租户能力。 */
    public void requireDepositAction(long staff, String action) {
        if (!permissions.areTenantPermissionsEnabled(Set.of(REVIEW_MENU, action))
                || !permissions.hasAnyPermissions(staff, action)) {
            throw exception(APPROVAL_ACCESS_REVOKED);
        }
    }

}
