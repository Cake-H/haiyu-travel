package cn.iocoder.yudao.module.haiyu.service.store;

import cn.iocoder.yudao.framework.common.biz.system.permission.dto.DeptDataPermissionRespDTO;
import cn.iocoder.yudao.framework.common.enums.UserTypeEnum;
import cn.iocoder.yudao.framework.common.exception.ServiceException;
import cn.iocoder.yudao.framework.security.core.LoginUser;
import cn.iocoder.yudao.framework.tenant.core.context.TenantContextHolder;
import cn.iocoder.yudao.framework.test.core.ut.BaseMockitoUnitTest;
import cn.iocoder.yudao.module.haiyu.controller.admin.store.vo.StoreSaveReqVO;
import cn.iocoder.yudao.module.haiyu.dal.dataobject.store.StoreDO;
import cn.iocoder.yudao.module.haiyu.dal.mysql.store.StoreMapper;
import cn.iocoder.yudao.module.system.api.dept.DeptApi;
import cn.iocoder.yudao.module.system.api.permission.PermissionApi;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.springframework.security.authentication.UsernamePasswordAuthenticationToken;
import org.springframework.security.core.context.SecurityContextHolder;

import java.util.List;
import java.util.Set;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.doAnswer;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.verifyNoInteractions;
import static org.mockito.Mockito.when;

class StoreServiceTest extends BaseMockitoUnitTest {

    @Mock
    private StoreMapper storeMapper;
    @Mock
    private DeptApi deptApi;
    @Mock
    private PermissionApi permissionApi;
    @InjectMocks
    private StoreServiceImpl storeService;

    @BeforeEach
    void setTenant() {
        LoginUser user = new LoginUser();
        user.setId(1L);
        user.setTenantId(10L);
        user.setUserType(UserTypeEnum.ADMIN.getValue());
        SecurityContextHolder.getContext().setAuthentication(
                new UsernamePasswordAuthenticationToken(user, null, List.of()));
        TenantContextHolder.setTenantId(10L);
    }

    @AfterEach
    void clearTenant() {
        TenantContextHolder.clear();
        SecurityContextHolder.clearContext();
    }

    @Test
    void rejectCrossTenantVisitBeforeDataAccess() {
        TenantContextHolder.setTenantId(11L);
        assertEquals(403, assertThrows(ServiceException.class, () -> storeService.getStore(1L)).getCode());
        verifyNoInteractions(storeMapper, permissionApi, deptApi);
    }

    @Test
    void rejectReassignmentToUnauthorizedDepartment() {
        allowDepartment(20L);
        StoreDO store = new StoreDO();
        store.setOrgId(20L);
        store.setStatus(1);
        when(storeMapper.selectStoreForUpdate(10L, Set.of(20L), 3L)).thenReturn(store);

        assertEquals(403, assertThrows(ServiceException.class, () -> storeService.updateStore(3L, form(30L))).getCode());
        verifyNoInteractions(deptApi);
        verify(storeMapper, never()).updateStore(any(StoreDO.class), eq(20L));
    }

    @Test
    void createUsesAuthenticatedTenantAndNormalizesStoreCode() {
        allowDepartment(20L);
        doAnswer(invocation -> {
            StoreDO store = invocation.getArgument(0);
            assertEquals(10L, store.getTenantId());
            assertEquals("HY-01", store.getStoreCode());
            store.setId(15L);
            return 1;
        }).when(storeMapper).insert(any(StoreDO.class));

        assertEquals(15L, storeService.createStore(form(20L)));
        verify(deptApi).validateDeptList(Set.of(20L));
    }

    @Test
    void workspaceUsesDepartmentScope() {
        allowDepartment(42L);
        storeService.getWorkspaceStores();
        verify(storeMapper).selectWorkspaceStores(10L, Set.of(42L));
    }

    @Test
    void workspaceRejectsForeignTenant() {
        TenantContextHolder.setTenantId(20L);
        assertEquals(403, assertThrows(ServiceException.class, storeService::getWorkspaceStores).getCode());
        verifyNoInteractions(storeMapper);
    }

    @Test
    void rejectIgnoredContextAndTenantVisitBeforePermissionLookup() {
        TenantContextHolder.setIgnore(true);
        assertThrows(ServiceException.class, storeService::getWorkspaceStores);
        TenantContextHolder.setIgnore(false);
        LoginUser user = (LoginUser) SecurityContextHolder.getContext().getAuthentication().getPrincipal();
        user.setVisitTenantId(10L);
        assertThrows(ServiceException.class, () -> storeService.getStore(1L));
        user.setVisitTenantId(null);
        user.setUserType(UserTypeEnum.MEMBER.getValue());
        assertThrows(ServiceException.class, () -> storeService.getStore(1L));
        verifyNoInteractions(storeMapper, permissionApi);
    }

    @Test
    void mergedOrConcurrentlyChangedStoreCannotBeUpdated() {
        allowDepartment(20L);
        StoreDO store = new StoreDO();
        store.setOrgId(20L);
        store.setStatus(3);
        when(storeMapper.selectStoreForUpdate(10L, Set.of(20L), 3L)).thenReturn(store);
        assertThrows(ServiceException.class, () -> storeService.updateStore(3L, form(20L)));
        verify(storeMapper, never()).updateStore(any(StoreDO.class), eq(20L));
        store.setStatus(1);
        assertThrows(ServiceException.class, () -> storeService.updateStore(3L, form(20L)));
        verify(storeMapper).updateStore(any(StoreDO.class), eq(20L));
    }

    private void allowDepartment(Long deptId) {
        DeptDataPermissionRespDTO permission = new DeptDataPermissionRespDTO();
        permission.setDeptIds(Set.of(deptId));
        when(permissionApi.getDeptDataPermission(1L)).thenReturn(permission);
    }

    private StoreSaveReqVO form(Long orgId) {
        StoreSaveReqVO form = new StoreSaveReqVO();
        form.setOrgId(orgId);
        form.setStoreCode("hy-01");
        form.setTimeZone("Asia/Shanghai");
        return form;
    }

}
