package cn.iocoder.yudao.module.haiyu.service.provider;

import cn.iocoder.yudao.framework.common.enums.UserTypeEnum;
import cn.iocoder.yudao.framework.common.exception.ServiceException;
import cn.iocoder.yudao.framework.security.core.LoginUser;
import cn.iocoder.yudao.framework.tenant.core.context.TenantContextHolder;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.Test;
import cn.iocoder.yudao.module.haiyu.dal.mysql.integration.ProviderAccountMapper;
import org.springframework.mock.env.MockEnvironment;
import org.springframework.security.authentication.UsernamePasswordAuthenticationToken;
import org.springframework.security.core.context.SecurityContextHolder;

import java.util.List;

import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.Mockito.*;

class ProviderAccountServiceTest {
    @AfterEach
    void clear() {
        TenantContextHolder.clear();
        SecurityContextHolder.clearContext();
    }

    @Test
    void rejectsTenantMismatchBeforeReadingProviderOrSecret() {
        LoginUser user = new LoginUser();
        user.setId(5L);
        user.setTenantId(12L);
        user.setUserType(UserTypeEnum.ADMIN.getValue());
        SecurityContextHolder.getContext().setAuthentication(new UsernamePasswordAuthenticationToken(user, null, List.of()));
        TenantContextHolder.setTenantId(13L);
        ProviderAccountMapper accounts = mock(ProviderAccountMapper.class);
        ProviderConnectionCheck check = mock(ProviderConnectionCheck.class);
        ProviderAccountService service = new ProviderAccountServiceImpl(accounts, null, check, mock(ProviderVault.class));
        assertEquals(403, assertThrows(ServiceException.class, () -> service.verifyConnection(1)).getCode());
        verifyNoInteractions(accounts, check);
    }

    @Test
    void anotherTenantCredentialCannotSatisfyConnectionCheck() {
        MockEnvironment env = new MockEnvironment().withProperty("HAIYU_T11_P7_API_KEY", "test-value");
        ProviderConnectionCheck check = new ProviderConnectionCheck(env);
        assertEquals(1_091_002_005, assertThrows(ServiceException.class,
                () -> check.verify(ProviderAccountService.Provider.OPENAI, 12, 7, null)).getCode());
    }
}
