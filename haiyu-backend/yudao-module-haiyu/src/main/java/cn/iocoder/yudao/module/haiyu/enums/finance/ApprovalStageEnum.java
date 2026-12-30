package cn.iocoder.yudao.module.haiyu.enums.finance;

import lombok.Getter;
import lombok.RequiredArgsConstructor;

/** 资金审批阶段与对应的后台动作权限。押金扣款还须具备专属权限。 */
@Getter
@RequiredArgsConstructor
public enum ApprovalStageEnum {

    FIRST(1, "haiyu:review:first", "haiyu:finance:deposit-first"),
    FINANCE(2, "haiyu:review:finance", "haiyu:finance:deposit-finance");

    private final int code;
    private final String permission;
    private final String depositPermission;

}
