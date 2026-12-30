package cn.iocoder.yudao.module.haiyu.service.rental;

import cn.iocoder.yudao.module.haiyu.dal.mysql.rental.FleetOperationMapper;
import cn.iocoder.yudao.module.haiyu.dal.mysql.rental.RentalPriceMapper;
import cn.iocoder.yudao.module.haiyu.dal.dataobject.store.StoreDO;
import cn.iocoder.yudao.framework.common.exception.ServiceException;
import cn.iocoder.yudao.module.haiyu.api.rental.dto.RentalForms.*;
import cn.iocoder.yudao.module.haiyu.dal.mysql.rental.RentalPriceMapper.Rate;
import cn.iocoder.yudao.module.haiyu.enums.rental.RentalOrderStatusEnum;
import cn.iocoder.yudao.module.promotion.enums.common.PromotionDiscountTypeEnum;
import org.junit.jupiter.api.Test;

import java.time.LocalDateTime;
import java.time.ZoneId;
import java.util.List;

import static org.junit.jupiter.api.Assertions.*;

import static org.mockito.Mockito.*;

class RentalPricingTest {
    private static final LocalDateTime START = LocalDateTime.of(2027, 1, 1, 10, 0);

    @Test
    void chargeInStartedDaysButReserveEachCalendarDay() {
        assertEquals(1, RentalPricing.billedDays(START, START.plusDays(1)));
        assertEquals(2, RentalPricing.occupied(START, START.plusDays(1)).size());
        assertEquals(2, RentalPricing.billedDays(START, START.plusDays(1).plusSeconds(1)));
        assertThrows(ServiceException.class, () -> RentalPricing.billedDays(START, START));
    }

    @Test
    void midnightReturnDoesNotOccupyTheNextDay() {
        assertEquals(1, RentalPricing.occupied(START, START.toLocalDate().plusDays(1).atStartOfDay()).size());
    }

    @Test
    void localTimeIsStoredAsUtcAndRejectsAmbiguousValues() {
        assertEquals(START.minusHours(8), RentalPricing.utc(START, ZoneId.of("Asia/Shanghai")));
        ZoneId zone = ZoneId.of("America/New_York");
        assertThrows(ServiceException.class, () -> RentalPricing.utc(LocalDateTime.of(2026, 11, 1, 1, 30), zone));
        assertThrows(ServiceException.class, () -> RentalPricing.utc(LocalDateTime.of(2026, 3, 8, 2, 30), zone));
    }

    @Test
    void couponThresholdCapAndRoundingApplyOnlyToNetRent() {
        var fixed = new CouponRule(1, 1, 100, PromotionDiscountTypeEnum.PRICE.getType(), null, 200, null);
        assertThrows(ServiceException.class, () -> RentalPriceCalculator.discount(fixed, 99));
        assertEquals(100, RentalPriceCalculator.discount(fixed, 100));
        var percent = new CouponRule(2, 1, 0, PromotionDiscountTypeEnum.PERCENT.getType(), 90, null, 15);
        assertEquals(11, RentalPriceCalculator.discount(percent, 101));
        assertEquals(15, RentalPriceCalculator.discount(percent, 1000));
        assertThrows(ServiceException.class, () -> RentalPriceCalculator.discount(percent, 0));
    }

    @Test
    void originalDaysAndServiceAreNotRepricedWhenExtendingLegacyQuote() {
        var first = START.toLocalDate();
        var second = first.plusDays(1);
        var old = new Quote(1, 2, 3, null, List.of(new Day(first, 100, true, null)),
                100, 100, 0, 15, 60, 70, 15, START, START.plusDays(1), null, null, null);
        var request = new Request(1, 1, 3, START, START.plusDays(2), null);
        var rate = new Rate(250L, 20L, 400L, 500L, 0, 0, second, 8, 2, "1.25");
        var quote = RentalPriceCalculator.calculate(request, 2, List.of(first, second), List.of(rate), old, null, null);
        assertEquals(285, quote.payable());
        assertEquals(35, quote.service());
        assertEquals(60, quote.deposit());
        assertEquals(70, quote.violation());
        assertEquals(old.days().get(0), quote.days().get(0));
        assertEquals(2, quote.days().get(1).rule().revision());
        assertEquals(quote, RentalPriceCalculator.calculate(request, 2, List.of(first, second),
                List.of(), quote, null, null));
    }

    @Test
    void fulfillmentRejectsPaymentCancellationAndTerminalStates() {
        assertEquals(RentalOrderStatusEnum.RETURN_REVIEW, RentalOrderStatusEnum.fulfillmentTarget(4));
        for (int status : List.of(0, 1, 6, 7, 8, 9)) {
            assertThrows(ServiceException.class, () -> RentalOrderStatusEnum.fulfillmentTarget(status));
        }
    }


    @Test
    void quoteInsertMustReturnOneRowAndGeneratedKey() {
        var mapper = mock(RentalPriceMapper.class);
        var store = new StoreDO();
        store.setTenantId(8L);
        store.setTimeZone("Asia/Shanghai");
        var pricing = new RentalPricing(null, null, null, null, mapper);
        var request = new Request(1, 1, 3, START, START.plusDays(1), null);
        var quote = new Quote(1, 2, 3, null, List.of(new Day(START.toLocalDate(), 100, true, null)),
                100, 100, 0, 15, 60, 70, 15, START, START.plusDays(1), null, null, null);
        when(mapper.insertQuote(any(), any(), any(), any(), any(), any(), any(), any(), any(), any(), any()))
                .thenReturn(0, 1);
        assertThrows(ServiceException.class, () -> pricing.saveQuote(store, request, quote, null, 0));
        assertThrows(ServiceException.class, () -> pricing.saveQuote(store, request, quote, null, 0));
    }

    @Test
    void vehicleBlockRejectsPartialStockWrites() {
        var mapper = mock(FleetOperationMapper.class);
        var service = new FleetVehicleServiceImpl(mapper, null);
        var date = START.toLocalDate();
        when(mapper.stockDay(8, 1)).thenReturn(date);
        when(mapper.lockFreeStock(8, 1, 2, date)).thenReturn(List.of(5L, 6L));
        when(mapper.insertBlock(any(), any(), any(), any(), any(), any(), any())).thenAnswer(call -> {
            call.getArgument(5, FleetOperationMapper.GeneratedKey.class).setId(10L);
            return 1;
        });
        when(mapper.blockStock(10L, 8L, 1L, 2L, date)).thenReturn(1, 2);
        assertThrows(ServiceException.class, () -> service.block(8, 1, 2, 3, 2));
        assertDoesNotThrow(() -> service.block(8, 1, 2, 3, 2));
    }

    @Test
    void shorteningBelowCouponMinimumForfeitsDiscountInsteadOfBlockingEarlyReturn() {
        var d1 = START.toLocalDate();
        var d2 = d1.plusDays(1);
        var rule = new DailyRule(1L, 1, "1.00", 0L, 0, 0);
        var coupon = new CouponRule(10L, 1, 20000, PromotionDiscountTypeEnum.PRICE.getType(), null, 3000, null);
        var original = new Quote(1L, 2L, 3L, 10L,
                List.of(new Day(d1, 10000L, false, rule), new Day(d2, 10000L, false, rule)),
                20000L, 0L, 3000L, 0L, 20000L, 10000L, 17000L,
                d1.atTime(10, 0), d2.plusDays(1).atTime(10, 0), null, null, coupon);

        var newReq = new Request(1L, 1L, 3L, d1.atTime(10, 0), d2.atTime(10, 0), 10L);
        var rate = new Rate(10000L, 0L, 20000L, 10000L, 0, 0, d1, 1L, 1, "1.00");
        assertThrows(ServiceException.class, () ->
                RentalPriceCalculator.calculate(newReq, 2L, List.of(d1), List.of(rate), null, coupon, null));

        var shortened = RentalPriceCalculator.calculate(newReq, 2L, List.of(d1), List.of(), original, coupon, null);
        assertEquals(0L, shortened.coupon());
        assertEquals(10000L, shortened.payable());
    }

}
