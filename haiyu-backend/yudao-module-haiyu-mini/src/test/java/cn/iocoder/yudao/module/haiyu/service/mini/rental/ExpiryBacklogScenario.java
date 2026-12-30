package cn.iocoder.yudao.module.haiyu.service.mini.rental;

import cn.iocoder.yudao.module.haiyu.dal.mysql.rental.RentalExpiryMapper;
import cn.iocoder.yudao.module.haiyu.service.rental.RentalBookingService;
import cn.iocoder.yudao.module.haiyu.service.rental.RentalExpiryServiceImpl;
import cn.iocoder.yudao.module.haiyu.support.MiniMapperFixture;
import org.mybatis.spring.SqlSessionTemplate;
import org.springframework.transaction.support.TransactionTemplate;

import java.util.List;
import java.util.function.BooleanSupplier;

import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.Mockito.*;

/** 使用独立领取事务注入首批失败，再由原预订事务释放真实订单。 */
record ExpiryBacklogScenario(SqlSessionTemplate session, TransactionTemplate tx, MiniScenarioMapper scenario,
                             RentalBookingService bookings, BooleanSupplier available) {

    void exercise(long id) {
        var mapper = session.getMapper(RentalExpiryMapper.class);
        var expiry = MiniMapperFixture.transactional(new RentalExpiryServiceImpl(mapper, bookings),
                RentalExpiryServiceImpl.class, tx.getTransactionManager());
        assertEquals(100, scenario.blockedOrders(id));
        var first = mapper.selectExpired(8L);
        assertEquals(100, first.size());
        assertTrue(mapper.selectExpired(9L).isEmpty());
        var broken = mock(RentalBookingService.class);
        doThrow(new IllegalStateException("模拟库存校验失败")).when(broken).expire(eq(8L), eq(1L), anyLong());
        var failing = MiniMapperFixture.transactional(new RentalExpiryServiceImpl(mapper, broken),
                RentalExpiryServiceImpl.class, tx.getTransactionManager());
        for (var row : first) {
            assertNotEquals(id, row.id());
            String token = failing.claim(8, row.id());
            assertNotNull(token);
            assertThrows(IllegalStateException.class, () -> failing.execute(8, row, token));
            failing.retry(8, row.id(), token);
        }
        verify(broken, times(100)).expire(eq(8L), eq(1L), anyLong());
        long failed = first.get(0).id();
        for (int attempt = 2; attempt <= 8; attempt++) {
            assertEquals(1, scenario.expireOrderLease(failed));
            String token = expiry.claim(8, failed);
            assertNotNull(token);
            expiry.retry(8, failed, token);
        }
        assertNull(expiry.claim(8, failed));
        var ready = mapper.selectExpired(8L);
        assertEquals(List.of(new RentalExpiryMapper.ExpiredOrder(id, 1L)), ready);
        var row = ready.get(0);
        String old = expiry.claim(8, id);
        assertNotNull(old);
        assertNull(expiry.claim(8, id));
        assertEquals(1, scenario.expireOrderLease(id));
        String current = expiry.claim(8, id);
        assertNotNull(current);
        expiry.retry(8, id, old);
        expiry.execute(8, row, old);
        assertFalse(available.getAsBoolean());
        expiry.execute(8, row, current);
        expiry.execute(8, row, current);
        assertTrue(mapper.selectExpired(8L).isEmpty());
        assertEquals(100, scenario.clearBlockedOrders());
    }


}
