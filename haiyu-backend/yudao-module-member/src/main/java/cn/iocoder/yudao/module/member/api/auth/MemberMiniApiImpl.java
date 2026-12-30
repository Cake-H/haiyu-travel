package cn.iocoder.yudao.module.member.api.auth;

import cn.iocoder.yudao.framework.common.enums.UserTypeEnum;
import cn.iocoder.yudao.framework.common.util.object.BeanUtils;
import cn.iocoder.yudao.framework.security.core.util.SecurityFrameworkUtils;
import cn.iocoder.yudao.framework.tenant.core.context.TenantContextHolder;
import cn.iocoder.yudao.module.member.api.auth.dto.MemberMiniSessionRespDTO;
import cn.iocoder.yudao.module.member.controller.app.user.vo.AppMemberUserUpdateMobileByWeixinReqVO;
import cn.iocoder.yudao.module.member.service.auth.MemberAuthService;
import cn.iocoder.yudao.module.member.service.user.MemberUserService;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;
import org.springframework.validation.annotation.Validated;

import static cn.iocoder.yudao.framework.common.exception.enums.GlobalErrorCodeConstants.FORBIDDEN;
import static cn.iocoder.yudao.framework.common.exception.util.ServiceExceptionUtil.exception;

/** 复用会员登录和微信换绑逻辑，外部模块不依赖会员控制器的 VO。 */
@Service
@Validated
@RequiredArgsConstructor
public class MemberMiniApiImpl implements MemberMiniApi {

    private final MemberAuthService authService;
    private final MemberUserService userService;

    @Override
    public MemberMiniSessionRespDTO loginBoundMini(String code) {
        requireTenant();
        return BeanUtils.toBean(authService.loginBoundMini(code), MemberMiniSessionRespDTO.class);
    }

    @Override
    public void updateOwnMobile(String code) {
        Long tenant = requireTenant();
        var user = SecurityFrameworkUtils.getLoginUser();
        if (user == null || user.getVisitTenantId() != null || !tenant.equals(user.getTenantId())
                || !UserTypeEnum.MEMBER.getValue().equals(user.getUserType())) {
            throw exception(FORBIDDEN);
        }
        var request = new AppMemberUserUpdateMobileByWeixinReqVO();
        request.setCode(code);
        userService.updateUserMobileByWeixin(user.getId(), request);
    }

    private Long requireTenant() {
        Long tenant = TenantContextHolder.getTenantId();
        if (tenant == null || TenantContextHolder.isIgnore()) {
            throw exception(FORBIDDEN);
        }
        return tenant;
    }

}
