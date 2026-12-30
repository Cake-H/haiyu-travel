package cn.iocoder.yudao.module.haiyu.service.finance;

import cn.iocoder.yudao.framework.common.enums.UserTypeEnum;
import cn.iocoder.yudao.framework.security.core.util.SecurityFrameworkUtils;
import cn.iocoder.yudao.framework.tenant.core.context.TenantContextHolder;

import static cn.iocoder.yudao.framework.common.exception.enums.GlobalErrorCodeConstants.FORBIDDEN;
import static cn.iocoder.yudao.framework.common.exception.util.ServiceExceptionUtil.exception;

/** 财务操作只承认本租户后台身份，门店范围与动作权限由各入口另验。 */
record FinanceOperator(long tenant, long id) {

    /** 代访、会员身份及无上下文调用均不能审批。 */
    static FinanceOperator current() {
        var user = SecurityFrameworkUtils.getLoginUser();
        Long tenant = TenantContextHolder.getTenantId();
        if (tenant == null || TenantContextHolder.isIgnore() || user == null || user.getId() == null
                || !tenant.equals(user.getTenantId()) || user.getVisitTenantId() != null
                || !UserTypeEnum.ADMIN.getValue().equals(user.getUserType())) {
            throw exception(FORBIDDEN);
        }
        return new FinanceOperator(tenant, user.getId());
    }
}
