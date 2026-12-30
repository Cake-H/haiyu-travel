package cn.iocoder.yudao.module.member.api.auth.dto;

import lombok.Getter;
import lombok.Setter;

import java.time.LocalDateTime;

/** 会话凭据不能出现在对象日志中。 */
@Getter
@Setter
public class MemberMiniSessionRespDTO {

    private Long userId;
    private String accessToken;
    private String refreshToken;
    private LocalDateTime expiresTime;
    private String openid;

}
