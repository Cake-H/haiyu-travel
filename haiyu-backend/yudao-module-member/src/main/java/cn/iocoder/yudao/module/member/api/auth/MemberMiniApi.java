package cn.iocoder.yudao.module.member.api.auth;

import cn.iocoder.yudao.module.member.api.auth.dto.MemberMiniSessionRespDTO;
import jakarta.validation.constraints.NotBlank;

public interface MemberMiniApi {

    MemberMiniSessionRespDTO loginBoundMini(@NotBlank String code);

    void updateOwnMobile(@NotBlank String code);

}
