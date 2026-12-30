package cn.iocoder.yudao.module.system.api.permission;

import cn.iocoder.yudao.framework.common.biz.system.permission.PermissionCommonApi;

import java.util.Collection;
import java.util.Set;

/**
 * 权限 API 接口
 *
 * @author 芋道源码
 */
public interface PermissionApi extends PermissionCommonApi {

    /**
     * 获得拥有多个角色的用户编号集合
     *
     * @param roleIds 角色编号集合
     * @return 用户编号集合
     */
    Set<Long> getUserRoleIdListByRoleIds(Collection<Long> roleIds);

    /**
     * 获得用户拥有的、开启状态的角色标识集合
     *
     * @param userId 用户编号
     * @return 角色标识集合
     */
    Set<String> getEnabledUserRoleCodeList(Long userId);

    /**
     * 核对当前租户套餐中的唯一启用动作，不含超管角色兜底。
     *
     * @param permissions 权限标识集合
     * @return 全部动作有效且属于当前套餐
     */
    boolean areTenantPermissionsEnabled(Set<String> permissions);

    /** 校验当前租户及套餐是否包含全部已解析菜单，租户未启用时拒绝。 */
    boolean areTenantMenusEnabled(Set<Long> menuIds);

}
