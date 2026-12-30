package cn.iocoder.yudao.module.system.service.permission;

import cn.hutool.extra.spring.SpringUtil;
import cn.iocoder.yudao.framework.common.enums.CommonStatusEnum;
import cn.iocoder.yudao.framework.test.core.ut.BaseDbUnitTest;
import cn.iocoder.yudao.module.system.dal.dataobject.permission.RoleDO;
import cn.iocoder.yudao.module.system.dal.dataobject.permission.RoleMenuDO;
import cn.iocoder.yudao.module.system.dal.dataobject.permission.UserRoleDO;
import cn.iocoder.yudao.module.system.dal.mysql.permission.RoleMenuMapper;
import cn.iocoder.yudao.module.system.dal.mysql.permission.UserRoleMapper;
import cn.iocoder.yudao.module.system.dal.redis.RedisKeyConstants;
import cn.iocoder.yudao.module.system.service.dept.DeptService;
import cn.iocoder.yudao.module.system.service.user.AdminUserService;
import jakarta.annotation.Resource;
import org.junit.jupiter.api.Test;
import org.springframework.cache.CacheManager;
import org.springframework.cache.annotation.EnableCaching;
import org.springframework.cache.concurrent.ConcurrentMapCacheManager;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import org.springframework.context.annotation.Import;
import org.springframework.test.context.bean.override.mockito.MockitoBean;

import java.util.List;
import java.util.Set;

import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.Mockito.*;

/** 原生角色授权与缓存失效使用同一个 Spring 代理。 */
@Import({PermissionServiceImpl.class, PermissionRevocationTest.CacheConfig.class})
class PermissionRevocationTest extends BaseDbUnitTest {

    @Configuration
    @EnableCaching(proxyTargetClass = true)
    static class CacheConfig {
        @Bean
        CacheManager cacheManager() {
            return new ConcurrentMapCacheManager();
        }
    }

    @Resource
    private PermissionServiceImpl permissions;
    @Resource
    private CacheManager cacheManager;
    @Resource
    private UserRoleMapper userRoleMapper;
    @Resource
    private RoleMenuMapper roleMenuMapper;
    @MockitoBean
    private RoleService roleService;
    @MockitoBean
    private MenuService menuService;
    @MockitoBean
    private DeptService deptService;
    @MockitoBean
    private AdminUserService userService;

    @Test
    void revokeActionInvalidatesPreviouslyGrantedRole() {
        try (var spring = mockStatic(SpringUtil.class)) {
            spring.when(() -> SpringUtil.getBean(PermissionServiceImpl.class)).thenReturn(permissions);
            String action = "test:report:download";
            RoleDO role = new RoleDO().setId(100L).setStatus(CommonStatusEnum.ENABLE.getStatus());
            when(roleService.getRoleListFromCache(Set.of(100L))).thenReturn(List.of(role));
            when(menuService.getMenuIdListByPermissionFromCache(action)).thenReturn(List.of(101L));
            userRoleMapper.insert(new UserRoleDO().setUserId(99L).setRoleId(100L));
            roleMenuMapper.insert(new RoleMenuDO().setRoleId(100L).setMenuId(101L));
            assertTrue(permissions.hasAnyPermissions(99L, action));
            var cache = cacheManager.getCache(RedisKeyConstants.MENU_ROLE_ID_LIST);
            assertNotNull(cache);
            assertNotNull(cache.get(101L));
            permissions.assignRoleMenu(100L, Set.of());
            assertNull(cache.get(101L));
            assertFalse(permissions.hasAnyPermissions(99L, action));
        }
    }
}
