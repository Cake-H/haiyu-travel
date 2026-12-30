package cn.iocoder.yudao.module.haiyu.controller.admin.finance;

import cn.iocoder.yudao.framework.common.biz.system.permission.PermissionCommonApi;
import cn.iocoder.yudao.framework.common.biz.system.permission.dto.DeptDataPermissionRespDTO;
import cn.iocoder.yudao.framework.common.enums.CommonStatusEnum;
import cn.iocoder.yudao.framework.common.enums.UserTypeEnum;
import cn.iocoder.yudao.framework.security.core.LoginUser;
import cn.iocoder.yudao.framework.security.core.service.SecurityFrameworkService;
import cn.iocoder.yudao.framework.security.core.service.SecurityFrameworkServiceImpl;
import cn.iocoder.yudao.module.haiyu.api.finance.RefundApprovalApi;
import cn.iocoder.yudao.module.haiyu.controller.admin.finance.vo.ReconciliationReviewReqVO;
import cn.iocoder.yudao.module.haiyu.controller.admin.finance.vo.RefundReviewReqVO;
import cn.iocoder.yudao.module.haiyu.enums.finance.ApprovalStageEnum;
import cn.iocoder.yudao.module.haiyu.service.finance.FinanceReviewer;
import cn.iocoder.yudao.module.haiyu.service.finance.ReconciliationService;
import cn.iocoder.yudao.module.system.api.permission.PermissionApi;
import cn.iocoder.yudao.module.system.api.user.AdminUserApi;
import cn.iocoder.yudao.module.system.api.user.dto.AdminUserRespDTO;
import jakarta.annotation.Resource;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import org.springframework.security.access.AccessDeniedException;
import org.springframework.security.authentication.UsernamePasswordAuthenticationToken;
import org.springframework.security.config.annotation.method.configuration.EnableMethodSecurity;
import org.springframework.security.core.context.SecurityContextHolder;
import org.springframework.test.context.junit.jupiter.SpringJUnitConfig;

import java.util.List;
import java.util.Set;

import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.Mockito.*;

@SpringJUnitConfig(FinancePermissionTest.Config.class)
class FinancePermissionTest {

    @Resource
    private RentalRefundController refunds;
    @Resource
    private ReconciliationController reconciliation;
    @Resource
    private PermissionCommonApi permissions;
    @Resource
    private RefundApprovalApi approvals;
    @Resource
    private ReconciliationService service;

    @BeforeEach
    void login() {
        reset(permissions, approvals, service);
        var user = new LoginUser().setId(12L).setTenantId(8L).setUserType(UserTypeEnum.ADMIN.getValue());
        SecurityContextHolder.getContext().setAuthentication(
                new UsernamePasswordAuthenticationToken(user, null, List.of()));
    }

    @AfterEach
    void logout() {
        SecurityContextHolder.clearContext();
    }

    @Test
    void revokeFinancePermissionBeforeSecondRequest() {
        when(permissions.hasAnyPermissions(12L, "haiyu:review:finance")).thenReturn(true, false);
        var request = new RefundReviewReqVO(1, 3, "原单一致", 0);
        assertTrue(refunds.finance(request).getData());
        assertThrows(AccessDeniedException.class, () -> refunds.finance(request));
        assertThrows(AccessDeniedException.class, () -> refunds.first(request));
        assertThrows(AccessDeniedException.class, () -> refunds.inspect(request));
        verify(approvals).approve(1, 3, ApprovalStageEnum.FINANCE, "原单一致");
        verifyNoMoreInteractions(approvals);
    }

    @Test
    void reportingPermissionAloneCannotResolveDifferences() {
        when(permissions.hasAnyPermissions(12L, "haiyu:report:payment")).thenReturn(true);
        when(permissions.hasAnyPermissions(12L, "pay:order:query")).thenReturn(true);
        when(permissions.hasAnyPermissions(12L, "pay:refund:query")).thenReturn(true);
        var request = new ReconciliationReviewReqVO(7, "复核回单");
        assertThrows(AccessDeniedException.class, () -> reconciliation.resolve(request));
        verifyNoInteractions(service);
        when(permissions.hasAnyPermissions(12L, "haiyu:finance:resolve")).thenReturn(true);
        assertTrue(reconciliation.resolve(request).getData());
        verify(service).resolve(7, "复核回单");
    }

    @Test
    void reviewerMustRemainEnabledAuthorizedAndInScope() {
        var users = mock(AdminUserApi.class);
        var actions = mock(PermissionApi.class);
        var reviewers = new FinanceReviewer(users, actions);
        var stage = ApprovalStageEnum.FIRST;
        var user = new AdminUserRespDTO();
        user.setId(12L);
        user.setStatus(CommonStatusEnum.ENABLE.getStatus());
        when(users.getUser(12L)).thenReturn(user);
        when(actions.hasAnyPermissions(12L, stage.getPermission())).thenReturn(true);
        assertFalse(reviewers.authorized(12, 7L, stage, false));
        var scope = new DeptDataPermissionRespDTO();
        scope.setSelf(true);
        when(actions.getDeptDataPermission(12L)).thenReturn(scope);
        assertFalse(reviewers.authorized(12, 7L, stage, false));
        scope.setDeptIds(Set.of(7L));
        assertFalse(reviewers.authorized(12, 7L, stage, false));
        when(actions.areTenantPermissionsEnabled(Set.of("haiyu:review:query", stage.getPermission()))).thenReturn(true);
        assertTrue(reviewers.authorized(12, 7L, stage, false));
        assertFalse(reviewers.authorized(12, 8L, stage, false));
        assertFalse(reviewers.authorized(12, 7L, stage, true));
        when(actions.hasAnyPermissions(12L, stage.getDepositPermission())).thenReturn(true);
        assertFalse(reviewers.authorized(12, 7L, stage, true));
        when(actions.areTenantPermissionsEnabled(Set.of("haiyu:review:query", stage.getPermission(),
                stage.getDepositPermission()))).thenReturn(true);
        assertTrue(reviewers.authorized(12, 7L, stage, true));
        user.setStatus(CommonStatusEnum.DISABLE.getStatus());
        assertFalse(reviewers.authorized(12, 7L, stage, true));
        user.setStatus(CommonStatusEnum.ENABLE.getStatus());
        when(actions.hasAnyPermissions(12L, stage.getPermission())).thenReturn(false);
        assertFalse(reviewers.authorized(12, 7L, stage, true));
    }

    @Configuration
    @EnableMethodSecurity
    static class Config {

        @Bean
        PermissionCommonApi permissionCommonApi() {
            return mock(PermissionCommonApi.class);
        }

        @Bean("ss")
        SecurityFrameworkService securityFrameworkService(PermissionCommonApi api) {
            return new SecurityFrameworkServiceImpl(api);
        }

        @Bean
        RefundApprovalApi approvals() {
            return mock(RefundApprovalApi.class);
        }

        @Bean
        ReconciliationService service() {
            return mock(ReconciliationService.class);
        }

        @Bean
        RentalRefundController refundController(RefundApprovalApi approvals) {
            return new RentalRefundController(approvals, null, null);
        }

        @Bean
        ReconciliationController reconciliationController(ReconciliationService service) {
            return new ReconciliationController(service);
        }
    }

    @Test
    void revokedPackageBlocksBothStagesEvenWithFullRoleAndDepartmentScope() {
        var users = mock(AdminUserApi.class);
        var actions = mock(PermissionApi.class);
        var reviewer = new FinanceReviewer(users, actions);
        var user = new AdminUserRespDTO();
        user.setId(12L);
        user.setStatus(CommonStatusEnum.ENABLE.getStatus());
        when(users.getUser(12L)).thenReturn(user);
        when(actions.getDeptDataPermission(12L)).thenReturn(new DeptDataPermissionRespDTO().setAll(true));
        for (ApprovalStageEnum stage : ApprovalStageEnum.values()) {
            when(actions.hasAnyPermissions(12L, stage.getPermission())).thenReturn(true);
            when(actions.hasAnyPermissions(12L, stage.getDepositPermission())).thenReturn(true);
            var regular = Set.of("haiyu:review:query", stage.getPermission());
            var deposit = Set.of("haiyu:review:query", stage.getPermission(), stage.getDepositPermission());
            when(actions.areTenantPermissionsEnabled(regular)).thenReturn(true, false);
            when(actions.areTenantPermissionsEnabled(deposit)).thenReturn(true, false);
            assertTrue(reviewer.authorized(12, 7L, stage, false));
            assertFalse(reviewer.authorized(12, 7L, stage, false));
            assertTrue(reviewer.authorized(12, 7L, stage, true));
            assertFalse(reviewer.authorized(12, 7L, stage, true));
        }
    }

}
