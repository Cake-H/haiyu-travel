package cn.iocoder.yudao.module.haiyu.service.mini.rental;

import cn.iocoder.yudao.module.haiyu.dal.mysql.finance.ReconciliationFollowupMapper;
import org.springframework.transaction.IllegalTransactionStateException;
import org.springframework.transaction.annotation.Transactional;
import java.io.IOException;
import cn.iocoder.yudao.framework.common.biz.system.permission.dto.DeptDataPermissionRespDTO;
import cn.iocoder.yudao.framework.common.enums.UserTypeEnum;
import cn.iocoder.yudao.framework.common.exception.ServiceException;
import cn.iocoder.yudao.framework.common.exception.enums.GlobalErrorCodeConstants;
import cn.iocoder.yudao.framework.security.core.LoginUser;
import cn.iocoder.yudao.framework.tenant.core.context.TenantContextHolder;
import cn.iocoder.yudao.module.haiyu.api.customer.CustomerAccessApi;
import cn.iocoder.yudao.module.haiyu.api.finance.RefundAllocationApi;
import cn.iocoder.yudao.module.haiyu.api.finance.RentalSettlementApi;
import cn.iocoder.yudao.module.haiyu.api.fulfillment.PrivateEvidenceApi;
import cn.iocoder.yudao.module.haiyu.api.fulfillment.PrivateFileApi;
import cn.iocoder.yudao.module.haiyu.api.rental.RentalOrderQueryApi;
import cn.iocoder.yudao.module.haiyu.dal.dataobject.finance.RefundDO;
import cn.iocoder.yudao.module.haiyu.dal.dataobject.store.StoreDO;
import cn.iocoder.yudao.module.haiyu.dal.mysql.customer.CustomerCareMapper;
import cn.iocoder.yudao.module.haiyu.dal.mysql.finance.DepositChargeMapper;
import cn.iocoder.yudao.module.haiyu.dal.mysql.finance.ReconciliationMapper;
import cn.iocoder.yudao.module.haiyu.dal.mysql.finance.RefundAllocationMapper;
import cn.iocoder.yudao.module.haiyu.dal.mysql.finance.RentalRefundMapper;
import cn.iocoder.yudao.module.haiyu.dal.mysql.finance.RentalSettlementMapper;
import cn.iocoder.yudao.module.haiyu.dal.mysql.finance.SettlementPostingMapper;
import cn.iocoder.yudao.module.haiyu.dal.mysql.fulfillment.PrivateFileLinkMapper;
import cn.iocoder.yudao.module.haiyu.dal.mysql.fulfillment.PrivateFileMapper;
import cn.iocoder.yudao.module.haiyu.dal.mysql.rental.RentalReviewMapper;
import cn.iocoder.yudao.module.haiyu.enums.ErrorCodeConstants;
import cn.iocoder.yudao.module.haiyu.enums.finance.ApprovalStageEnum;
import cn.iocoder.yudao.module.haiyu.enums.finance.RefundStatusEnum;
import cn.iocoder.yudao.module.haiyu.service.customer.CustomerCareServiceImpl;
import cn.iocoder.yudao.module.haiyu.service.finance.DepositChargeService;
import cn.iocoder.yudao.module.haiyu.service.finance.DepositChargeServiceImpl;
import cn.iocoder.yudao.module.haiyu.service.finance.FinanceReviewer;
import cn.iocoder.yudao.module.haiyu.service.finance.ReconciliationService;
import cn.iocoder.yudao.module.haiyu.service.finance.ReconciliationServiceImpl;
import cn.iocoder.yudao.module.haiyu.service.finance.RefundAllocationServiceImpl;
import cn.iocoder.yudao.module.haiyu.service.finance.RefundApprovalServiceImpl;
import cn.iocoder.yudao.module.haiyu.service.finance.RentalSettlementServiceImpl;
import cn.iocoder.yudao.module.haiyu.service.fulfillment.PrivateEvidenceServiceImpl;
import cn.iocoder.yudao.module.haiyu.service.fulfillment.PrivateFileServiceImpl;
import cn.iocoder.yudao.module.haiyu.service.store.StoreService;
import cn.iocoder.yudao.module.haiyu.support.MiniMapperFixture;
import cn.iocoder.yudao.module.system.api.permission.PermissionApi;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;
import org.mybatis.spring.SqlSessionTemplate;
import org.springframework.dao.DataAccessException;
import org.springframework.jdbc.datasource.DataSourceTransactionManager;
import org.springframework.jdbc.datasource.DriverManagerDataSource;
import org.springframework.security.authentication.UsernamePasswordAuthenticationToken;
import org.springframework.security.core.context.SecurityContextHolder;

import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.time.LocalDate;
import java.time.ZoneOffset;
import java.util.Base64;
import java.util.List;
import java.util.concurrent.CountDownLatch;
import java.util.concurrent.Executors;
import java.util.concurrent.TimeUnit;

import static cn.iocoder.yudao.module.haiyu.support.MiniMapperFixture.transactional;
import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.Mockito.*;

class FinanceMysqlTest {

    private static final LocalDate DAY = LocalDate.of(2026, 1, 1);
    private static final String HEADER = "tradeNo,orderNo,lineNo,providerCent,bankCent,currency\n";
    @TempDir
    private Path directory;
    private PrivateEvidenceApi files;
    private SqlSessionTemplate session;
    private FinanceFixture fixture;
    private final FinanceReviewer reviewers = mock(FinanceReviewer.class);
    private DataSourceTransactionManager manager;
    private ReconciliationService service;
    private RefundAllocationApi refunds;
    private final DeptDataPermissionRespDTO scope = new DeptDataPermissionRespDTO();

    @BeforeEach
    void setup() throws Exception {
        login(11);
        when(reviewers.authorized(anyLong(), any(), any(), anyBoolean())).thenReturn(true);
        var db = new DriverManagerDataSource("jdbc:mysql://127.0.0.1:" + System.getenv("MINI_MYSQL_TEST_PORT")
                + "/haiyu_finance_test?useSSL=false&allowPublicKeyRetrieval=true", "root", System.getenv("MYSQL_PWD"));
        manager = new DataSourceTransactionManager(db);
        session = MiniMapperFixture.session(db);
        session.getConfiguration().addMapper(FinanceFixture.class);
        session.getConfiguration().addMapper(ReconciliationFollowupMapper.class);
        session.getConfiguration().addMapper(OrderBoundaryFixture.class);
        session.getConfiguration().addMapper(RefundFixture.class);
        fixture = session.getMapper(FinanceFixture.class);
        var permissions = mock(PermissionApi.class);
        when(permissions.areTenantPermissionsEnabled(anySet())).thenReturn(true);
        scope.setAll(true);
        when(permissions.getDeptDataPermission(anyLong())).thenReturn(scope);
        var metadata = transactional(new PrivateFileServiceImpl(session.getMapper(PrivateFileMapper.class),
                session.getMapper(PrivateFileLinkMapper.class)), PrivateFileApi.class, manager);
        files = new PrivateEvidenceServiceImpl(metadata, null, directory.toString(),
                Base64.getEncoder().encodeToString(new byte[32]));
        service = transactional(new ReconciliationServiceImpl(permissions, files,
                session.getMapper(ReconciliationMapper.class), session.getMapper(RentalRefundMapper.class),
                session.getMapper(ReconciliationFollowupMapper.class)),
                ReconciliationServiceImpl.class, manager);
        refunds = transactional(new RefundAllocationServiceImpl(session.getMapper(RefundAllocationMapper.class)),
                RefundAllocationServiceImpl.class, manager);
    }

    private void login(long id) {
        TenantContextHolder.setTenantId(8L);
        var user = new LoginUser().setId(id).setTenantId(8L).setUserType(UserTypeEnum.ADMIN.getValue());
        SecurityContextHolder.getContext().setAuthentication(
                new UsernamePasswordAuthenticationToken(user, null, List.of()));
    }

    @AfterEach
    void clear() {
        TenantContextHolder.clear();
        SecurityContextHolder.clearContext();
    }

    private void seed(long id) {
        fixture.account(id);
        session.getMapper(OrderBoundaryFixture.class).order(id, 6);
        fixture.payment(id);
        fixture.rent(id);
        fixture.ledger(id);
    }

    private ReconciliationService.Result reconcile(long id, String rows) throws Exception {
        return service.reconcile(id, DAY, 3, (HEADER + rows).getBytes(StandardCharsets.UTF_8));
    }

    @Test
    void exactCentAndDuplicateBatch() throws Exception {
        seed(101);
        String row = "T101,ORDER-101,1,10000,10000,CNY";
        var result = reconcile(101, row);
        assertEquals(0, result.differences());
        long file = fixture.sourceFile(result.batchId());
        assertArrayEquals((HEADER + row).getBytes(StandardCharsets.UTF_8), files.read(8, file, "text/csv"));
        assertThrows(ServiceException.class, () -> files.read(9, file, "text/csv"));
        assertThrows(ServiceException.class, () -> reconcile(101, row));
        assertEquals(1, fixture.batches(101));
        try (var paths = Files.walk(directory)) {
            assertEquals(1, paths.filter(Files::isRegularFile).count());
        }
    }

    @Test
    void bankMismatchRequiresIndependentReview() throws Exception {
        seed(102);
        var result = reconcile(102, "T102,ORDER-102,1,10000,9999,CNY");
        var work = service.list(0, result.batchId(), 1L).get(0);
        assertEquals(-1, work.amount());
        assertEquals(result.batchId(), work.batchId());
        assertEquals(102, work.accountId());
        assertEquals(DAY, work.day());
        assertEquals(1, work.lineNo());
        assertEquals(1, work.rowNo());
        assertTrue(service.list(0, result.batchId(), 2L).isEmpty());
        service.propose(work.id(), "核对银行回单");
        assertThrows(ServiceException.class, () -> service.resolve(work.id(), "自行确认"));
        login(12);
        service.resolve(work.id(), "复核银行手续费");
        assertThrows(ServiceException.class, () -> service.resolve(work.id(), "重复核销"));
        var closed = service.list(0, result.batchId(), null).get(0);
        assertEquals(3, closed.status());
        assertEquals(10000L, closed.platform());
    }

    @Test
    void missingOnBothSidesAndRevokedScope() throws Exception {
        seed(103);
        var result = reconcile(103, "UNKNOWN,ORDER-103,1,10000,10000,CNY");
        assertEquals(2, result.differences());
        assertEquals(1, service.list(0, result.batchId(), 1L).size());
        scope.setAll(false);
        assertThrows(ServiceException.class, () -> service.list(0, null, null));
        scope.setAll(true);
        TenantContextHolder.setTenantId(9L);
        assertThrows(ServiceException.class, () -> service.list(0, null, null));
    }

    @Test
    void wrongOrderDuplicateAndMalformedAmount() throws Exception {
        seed(104);
        var error = assertThrows(ServiceException.class, () -> reconcile(104, "T104,ORDER-104,1,1.00,10000,CNY"));
        assertEquals(GlobalErrorCodeConstants.BAD_REQUEST.getCode(), error.getCode());
        assertEquals(0, fixture.batches(104));
        assertEquals(2, reconcile(104, "T104,OTHER,1,10000,10000,CNY\nT104,ORDER-104,1,10000,10000,CNY").differences());
    }

    @Test
    void expiredApprovalRestartsBothStagesWithoutReplacingHistory() {
        var stores = mock(StoreService.class);
        var store = new StoreDO();
        store.setTenantId(8L);
        when(stores.lockStore(1L)).thenReturn(store);
        var mapper = session.getMapper(RentalRefundMapper.class);
        var approval = transactional(new RefundApprovalServiceImpl(mapper, stores, reviewers), RefundApprovalServiceImpl.class, manager);
        seed(201);
        fixture.historical(201);
        fixture.expired(201);
        var refund = new RefundDO();
        refund.setId(201L);
        refund.setTenantId(8L);
        assertFalse(mapper.hasApprovals(refund));
        assertNull(mapper.approvalMinutes(8, 2));
        session.getMapper(RefundFixture.class).approvalPolicy();
        login(10);
        assertThrows(ServiceException.class, () -> approval.approve(1, 201, ApprovalStageEnum.FIRST, "申请人"));
        login(12);
        approval.approve(1, 201, ApprovalStageEnum.FIRST, "重新初审");
        assertFalse(mapper.hasApprovals(refund));
        assertThrows(ServiceException.class, () -> approval.approve(1, 201, ApprovalStageEnum.FINANCE, "重复审核人"));
        login(13);
        approval.approve(1, 201, ApprovalStageEnum.FINANCE, "重新复核");
        assertTrue(mapper.hasApprovals(refund));
        assertEquals(4, fixture.approvals(201));
    }

    @Test
    void concurrentPartialRefundsCannotExceedOriginalItem() throws Exception {
        seed(301);
        var pool = Executors.newFixedThreadPool(2);
        var start = new CountDownLatch(2);
        var order = new RefundAllocationApi.OrderRef(8, 301, 1);
        try {
            java.util.concurrent.Callable<Integer> task = () -> {
                TenantContextHolder.setTenantId(8L);
                try {
                    start.countDown();
                    assertTrue(start.await(5, TimeUnit.SECONDS));
                    refunds.request(order, null, 1L, null, 6000, 0);
                    return 1;
                } catch (ServiceException expected) {
                    return 0;
                } finally {
                    TenantContextHolder.clear();
                }
            };
            var left = pool.submit(task);
            var right = pool.submit(task);
            assertEquals(1, left.get(15, TimeUnit.SECONDS) + right.get(15, TimeUnit.SECONDS));
            refunds.request(order, null, 2L, null, 4000, 0);
            assertThrows(ServiceException.class, () -> refunds.request(order, null, 3L, null, 1, 0));
            assertEquals(10000, fixture.reserved(301));
        } finally {
            pool.shutdownNow();
        }
    }

    private DepositChargeService charges(long id, long fine) {
        fixture.policy();
        fixture.completed(id);
        fixture.payment(id);
        fixture.deposit(id, 2);
        fixture.depositItem(id, 2);
        fixture.file(id);
        fixture.evidence(id);
        fixture.violation(id, fine);
        return depositService();
    }

    private DepositChargeService depositService() {
        var stores = mock(StoreService.class);
        var store = new StoreDO();
        store.setTenantId(8L);
        when(stores.getStore(1L)).thenReturn(store);
        when(stores.lockStore(1L)).thenReturn(store);
        var care = transactional(new CustomerCareServiceImpl(session.getMapper(CustomerCareMapper.class),
                null, null, null, null), CustomerCareServiceImpl.class, manager);
        return transactional(new DepositChargeServiceImpl(stores, reviewers, session.getMapper(DepositChargeMapper.class),
                session.getMapper(RentalRefundMapper.class), session.getMapper(SettlementPostingMapper.class), care),
                DepositChargeServiceImpl.class, manager);
    }

    private DepositChargeService.Review review(DepositChargeService service, long id) {
        var request = new DepositChargeService.Request(1, id, 2, id, id, "逾期未处理");
        long action = service.request(request);
        assertThrows(ServiceException.class, () -> service.request(request));
        var review = new DepositChargeService.Review(1, id, action, "复核原单");
        assertThrows(ServiceException.class, () -> service.approve(review, ApprovalStageEnum.FIRST));
        login(12);
        service.approve(review, ApprovalStageEnum.FIRST);
        assertThrows(ServiceException.class, () -> service.approve(review, ApprovalStageEnum.FINANCE));
        login(13);
        return review;
    }

    private void dispute(long id, long action) {
        var orders = mock(RentalOrderQueryApi.class);
        when(orders.lock(null, "order")).thenReturn(new RentalOrderQueryApi.Locked(8, id, 11, 1, 1, 7, 1, 0, 0, 0));
        var settlement = transactional(new RentalSettlementServiceImpl(null, null,
                session.getMapper(RentalSettlementMapper.class), null, orders, null), RentalSettlementServiceImpl.class, manager);
        var dispute = new RentalSettlementApi.Dispute("order", action, "已自行缴纳");
        settlement.dispute(dispute);
        assertThrows(ServiceException.class, () -> settlement.dispute(dispute));
    }

    @Test
    void partialDeductionReturnsOnlyUnspentDeposit() {
        var charges = charges(401, 3000);
        var review = review(charges, 401);
        charges.approve(review, ApprovalStageEnum.FINANCE);
        assertEquals(2, fixture.entries(401, 3));
        assertEquals(3000, fixture.deducted(401));
        assertThrows(ServiceException.class, () -> charges.approve(review, ApprovalStageEnum.FINANCE));
        charges.release(1, 401, "已结清");
        assertEquals(7000, fixture.reserved(401));
        assertThrows(ServiceException.class, () -> charges.release(1, 401, "重复"));
    }

    @Test
    void disputedChargeBlocksPostingAndMayBeDeclined() {
        var charges = charges(402, 4000);
        var review = review(charges, 402);
        dispute(402, review.action());
        assertThrows(ServiceException.class, () -> charges.approve(review, ApprovalStageEnum.FINANCE));
        assertTrue(charges.list(1, 0).stream().anyMatch(t -> t.id() == review.action() && t.disputeStatus() == 1));
        charges.decide(review, true);
        assertEquals(0, fixture.entries(402, 3));
        assertThrows(ServiceException.class, () -> charges.decide(review, true));
    }

    @Test
    void reverseExecutedDeductionPreservesOriginalAndRequiresRefundReview() {
        var charges = charges(403, 10000);
        var review = review(charges, 403);
        charges.approve(review, ApprovalStageEnum.FINANCE);
        dispute(403, review.action());
        login(14);
        charges.decide(review, true);
        assertEquals(2, fixture.entries(403, 3));
        assertEquals(2, fixture.entries(403, 5));
        assertEquals(0, fixture.deducted(403));
        assertEquals(10000, fixture.reserved(403));
        assertThrows(ServiceException.class, () -> charges.decide(review, true));
    }

    @Test
    void rejectForeignEvidenceAndExcessFine() {
        var charges = charges(404, 10001);
        assertThrows(ServiceException.class, () -> charges.request(
                new DepositChargeService.Request(1, 404, 2, 404, 999, "非本单凭证")));
        assertThrows(ServiceException.class, () -> charges.request(
                new DepositChargeService.Request(1, 404, 2, 404, 404, "余额不足")));
        assertThrows(ServiceException.class, () -> charges.release(1, 404, "尚有未决违章"));
    }

    @Test
    void overdueUsesAuditedEvidenceAndNeverChargesTwice() {
        long id = 405;
        fixture.policy();
        fixture.rates();
        session.getMapper(OrderBoundaryFixture.class).order(id, 6);
        fixture.returned(id);
        fixture.payment(id);
        fixture.deposit(id, 1);
        fixture.depositItem(id, 1);
        fixture.file(id);
        fixture.handover(id, 1);
        fixture.handover(id, 2);
        fixture.incident(id, 2);
        var orders = mock(RentalOrderQueryApi.class);
        var access = mock(CustomerAccessApi.class);
        when(access.requireStaff(1)).thenReturn(new CustomerAccessApi.Staff(11, true, false, List.of()));
        var lockedOrder = new RentalOrderQueryApi.Locked(8, id, 11, 1, 1, 6, 2, 0, 10000, 0);
        when(orders.lock(1L, "order")).thenReturn(lockedOrder);
        when(orders.find(1L, "order")).thenReturn(lockedOrder);
        var settlement = transactional(new RentalSettlementServiceImpl(null, null,
                session.getMapper(RentalSettlementMapper.class), access, orders, null), RentalSettlementServiceImpl.class, manager);
        var form = new RentalSettlementApi.Calculation("order", 1);
        var original = settlement.calculate(form);
        assertEquals(2, original.hours());
        assertEquals(200, original.overdue());
        assertEquals(1, original.mileage());
        assertEquals(201, original.difference());
        var charges = depositService();
        var request = new DepositChargeService.Request(1, id, 1, id, id, "逾期");
        long action = charges.request(request);
        assertThrows(ServiceException.class, () -> settlement.calculate(form));
        var review = new DepositChargeService.Review(1, id, action, "凭证属实");
        login(12);
        charges.approve(review, ApprovalStageEnum.FIRST);
        login(13);
        charges.approve(review, ApprovalStageEnum.FINANCE);
        assertEquals(1, fixture.changeRates());
        var current = settlement.calculate(form);
        assertEquals(200, current.paid());
        assertEquals(1, current.difference());
        assertEquals(2, current.revision());
        assertEquals(1, fixture.removeRateSnapshot(id));
        assertEquals(2, settlement.summary("order", 1L).amount().revision());
        assertThrows(ServiceException.class, () -> settlement.calculate(form));
    }

    @Test
    void cashDamageExcludesDuplicateIncidentFromSettlement() {
        long id = 406;
        fixture.policy();
        session.getMapper(OrderBoundaryFixture.class).order(id, 6);
        fixture.payment(id);
        fixture.deposit(id, 1);
        fixture.depositItem(id, 1);
        fixture.file(id);
        fixture.handover(id, 2);
        fixture.incident(id, 3);
        var mapper = session.getMapper(RentalSettlementMapper.class);
        assertEquals(250, mapper.selectDamage(8, id));
        var charges = depositService();
        var action = charges.request(new DepositChargeService.Request(1, id, 1, id, id, "车损"));
        var review = new DepositChargeService.Review(1, id, action, "核损");
        login(12);
        charges.approve(review, ApprovalStageEnum.FIRST);
        login(13);
        charges.approve(review, ApprovalStageEnum.FINANCE);
        assertEquals(0, mapper.selectDamage(8, id));
        assertEquals(2, fixture.entries(id, 3));
    }

    @Test
    void signedRefundAndOriginalReceiptAreCheckedSeparately() throws Exception {
        seed(105);
        fixture.succeeded(105);
        fixture.refundedItem(105);
        fixture.refundedLedger(105);
        String rows = "T105,ORDER-105,1,10000,10000,CNY\nRT105,ORDER-105,1,-200,-200,CNY";
        assertEquals(0, reconcile(105, rows).differences());
        var order = new RefundAllocationApi.OrderRef(8, 105, 1);
        assertThrows(ServiceException.class, () -> refunds.request(order, null, 1L, null, 9801, 0));
        refunds.request(order, null, 1L, null, 9800, 0);
        assertEquals(10000, fixture.reserved(105));
    }

    @Test
    void foreignTenantCannotSeeOrHandleTheDifference() throws Exception {
        seed(106);
        var result = reconcile(106, "T106,ORDER-106,1,10000,10000,USD");
        var work = service.list(0, result.batchId(), null).get(0);
        assertEquals(6, work.kind());
        var user = new LoginUser().setId(11L).setTenantId(9L).setUserType(UserTypeEnum.ADMIN.getValue());
        TenantContextHolder.setTenantId(9L);
        SecurityContextHolder.getContext().setAuthentication(
                new UsernamePasswordAuthenticationToken(user, null, List.of()));
        assertTrue(service.list(0, result.batchId(), null).isEmpty());
        assertThrows(ServiceException.class, () -> service.propose(work.id(), "跨租户"));
        assertThrows(ServiceException.class, () -> service.resolve(work.id(), "跨租户"));
    }

    @Test
    void successfulPaymentMissingBothLedgerAndStatement() throws Exception {
        fixture.account(710);
        session.getMapper(OrderBoundaryFixture.class).order(710, 6);
        fixture.payment(710);
        fixture.rent(710);
        var result = reconcile(710, "");
        assertEquals(1, result.differences());
        var work = service.list(0, result.batchId(), 1L).get(0);
        assertEquals("ORDER-710", work.number());
        assertEquals(-10000L, work.amount());
        assertEquals("支付单 710 分项 1", fixture.sourceTrace(result.batchId()));
    }

    @Test
    void successfulRefundMissingBothLedgerAndStatement() throws Exception {
        seed(711);
        fixture.succeeded(711);
        fixture.refundedItem(711);
        var result = reconcile(711, "T711,ORDER-711,1,10000,10000,CNY");
        assertEquals(1, result.differences());
        var work = service.list(0, result.batchId(), 1L).get(0);
        assertEquals("RT711", work.trade());
        assertEquals(200L, work.amount());
        assertEquals("退款单 711 分项 1", fixture.sourceTrace(result.batchId()));
    }

    @Test
    void paymentHeaderMismatch() throws Exception {
        seed(712);
        assertEquals(1, fixture.changePaymentTotal());
        var result = reconcile(712, "T712,ORDER-712,1,10000,10000,CNY");
        assertEquals(1, result.differences());
        assertEquals(-1L, service.list(0, result.batchId(), 1L).get(0).amount());
    }

    @Test
    void refundedPaymentBelongsToAnotherStore() throws Exception {
        seed(713);
        fixture.succeeded(713);
        fixture.refundedItem(713);
        fixture.refundedLedger(713);
        assertEquals(1, fixture.changePaymentStore());
        var result = reconcile(713, "T713,ORDER-713,1,10000,10000,CNY\nRT713,ORDER-713,1,-200,-200,CNY");
        assertTrue(service.list(0, result.batchId(), null).stream()
                .anyMatch(w -> "RT713".equals(w.trade()) && w.kind() == 5));
    }

    @Test
    void prematureImportCannotBlockFinalStatement() throws Exception {
        fixture.account(714);
        var error = assertThrows(ServiceException.class, () -> service.reconcile(714,
                LocalDate.now(ZoneOffset.UTC), 3, HEADER.getBytes(StandardCharsets.UTF_8)));
        assertEquals(ErrorCodeConstants.RECONCILIATION_DAY_OPEN.getCode(), error.getCode());
        assertEquals(0, fixture.batches(714));
    }

    @Test
    void rollbackAfterPairedPost() {
        var charges = charges(715, 3000);
        var review = review(charges, 715);
        charges.approve(review, ApprovalStageEnum.FINANCE);
        dispute(715, review.action());
        login(14);
        var invalid = new DepositChargeService.Review(1, 715, review.action(), " ");
        assertThrows(ServiceException.class, () -> charges.decide(invalid, true));
        assertEquals(0, fixture.entries(715, 5));
        assertEquals(3000, fixture.deducted(715));
        charges.decide(review, true);
        assertEquals(2, fixture.entries(715, 5));
        assertEquals(0, fixture.deducted(715));
    }

    @Test
    void visitAndIgnoredTenantDenied() {
        var user = (LoginUser) SecurityContextHolder.getContext().getAuthentication().getPrincipal();
        user.setVisitTenantId(9L);
        assertThrows(ServiceException.class, () -> service.list(0, null, null));
        user.setVisitTenantId(null);
        TenantContextHolder.setIgnore(true);
        assertThrows(ServiceException.class, () -> service.list(0, null, null));
    }

    @Test
    void refundTotalMustMatchAllocationsToTheCent() throws Exception {
        seed(816);
        fixture.succeeded(816);
        fixture.refundedItem(816);
        fixture.refundedLedger(816);
        assertEquals(1, fixture.changeRefundTotal(816));
        var result = reconcile(816, "T816,ORDER-816,1,10000,10000,CNY\nRT816,ORDER-816,1,-200,-200,CNY");
        assertEquals(1, result.differences());
        var work = service.list(0, result.batchId(), 1L).get(0);
        assertEquals("RT816", work.trade());
        assertEquals(1, work.amount());
    }

    @Test
    void independentChannelAndBankErrorsRemainVisible() throws Exception {
        seed(717);
        var result = reconcile(717, "T717,ORDER-717,1,9999,9998,CNY");
        assertEquals(List.of(-1L, -2L), service.list(0, result.batchId(), 1L).stream()
                .map(ReconciliationService.Work::amount).toList());
    }

    @Test
    void closedDayWithoutTransactionsMayBeEmpty() throws Exception {
        fixture.account(718);
        assertEquals(0, reconcile(718, "").differences());
    }

    @Test
    void revokedFirstReviewerCannotAuthorizeDeduction() {
        var charges = charges(920, 3000);
        var review = review(charges, 920);
        when(reviewers.authorized(12, null, ApprovalStageEnum.FIRST, true)).thenReturn(false);
        assertThrows(ServiceException.class, () -> charges.approve(review, ApprovalStageEnum.FINANCE));
        assertEquals(0, fixture.entries(920, 3));
        charges.approve(review, ApprovalStageEnum.FIRST);
        login(14);
        charges.approve(review, ApprovalStageEnum.FINANCE);
        assertEquals(2, fixture.entries(920, 3));
    }

    @Test
    void mismatchedStoreHiddenFromBothReviewQueuesAndApproval() {
        seed(930);
        fixture.historical(930);
        var reviews = session.getMapper(RentalReviewMapper.class);
        var refunds = session.getMapper(RentalRefundMapper.class);
        assertEquals(1, refunds.lockApprovable(8, 1, 930, 11).size());
        assertEquals(1, fixture.moveRefund(930));
        for (long store : List.of(1L, 2L)) {
            assertTrue(reviews.selectReviews(8L, store, 929L, "REFUND").stream().noneMatch(row -> row.id() == 930));
            assertTrue(refunds.lockApprovable(8, store, 930, 11).isEmpty());
        }
    }

    @Test
    void staleRefundStateCannotOverwriteProcessing() {
        seed(960);
        fixture.historical(960);
        var mapper = session.getMapper(RentalRefundMapper.class);
        var refund = mapper.selectById(960L);
        refund.setStatus(RefundStatusEnum.PROCESSING.getStatus());
        assertEquals(1, mapper.updateIntent(refund, RefundStatusEnum.APPROVED.getStatus()));
        refund.setStatus(RefundStatusEnum.FAILED.getStatus());
        assertEquals(0, mapper.updateIntent(refund, RefundStatusEnum.APPROVED.getStatus()));
        assertEquals(RefundStatusEnum.PROCESSING.getStatus(), mapper.selectById(960L).getStatus());
    }

    @Test
    void depositAccountRequiresDepositInDatabase() {
        seed(970);
        var error = assertThrows(DataAccessException.class, () -> fixture.misclassifyRent(970));
        assertTrue(error.getMostSpecificCause().getMessage().contains("ck_fin_payment_item_account"));
        var order = new RefundAllocationApi.OrderRef(8, 970, 1);
        assertThrows(ServiceException.class, () -> refunds.request(order, null, 1L, null, 0, 10000));
    }

    @Test
    void missingLedgerWithStatementRetainsOriginalOrder() throws Exception {
        fixture.account(980);
        session.getMapper(OrderBoundaryFixture.class).order(980, 6);
        fixture.payment(980);
        fixture.rent(980);
        var result = reconcile(980, "T980,ORDER-980,1,10000,10000,CNY");
        var work = service.list(0, result.batchId(), 1L).get(0);
        assertEquals("ORDER-980", work.number());
        assertNull(work.ledger());
        assertEquals("支付单 980 分项 1", fixture.sourceTrace(result.batchId()));
    }

    @Test
    void malformedHistoricalDepositFailsBeforeReservation() {
        var mapper = mock(RefundAllocationMapper.class);
        var source = new RefundAllocationMapper.Source(971, 1, 971, 3, null, 10000, 0);
        when(mapper.lockSources(8, 971, 1)).thenReturn(List.of(source));
        var allocation = new RefundAllocationServiceImpl(mapper);
        var order = new RefundAllocationApi.OrderRef(8, 971, 1);
        var error = assertThrows(ServiceException.class, () -> allocation.request(order, null, 1L, null, 0, 10000));
        assertEquals(ErrorCodeConstants.REFUND_ACCOUNT_INVALID.getCode(), error.getCode());
        verify(mapper).lockSources(8, 971, 1);
        verifyNoMoreInteractions(mapper);
    }

    @Test
    void latePostingAndSupplementRemainAuditable() throws Exception {
        long account = 810;
        fixture.account(account);
        var batch = reconcile(account, "").batchId();
        session.getMapper(OrderBoundaryFixture.class).order(account, 6);
        fixture.payment(account);
        fixture.rent(account);
        fixture.ledger(account);
        assertTrue(service.pendingBatches(0).contains(batch));
        assertEquals(1, service.recheck(batch));
        assertEquals(0, service.recheck(batch));
        assertFalse(service.pendingBatches(0).contains(batch));
        var work = service.list(0, batch, null);
        assertEquals(1, work.size());
        assertEquals(-10000, work.get(0).amount());
        var content = (HEADER + "T810,ORDER-810,1,10000,10000,CNY").getBytes(StandardCharsets.UTF_8);
        assertEquals(0, service.supplement(batch, content).differences());
        assertThrows(ServiceException.class, () -> service.supplement(batch, content));
        assertEquals(1, service.list(0, batch, null).size());
        assertEquals(1, fixture.batches(account));
        assertThrows(ServiceException.class, () -> reconcile(account, ""));
    }

    @Test
    void lateStatementCannotAutoMatchOrCrossTenant() throws Exception {
        fixture.account(811);
        var batch = reconcile(811, "").batchId();
        var content = (HEADER + "T811,ORDER-811,1,10000,10000,CNY").getBytes(StandardCharsets.UTF_8);
        assertEquals(1, service.supplement(batch, content).differences());
        assertThrows(ServiceException.class, () -> service.supplement(batch, content));
        assertEquals(1, service.list(0, batch, null).size());
        TenantContextHolder.setTenantId(9L);
        assertThrows(ServiceException.class, () -> service.recheck(batch));
        assertThrows(ServiceException.class, () -> service.supplement(batch, content));
    }

    @Test
    void refundArrivingAfterMatchedReceiptIsFlaggedOnce() throws Exception {
        seed(812);
        long batch = reconcile(812, "T812,ORDER-812,1,10000,10000,CNY").batchId();
        fixture.succeeded(812);
        fixture.refundedItem(812);
        fixture.refundedLedger(812);
        assertEquals(1, service.recheck(batch));
        assertEquals(0, service.recheck(batch));
        var work = service.list(0, batch, null);
        assertEquals(1, work.size());
        assertEquals(200, work.get(0).amount());
        assertEquals("RT812", work.get(0).trade());
    }

    @Test
    void originalMissingLedgerIsNotSilentlyResolvedOnArrival() throws Exception {
        fixture.account(813);
        long batch = reconcile(813, "T813,ORDER-813,1,10000,10000,CNY").batchId();
        session.getMapper(OrderBoundaryFixture.class).order(813, 6);
        fixture.payment(813);
        fixture.rent(813);
        fixture.ledger(813);
        assertEquals(0, service.recheck(batch));
        assertFalse(service.pendingBatches(0).contains(batch));
        assertEquals(1, service.list(0, batch, null).size());
    }

    @Test
    void privateFileJoinsCallerAndRollsBackOnCheckedFailure() {
        var mapper = session.getMapper(PrivateFileMapper.class);
        var metadata = transactional(new PrivateFileServiceImpl(mapper,
                session.getMapper(PrivateFileLinkMapper.class)), PrivateFileApi.class, manager);
        assertThrows(IllegalTransactionStateException.class, () ->
                metadata.save(8, "8/statement/no-tx", "text/csv", new byte[32], 1));
        var caller = transactional(new ArchiveCaller(metadata), ArchiveCaller.class, manager);
        long[] key = new long[1];
        assertThrows(IOException.class, () -> caller.archive(key));
        assertTrue(key[0] > 0);
        assertNull(mapper.selectById(key[0]));
    }

    static class ArchiveCaller {

        private final PrivateFileApi metadata;

        ArchiveCaller(PrivateFileApi metadata) {
            this.metadata = metadata;
        }

        @Transactional(rollbackFor = Exception.class)
        public void archive(long[] key) throws IOException {
            key[0] = metadata.save(8, "8/statement/rollback", "text/csv", new byte[32], 1);
            throw new IOException("模拟归档失败");
        }
    }

    @Test
    void changedBankEvidenceUsesOriginalLedgerAndUploaderCannotResolve() throws Exception {
        seed(814);
        long batch = reconcile(814, "T814,ORDER-814,1,10000,10000,CNY").batchId();
        login(12);
        var content = (HEADER + "T814,ORDER-814,1,10000,9999,CNY").getBytes(StandardCharsets.UTF_8);
        assertEquals(1, service.supplement(batch, content).differences());
        var work = service.list(0, batch, null).get(0);
        assertEquals(-1, work.amount());
        assertNotNull(work.ledger());
        login(13);
        service.propose(work.id(), "核对更正文件");
        login(12);
        assertThrows(ServiceException.class, () -> service.resolve(work.id(), "上传人不可自审"));
        login(14);
        service.resolve(work.id(), "复核更正文件");
    }


    @Test
    void latePaymentWithoutLedgerAndWrongTotalCreatesBothTasksOnce() throws Exception {
        long account = 830;
        fixture.account(account);
        long batch = reconcile(account, "").batchId();
        session.getMapper(OrderBoundaryFixture.class).order(account, 6);
        fixture.payment(account);
        fixture.rent(account);
        assertEquals(1, fixture.reduceLine(account));
        assertTrue(service.pendingBatches(0).contains(batch));
        assertEquals(2, service.recheck(batch));
        assertEquals(0, service.recheck(batch));
        assertFalse(service.pendingBatches(0).contains(batch));
        var rows = service.list(0, batch, null);
        assertEquals(2, rows.size());
        assertTrue(rows.stream().anyMatch(row -> row.amount() == -100));
        assertTrue(rows.stream().anyMatch(row -> row.amount() == -9900));
    }

    @Test
    void lateRefundMissingLedgerStaysVisible() throws Exception {
        seed(831);
        long batch = reconcile(831, "T831,ORDER-831,1,10000,10000,CNY").batchId();
        fixture.succeeded(831);
        fixture.refundedItem(831);
        assertTrue(service.pendingBatches(0).contains(batch));
        assertEquals(1, service.recheck(batch));
        assertEquals(200L, service.list(0, batch, null).get(0).amount());
        assertFalse(service.pendingBatches(0).contains(batch));
    }

    @Test
    void supplementInvalidatesProposalAndExposesChangedAmounts() throws Exception {
        seed(832);
        long batch = reconcile(832, "T832,ORDER-832,1,10000,9999,CNY").batchId();
        long id = service.list(0, batch, null).get(0).id();
        login(12);
        service.propose(id, "原处置依据");
        login(13);
        service.supplement(batch, (HEADER + "T832,ORDER-832,1,10000,9800,CNY").getBytes(StandardCharsets.UTF_8));
        login(14);
        assertThrows(ServiceException.class, () -> service.resolve(id, "不应沿用旧意见"));
        var row = service.list(0, batch, null).get(0);
        assertEquals(1, row.status());
        assertEquals(9999L, row.bank());
        assertEquals(9800L, row.latestBank());
        assertEquals(java.math.BigInteger.valueOf(-200), row.latestBankDifference());
        assertEquals(java.math.BigInteger.ZERO, row.latestProviderDifference());
        assertNotNull(row.evidenceId());
        login(12);
        service.propose(id, "已核查更正文件");
        login(13);
        assertThrows(ServiceException.class, () -> service.resolve(id, "上传人回避"));
        login(14);
        service.resolve(id, "核销新差额");
    }


    @Test
    void priorMissingLedgerKeepsOneTaskAndLatePostingRequiresFreshProposal() throws Exception {
        fixture.account(833);
        session.getMapper(OrderBoundaryFixture.class).order(833, 6);
        fixture.payment(833);
        fixture.rent(833);
        long batch = reconcile(833, "").batchId();
        assertEquals(1, fixture.simulateLegacyTrace(batch));
        assertTrue(service.pendingBatches(0).contains(batch));
        assertEquals(0, service.recheck(batch));
        assertFalse(service.pendingBatches(0).contains(batch));
        var rows = service.list(0, batch, null);
        assertEquals(1, rows.size());
        login(12);
        service.propose(rows.get(0).id(), "复查历史凭据");
        fixture.ledger(833);
        assertEquals(0, service.recheck(batch));
        login(13);
        assertThrows(ServiceException.class, () -> service.resolve(rows.get(0).id(), "迟到证据须重审"));
        var latest = service.list(0, batch, null).get(0);
        assertEquals(1, latest.status());
        assertEquals(10000L, latest.latePlatform());
    }

}
