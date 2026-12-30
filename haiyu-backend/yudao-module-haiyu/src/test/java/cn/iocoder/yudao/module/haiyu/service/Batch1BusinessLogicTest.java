package cn.iocoder.yudao.module.haiyu.service;

import cn.iocoder.yudao.framework.common.enums.UserTypeEnum;
import cn.iocoder.yudao.framework.common.exception.ServiceException;
import cn.iocoder.yudao.framework.common.pojo.PageResult;
import cn.iocoder.yudao.framework.common.util.json.JsonUtils;
import cn.iocoder.yudao.framework.security.core.LoginUser;
import cn.iocoder.yudao.framework.tenant.core.context.TenantContextHolder;
import cn.iocoder.yudao.framework.tenant.core.service.TenantFrameworkService;
import cn.iocoder.yudao.module.haiyu.api.customer.CustomerCareApi;
import cn.iocoder.yudao.module.haiyu.api.finance.SettlementPostingApi;
import cn.iocoder.yudao.module.haiyu.api.rental.RentalOfferApi;
import cn.iocoder.yudao.module.haiyu.api.rental.dto.RentalForms;
import cn.iocoder.yudao.module.haiyu.dal.dataobject.operations.StoreOrderDO;
import cn.iocoder.yudao.module.haiyu.dal.dataobject.store.StoreDO;
import cn.iocoder.yudao.module.haiyu.dal.mysql.finance.DepositChargeMapper;
import cn.iocoder.yudao.module.haiyu.dal.mysql.finance.RentalPaymentMapper;
import cn.iocoder.yudao.module.haiyu.dal.mysql.finance.RentalRefundMapper;
import cn.iocoder.yudao.module.haiyu.dal.mysql.finance.SettlementPostingMapper;
import cn.iocoder.yudao.module.haiyu.dal.mysql.operations.StoreOrderMapper;
import cn.iocoder.yudao.module.haiyu.dal.mysql.rental.RentalExpiryMapper;
import cn.iocoder.yudao.module.haiyu.dal.mysql.rental.RentalOfferMapper;
import cn.iocoder.yudao.module.haiyu.dal.mysql.rental.RentalStockMapper;
import cn.iocoder.yudao.module.haiyu.enums.finance.ApprovalStageEnum;
import cn.iocoder.yudao.module.haiyu.service.finance.DepositChargeService;
import cn.iocoder.yudao.module.haiyu.service.finance.DepositChargeServiceImpl;
import cn.iocoder.yudao.module.haiyu.service.finance.FinanceReviewer;
import cn.iocoder.yudao.module.haiyu.service.finance.RentalPaymentServiceImpl;
import cn.iocoder.yudao.module.haiyu.service.operations.StoreOperationsServiceImpl;
import cn.iocoder.yudao.module.haiyu.service.rental.RentalExpiry;
import cn.iocoder.yudao.module.haiyu.service.rental.RentalExpiryService;
import cn.iocoder.yudao.module.haiyu.service.rental.RentalOfferServiceImpl;
import cn.iocoder.yudao.module.haiyu.service.rental.RentalOrderStateService;
import cn.iocoder.yudao.module.haiyu.service.rental.RentalStockServiceImpl;
import cn.iocoder.yudao.module.haiyu.service.store.StoreService;
import cn.iocoder.yudao.module.pay.api.order.PayOrderApi;
import cn.iocoder.yudao.module.pay.api.order.dto.PayOrderRespDTO;
import cn.iocoder.yudao.module.pay.enums.order.PayOrderStatusEnum;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.Test;
import org.mockito.InOrder;
import org.springframework.security.authentication.UsernamePasswordAuthenticationToken;
import org.springframework.security.core.context.SecurityContextHolder;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.time.LocalDateTime;
import java.time.ZoneId;
import java.util.List;
import java.util.stream.IntStream;

import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.ArgumentMatchers.*;
import static org.mockito.Mockito.*;

class Batch1BusinessLogicTest {

    @AfterEach
    void tearDown() {
        TenantContextHolder.clear();
        SecurityContextHolder.clearContext();
    }

    @Test
    void lockForChangeLocksVehiclesInCanonicalAscendingOrderToPreventDeadlock() {
        RentalStockMapper mapper = mock(RentalStockMapper.class);
        var stockService = new RentalStockServiceImpl(mapper);

        LocalDate d1 = LocalDate.of(2027, 5, 1);
        LocalDate d2 = LocalDate.of(2027, 5, 2);
        var oldQuote = new RentalForms.Quote(20L, 1L, 100L, null,
                List.of(new RentalForms.Day(d1, 10000, false, null)),
                10000, 0, 0, 0, 20000, 10000, 10000,
                d1.atTime(10, 0), d2.atTime(10, 0), null, null, null);
        when(mapper.currentSnapshot(8L, 99L))
                .thenReturn(new RentalStockMapper.Allocation(1L, 1L, 20L, JsonUtils.toJsonString(oldQuote)));

        // 目标车 ID=10 < 原车 ID=20，必须先锁 10 再锁 20
        when(mapper.selectRange(8L, 1L, 1L, 10L, d1, d2, true))
                .thenReturn(List.of(new RentalStockMapper.Slot(d1, 1, null), new RentalStockMapper.Slot(d2, 1, null)));
        when(mapper.selectRange(8L, 1L, 1L, 20L, d1, d2, true))
                .thenReturn(List.of(new RentalStockMapper.Slot(d1, 3, 99L), new RentalStockMapper.Slot(d2, 3, 99L)));

        stockService.lockForChange(8L, 99L, 1L, 1L, 10L, List.of(d1, d2));

        InOrder order = inOrder(mapper);
        order.verify(mapper).selectRange(8L, 1L, 1L, 10L, d1, d2, true);
        order.verify(mapper).selectRange(8L, 1L, 1L, 20L, d1, d2, true);
    }

    @Test
    void holdChangePreHoldsOnlyIncrementalFreeDatesAndReleaseChangeHoldReleasesOnlyHeld() {
        RentalStockMapper mapper = mock(RentalStockMapper.class);
        var stockService = new RentalStockServiceImpl(mapper);

        LocalDate d1 = LocalDate.of(2027, 6, 1);
        LocalDate d2 = LocalDate.of(2027, 6, 2);
        LocalDate d3 = LocalDate.of(2027, 6, 3);
        var oldQuote = new RentalForms.Quote(10L, 1L, 100L, null,
                List.of(new RentalForms.Day(d1, 10000, false, null)),
                10000, 0, 0, 0, 20000, 10000, 10000,
                d1.atTime(10, 0), d2.atTime(10, 0), null, null, null);
        when(mapper.currentSnapshot(8L, 55L))
                .thenReturn(new RentalStockMapper.Allocation(1L, 1L, 10L, JsonUtils.toJsonString(oldQuote)));
        List<RentalStockMapper.Slot> slots = List.of(
                new RentalStockMapper.Slot(d1, 3, 55L),
                new RentalStockMapper.Slot(d2, 3, 55L),
                new RentalStockMapper.Slot(d3, 1, null));
        when(mapper.selectRange(8L, 1L, 1L, 10L, d1, d3, true)).thenReturn(slots);
        when(mapper.holdFreeDates(8L, 1L, 1L, 10L, 55L, d1, d3, 60)).thenReturn(1);

        stockService.holdChange(8L, 55L, 1L, 1L, 10L, List.of(d1, d2, d3), 60);
        verify(mapper).holdFreeDates(8L, 1L, 1L, 10L, 55L, d1, d3, 60);

        stockService.releaseChangeHold(8L, 55L);
        verify(mapper).release(8L, 55L, 2);
    }

    @Test
    void releaseFutureAfterReturnUsesStoreTimezoneToday() {
        RentalStockMapper mapper = mock(RentalStockMapper.class);
        var stockService = new RentalStockServiceImpl(mapper);
        when(mapper.selectStoreZone(8L, 1L)).thenReturn("Asia/Shanghai");

        stockService.releaseFutureAfterReturn(8L, 1L, 77L);

        LocalDate expectedToday = LocalDate.now(ZoneId.of("Asia/Shanghai"));
        verify(mapper).releaseFutureBooked(8L, 77L, expectedToday);
    }

    @Test
    void prepareClosesExpiredPendingPaymentAndPreventsDoubleChargeWhenPaid() {
        var stock = mock(RentalStockServiceImpl.class);
        var state = mock(RentalOrderStateService.class);
        var pay = mock(PayOrderApi.class);
        var mapper = mock(RentalPaymentMapper.class);
        var posting = mock(SettlementPostingApi.class);
        var service = new RentalPaymentServiceImpl(stock, state, pay, mapper, posting);

        loginMember(8L, 100L);
        var bill = new RentalPaymentMapper.Bill(10L, 1L, 10000L, 20000L, LocalDateTime.now().plusMinutes(20), null);
        when(mapper.lockRent(8L, "ORD-1", 100L)).thenReturn(List.of(bill));
        when(mapper.selectAccounts(8L, "haiyu-rental", "mch-1")).thenReturn(List.of(7L));
        when(mapper.selectPending(eq(1L), eq(30000), eq(8L), eq(10L), eq(7L), isNull(), isNull(), eq(100L), any()))
                .thenReturn(List.of());
        when(mapper.countActive(8L, 10L, null, null)).thenReturn(1);
        when(mapper.selectExpiredPending(8L, 10L, null, null))
                .thenReturn(List.of(new RentalPaymentMapper.ExpiredPending(500L, 9001L)));

        // 场景 A：旧单已被微信收款成功，禁止重开新单防重复扣款
        var paidOrder = new PayOrderRespDTO().setId(9001L).setStatus(PayOrderStatusEnum.SUCCESS.getStatus());
        when(pay.getOrder(9001L)).thenReturn(paidOrder);
        assertThrows(ServiceException.class, () -> service.prepare("ORD-1", "mch-1", "127.0.0.1"));
        verify(mapper, never()).closePayment(anyLong(), anyLong());

        // 场景 B：旧单仍为 WAITING 且本地已过期，自动关闭旧单并成功发起新支付
        var waitingOrder = new PayOrderRespDTO().setId(9001L).setStatus(PayOrderStatusEnum.WAITING.getStatus());
        var closedOrder = new PayOrderRespDTO().setId(9001L).setStatus(PayOrderStatusEnum.CLOSED.getStatus());
        when(pay.getOrder(9001L)).thenReturn(waitingOrder, closedOrder);
        when(mapper.closePayment(8L, 500L)).thenReturn(1);
        when(mapper.countActive(8L, 10L, null, null)).thenReturn(1, 0);
        when(pay.createOrder(any())).thenReturn(9002L);
        when(mapper.insertPayment(any(), eq(8L), anyString(), eq(10L), eq(1L), eq(7L), eq(30000L), any(), eq(9002L), isNull(), isNull()))
                .thenAnswer(inv -> {
                    inv.getArgument(0, RentalPaymentMapper.GeneratedKey.class).setId(501L);
                    return 1;
                });
        when(mapper.selectExtras(8L, 10L)).thenReturn(0L);
        when(mapper.insertRentItem(8L, 501L, 10000L)).thenReturn(1);
        when(mapper.insertDepositItems(501L, 8L, 10L, null)).thenReturn(1);
        when(mapper.sumItems(8L, 501L)).thenReturn(30000L);
        when(mapper.validAllocation(8L, 9002L)).thenReturn(true);

        long payId = service.prepare("ORD-1", "mch-1", "127.0.0.1");
        assertEquals(9002L, payId);
        verify(pay).closeOrder(9001L);
        verify(mapper).closePayment(8L, 500L);
    }

    @Test
    void lateChangeSupplementPaymentTriggersAutoRefundInsteadOfStrandingFunds() {
        var stock = mock(RentalStockServiceImpl.class);
        var state = mock(RentalOrderStateService.class);
        var pay = mock(PayOrderApi.class);
        var mapper = mock(RentalPaymentMapper.class);
        var posting = mock(SettlementPostingApi.class);
        var service = new RentalPaymentServiceImpl(stock, state, pay, mapper, posting);

        TenantContextHolder.setTenantId(8L);
        var receipt = new RentalPaymentMapper.Receipt(600L, 10L, 5000L, 1, 7L, null, 77L, null);
        when(mapper.selectOrderId(8L, 888L, "REF-CHANGE")).thenReturn(10L);
        when(state.lockStatus(8L, 10L)).thenReturn(3);
        when(mapper.lockReceipt(8L, 888L, "REF-CHANGE")).thenReturn(List.of(receipt));
        var payOrder = new PayOrderRespDTO().setId(888L).setStatus(PayOrderStatusEnum.SUCCESS.getStatus())
                .setPrice(5000).setMerchantOrderId("REF-CHANGE").setChannelCode("wx_lite")
                .setChannelOrderNo("WX-TX-1").setSuccessTime(LocalDateTime.now());
        when(pay.getOrder(888L)).thenReturn(payOrder);
        when(mapper.matchesPayment(8L, 600L, "WX-TX-1", false)).thenReturn(true);
        when(mapper.sumItems(8L, 600L)).thenReturn(5000L);
        when(mapper.validAllocation(8L, 888L)).thenReturn(true);
        // 变更单已失效，payChange 返回 0 -> 自动走迟到补差入账+原路退款
        when(mapper.payChange(any(), eq("WX-TX-1"), eq(8L), eq(600L))).thenReturn(0);
        when(mapper.markLateAuxPaid(eq(8L), eq(600L), any(), eq("WX-TX-1"))).thenReturn(1);
        when(mapper.insertLedger(any(), eq(8L), eq(600L))).thenReturn(1);
        when(mapper.requestLateAuxRefund(eq(8L), eq(600L), contains("变更"), any()))
                .thenAnswer(inv -> {
                    inv.getArgument(3, RentalPaymentMapper.GeneratedKey.class).setId(901L);
                    return 1;
                });
        when(mapper.allocateLateRefund(8L, 600L, 901L)).thenReturn(1);

        service.sync(888L, "REF-CHANGE");

        verify(mapper).markLateAuxPaid(eq(8L), eq(600L), any(), eq("WX-TX-1"));
        verify(mapper).requestLateAuxRefund(eq(8L), eq(600L), contains("变更"), any());
        verify(mapper).allocateLateRefund(8L, 600L, 901L);
        verify(state).lateAuxPayment(8L, 10L, 3);
    }

    @Test
    void depositChargeBlocksPriorApproverAndBlocksReversingConfirmedOverdueOffset() {
        var stores = mock(StoreService.class);
        var reviewers = mock(FinanceReviewer.class);
        var mapper = mock(DepositChargeMapper.class);
        var reviews = mock(RentalRefundMapper.class);
        var postings = mock(SettlementPostingMapper.class);
        var care = mock(CustomerCareApi.class);
        var service = new DepositChargeServiceImpl(stores, reviewers, mapper, reviews, postings, care);

        var store = new StoreDO();
        store.setTenantId(8L);
        store.setOrgId(11L);
        when(stores.lockStore(1L)).thenReturn(store);
        when(mapper.lockOrder(8L, 1L, 10L)).thenReturn(10L);
        when(reviewers.authorized(12L, 11L, ApprovalStageEnum.FINANCE, true)).thenReturn(true);
        loginAdmin(8L, 12L);

        var executedOverdue = new DepositChargeMapper.Charge(101L, 10L, 50L, 300L, 1, 77L, 88L, 11L, 2, 2, 99L, 1);
        when(mapper.lockCharge(8L, 1L, 10L, 101L)).thenReturn(executedOverdue);

        // 场景 A：先前已参与过 FIRST/FINANCE 审批的 12 号员工不得裁决或冲正同一单
        when(mapper.hasReviewed(8L, 101L, 12L)).thenReturn(true);
        assertThrows(ServiceException.class, () ->
                service.decide(new DepositChargeService.Review(1L, 10L, 101L, "冲正"), true));
        verify(mapper, never()).closeDispute(anyLong(), anyLong(), anyLong(), anyString(), any());

        // 场景 B：未参与过审批的 14 号员工，试图单方冲正已计入已确认结算单的逾期押金抵扣 -> 被拒防双倍退费资损
        loginAdmin(8L, 14L);
        when(reviewers.authorized(14L, 11L, ApprovalStageEnum.FINANCE, true)).thenReturn(true);
        when(mapper.hasReviewed(8L, 101L, 14L)).thenReturn(false);
        when(mapper.isConfirmedOverdueOffset(8L, 10L, 77L)).thenReturn(true);
        assertThrows(ServiceException.class, () ->
                service.decide(new DepositChargeService.Review(1L, 10L, 101L, "冲正"), true));
        verify(mapper, never()).reverse(anyLong(), any());
    }

    @Test
    void rentalExpiryDrainsMultipleFullBatchesInSingleScheduledRun() {
        var tenants = mock(TenantFrameworkService.class);
        var mapper = mock(RentalExpiryMapper.class);
        var expiry = mock(RentalExpiryService.class);
        when(tenants.getTenantIdList()).thenReturn(List.of(8L));
        List<RentalExpiryMapper.ExpiredOrder> fullBatch = IntStream.rangeClosed(1, 100)
                .mapToObj(i -> new RentalExpiryMapper.ExpiredOrder((long) i, 1L)).toList();
        List<RentalExpiryMapper.ExpiredOrder> tailBatch = List.of(new RentalExpiryMapper.ExpiredOrder(101L, 1L));
        when(mapper.selectExpired(8L)).thenReturn(fullBatch, tailBatch);
        when(expiry.claim(eq(8L), anyLong())).thenAnswer(inv -> "tok-" + inv.getArgument(1));

        new RentalExpiry(tenants, mapper, expiry).releaseExpiredBookings();

        verify(mapper, times(2)).selectExpired(8L);
        verify(expiry, times(101)).execute(eq(8L), any(), anyString());
    }

    @Test
    void storeOperationsOrdersConvertsUtcToStoreLocalTimeZone() {
        var stores = mock(StoreService.class);
        var orders = mock(StoreOrderMapper.class);
        var service = new StoreOperationsServiceImpl(stores, null, null, orders);

        var store = new StoreDO();
        store.setTenantId(8L);
        store.setTimeZone("Asia/Shanghai");
        when(stores.getStore(1L)).thenReturn(store);

        var row = new StoreOrderDO();
        row.setOrderNo("ORD-TZ");
        row.setCurrencyCode("CNY");
        row.setPayableCent(12345L);
        row.setDepositCent(50000L);
        row.setRentStartAt(LocalDateTime.of(2026, 6, 1, 2, 0));
        row.setRentEndAt(LocalDateTime.of(2026, 6, 2, 2, 0));
        when(orders.selectStorePage(eq(8L), eq(1L), any(), isNull()))
                .thenReturn(new PageResult<>(List.of(row), 1L));

        var page = service.orders(1L, 1, 10, null);
        assertEquals("2026-06-01 10:00", page.getList().get(0).getRentStart());
        assertEquals("2026-06-02 10:00", page.getList().get(0).getRentEnd());
        assertEquals(new BigDecimal("123.45"), page.getList().get(0).getPayableYuan());
    }

    @Test
    void rentalOfferValidateTimeChecksEndYearBoundary() {
        var offer = new RentalOfferServiceImpl(mock(RentalOfferMapper.class), null);
        var store = new RentalOfferApi.Store(1L, "门店", "成都", "addr", "123", "guide",
                BigDecimal.ONE, BigDecimal.TEN, false, "Asia/Shanghai", "08:00-22:00");
        // start 为 9998 年、end 跨入 9999 年，应被 end.getYear() < 9999 拒绝
        assertThrows(ServiceException.class, () -> offer.validateTime(store,
                LocalDateTime.of(9998, 12, 30, 10, 0),
                LocalDateTime.of(9999, 1, 2, 10, 0), false));
    }

    private static void loginAdmin(long tenantId, long userId) {
        TenantContextHolder.setTenantId(tenantId);
        var user = new LoginUser();
        user.setId(userId);
        user.setTenantId(tenantId);
        user.setUserType(UserTypeEnum.ADMIN.getValue());
        SecurityContextHolder.getContext().setAuthentication(
                new UsernamePasswordAuthenticationToken(user, null, List.of()));
    }

    private static void loginMember(long tenantId, long userId) {
        TenantContextHolder.setTenantId(tenantId);
        var user = new LoginUser();
        user.setId(userId);
        user.setTenantId(tenantId);
        user.setUserType(UserTypeEnum.MEMBER.getValue());
        SecurityContextHolder.getContext().setAuthentication(
                new UsernamePasswordAuthenticationToken(user, null, List.of()));
    }
}
