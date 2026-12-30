package cn.iocoder.yudao.module.haiyu.enums.rental;

import lombok.Getter;
import lombok.RequiredArgsConstructor;

import static cn.iocoder.yudao.framework.common.exception.util.ServiceExceptionUtil.invalidParamException;

/** 对外动作名称与 rent_order_change.change_type 保持兼容。 */
@Getter
@RequiredArgsConstructor
public enum RentalChangeTypeEnum {

    DATES(1), ADDRESS(2), EXTEND(3), SWAP(4), EARLY(5), CANCEL(6);

    private final int code;

    public static RentalChangeTypeEnum fromAction(String action) {
        for (var type : values()) {
            if (type.name().equals(action)) {
                return type;
            }
        }
        throw invalidParamException("变更类型不支持");
    }

    public static RentalChangeTypeEnum fromCode(int code) {
        for (var type : values()) {
            if (type.code == code) {
                return type;
            }
        }
        throw invalidParamException("请核对变更类型");
    }

    public boolean requiresRental() {
        return this == EXTEND || this == EARLY;
    }
}
