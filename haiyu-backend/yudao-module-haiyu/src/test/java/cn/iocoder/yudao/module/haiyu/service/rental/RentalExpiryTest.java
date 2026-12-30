package cn.iocoder.yudao.module.haiyu.service.rental;

import cn.iocoder.yudao.framework.tenant.core.context.TenantContextHolder;
import cn.iocoder.yudao.framework.tenant.core.service.TenantFrameworkService;
import cn.iocoder.yudao.module.haiyu.dal.mysql.rental.RentalExpiryMapper;
import org.junit.jupiter.api.Test;

import java.util.List;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.mockito.Mockito.doThrow;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

class RentalExpiryTest {

    @Test
    void failedTenantAndFailedOrderDoNotBlockTheNextOrder() {
        TenantFrameworkService tenants = mock(TenantFrameworkService.class);
        RentalExpiryMapper mapper = mock(RentalExpiryMapper.class);
        RentalExpiryService expiry = mock(RentalExpiryService.class);
        when(tenants.getTenantIdList()).thenReturn(List.of(10L, 20L));
        when(mapper.selectExpired(10L)).thenThrow(new IllegalStateException());
        when(mapper.selectExpired(20L)).thenAnswer(invocation -> {
            assertEquals(20L, TenantContextHolder.getTenantId());
            return List.of(new RentalExpiryMapper.ExpiredOrder(1L, 3L), new RentalExpiryMapper.ExpiredOrder(2L, 4L));
        });
        when(expiry.claim(20L, 1L)).thenReturn("a");
        when(expiry.claim(20L, 2L)).thenReturn("b");
        doThrow(new IllegalStateException()).when(expiry).execute(20L, new RentalExpiryMapper.ExpiredOrder(1L, 3L), "a");
        TenantContextHolder.setTenantId(99L);
        try {
            new RentalExpiry(tenants, mapper, expiry).releaseExpiredBookings();
            verify(mapper).selectExpired(10L);
            verify(expiry).retry(20L, 1L, "a");
            verify(expiry).execute(20L, new RentalExpiryMapper.ExpiredOrder(2L, 4L), "b");
            assertEquals(99L, TenantContextHolder.getTenantId());
        } finally {
            TenantContextHolder.clear();
        }
    }
}
