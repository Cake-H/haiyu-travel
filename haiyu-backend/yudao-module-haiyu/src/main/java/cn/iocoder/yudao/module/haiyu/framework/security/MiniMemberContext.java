package cn.iocoder.yudao.module.haiyu.framework.security;

import cn.iocoder.yudao.framework.common.enums.UserTypeEnum;
import cn.iocoder.yudao.framework.security.core.LoginUser;
import cn.iocoder.yudao.framework.security.core.util.SecurityFrameworkUtils;
import cn.iocoder.yudao.framework.tenant.core.context.TenantContextHolder;
import static cn.iocoder.yudao.framework.common.exception.enums.GlobalErrorCodeConstants.FORBIDDEN;
import static cn.iocoder.yudao.framework.common.exception.util.ServiceExceptionUtil.exception;

/** 读取框架已经认证的会员，不接受来自请求的身份或代访租户。 */
public final class MiniMemberContext {

    private MiniMemberContext() {
    }

    public static LoginUser require() {
        LoginUser user = SecurityFrameworkUtils.getLoginUser();
        Long tenant = TenantContextHolder.getTenantId();
        if (tenant == null || TenantContextHolder.isIgnore() || user == null || user.getId() == null
                || user.getVisitTenantId() != null
                || !tenant.equals(user.getTenantId()) || !UserTypeEnum.MEMBER.getValue().equals(user.getUserType())) {
            throw exception(FORBIDDEN);
        }
        return user;
    }

}
