package cn.iocoder.yudao.module.haiyu.service.mini.customer;

import cn.iocoder.yudao.framework.common.exception.ServiceException;
import cn.iocoder.yudao.framework.security.core.LoginUser;
import cn.iocoder.yudao.framework.tenant.core.context.TenantContextHolder;
import cn.iocoder.yudao.module.haiyu.api.fulfillment.DeliveryFeeApi;
import cn.iocoder.yudao.module.haiyu.service.customer.CustomerAccessServiceImpl;
import cn.iocoder.yudao.module.haiyu.service.fulfillment.DeliveryFeeServiceImpl;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.Test;
import org.springframework.security.authentication.UsernamePasswordAuthenticationToken;
import org.springframework.security.core.context.SecurityContextHolder;

import java.math.BigDecimal;
import java.util.Base64;
import java.util.List;

import static org.junit.jupiter.api.Assertions.*;

class MiniRentalTest {
    @AfterEach
    void clear() {
        TenantContextHolder.clear();
        SecurityContextHolder.clearContext();
    }

    @Test
    void rejectCrossTenantOrAdminIdentityBeforeDataAccess() {
        var service = new CustomerAccessServiceImpl(null, null, null);
        var user = new LoginUser();
        user.setTenantId(8L);
        user.setUserType(1);
        SecurityContextHolder.getContext().setAuthentication(
                new UsernamePasswordAuthenticationToken(user, null, List.of()));
        TenantContextHolder.setTenantId(9L);
        assertThrows(ServiceException.class, service::account);
        TenantContextHolder.setTenantId(8L);
        user.setUserType(2);
        assertThrows(ServiceException.class, service::account);
    }

    @Test
    void encryptedAddressCannotBeReusedByAnotherTenantOrQuote() {
        var service = new DeliveryFeeServiceImpl(null, Base64.getEncoder().encodeToString(new byte[32]));
        var point = new DeliveryFeeApi.Destination("测试地址", BigDecimal.ONE, BigDecimal.TEN);
        byte[] data = service.seal(1, 2, point);
        assertEquals(point, service.open(1, 2, data));
        assertThrows(IllegalStateException.class, () -> service.open(2, 2, data));
        assertThrows(IllegalStateException.class, () -> service.open(1, 3, data));
    }
}
