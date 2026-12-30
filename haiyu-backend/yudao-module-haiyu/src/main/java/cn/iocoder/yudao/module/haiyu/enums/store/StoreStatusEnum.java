package cn.iocoder.yudao.module.haiyu.enums.store;

import lombok.AllArgsConstructor;
import lombok.Getter;

/** 营业状态。已合并门店只保留历史引用。 */
@Getter
@AllArgsConstructor
public enum StoreStatusEnum {
    OPEN(1, "营业中"),
    DISABLED(2, "已停用"),
    MERGED(3, "已合并");

    private final Integer status;
    private final String name;
}
