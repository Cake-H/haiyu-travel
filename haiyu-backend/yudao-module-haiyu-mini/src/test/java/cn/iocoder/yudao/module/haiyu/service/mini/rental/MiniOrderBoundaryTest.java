package cn.iocoder.yudao.module.haiyu.service.mini.rental;

import cn.iocoder.yudao.framework.common.exception.ServiceException;
import cn.iocoder.yudao.framework.tenant.core.context.TenantContextHolder;
import cn.iocoder.yudao.module.haiyu.api.finance.CreditDepositApi;
import cn.iocoder.yudao.module.haiyu.api.finance.OrderRefundAllocationApi;
import cn.iocoder.yudao.module.haiyu.api.fulfillment.ContractSigningApi;
import cn.iocoder.yudao.module.haiyu.api.integration.MiniRequestApi.Work;
import cn.iocoder.yudao.module.haiyu.api.rental.RentalChangeApi;
import cn.iocoder.yudao.module.haiyu.dal.mysql.finance.CreditCallbackMapper;
import cn.iocoder.yudao.module.haiyu.dal.mysql.finance.CreditDepositMapper;
import cn.iocoder.yudao.module.haiyu.dal.mysql.finance.RefundAllocationMapper;
import cn.iocoder.yudao.module.haiyu.dal.mysql.fulfillment.AgreementCallbackMapper;
import cn.iocoder.yudao.module.haiyu.dal.mysql.fulfillment.ContractSigningMapper;
import cn.iocoder.yudao.module.haiyu.dal.mysql.rental.RentalBookingMapper;
import cn.iocoder.yudao.module.haiyu.dal.mysql.rental.RentalChangeMapper;
import cn.iocoder.yudao.module.haiyu.dal.mysql.rental.RentalOrderStateMapper;
import cn.iocoder.yudao.module.haiyu.service.finance.CreditDepositServiceImpl;
import cn.iocoder.yudao.module.haiyu.service.finance.OrderRefundAllocationServiceImpl;
import cn.iocoder.yudao.module.haiyu.service.fulfillment.ContractSigningServiceImpl;
import cn.iocoder.yudao.module.haiyu.service.rental.RentalChangeServiceImpl;
import cn.iocoder.yudao.module.haiyu.service.rental.RentalOrderStateService;
import cn.iocoder.yudao.module.haiyu.service.rental.RentalOrderStateServiceImpl;
import cn.iocoder.yudao.module.haiyu.support.MiniMapperFixture;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.mybatis.spring.SqlSessionTemplate;
import org.springframework.jdbc.datasource.DataSourceTransactionManager;
import org.springframework.jdbc.datasource.DriverManagerDataSource;
import org.springframework.transaction.TransactionDefinition;
import org.springframework.transaction.support.TransactionTemplate;

import java.util.concurrent.CountDownLatch;
import java.util.concurrent.Executors;
import java.util.concurrent.TimeUnit;

import static cn.iocoder.yudao.module.haiyu.support.MiniMapperFixture.transactional;
import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.Mockito.mock;

/** 独立 MySQL 库验证订单写入边界，不依赖报价到结算场景的执行顺序。 */
class MiniOrderBoundaryTest {

    private TransactionTemplate tx;
    private SqlSessionTemplate session;
    private OrderBoundaryFixture fixture;
    private MiniScenarioMapper counts;
    private RentalOrderStateService states;
    private CreditDepositApi credits;
    private ContractSigningApi contracts;

    @BeforeEach
    void setup() throws Exception {
        TenantContextHolder.setTenantId(8L);
        var db = new DriverManagerDataSource("jdbc:mysql://127.0.0.1:" + System.getenv("MINI_MYSQL_TEST_PORT")
                + "/haiyu_order_test?useSSL=false&allowPublicKeyRetrieval=true", "root", System.getenv("MYSQL_PWD"));
        var manager = new DataSourceTransactionManager(db);
        tx = new TransactionTemplate(manager);
        tx.setIsolationLevel(TransactionDefinition.ISOLATION_READ_COMMITTED);
        session = MiniMapperFixture.session(db);
        session.getConfiguration().addMapper(OrderBoundaryFixture.class);
        session.getConfiguration().addMapper(MiniScenarioMapper.class);
        fixture = session.getMapper(OrderBoundaryFixture.class);
        counts = session.getMapper(MiniScenarioMapper.class);
        states = transactional(new RentalOrderStateServiceImpl(session.getMapper(RentalOrderStateMapper.class)),
                RentalOrderStateService.class, manager);
        credits = transactional(new CreditDepositServiceImpl(session.getMapper(CreditDepositMapper.class),
                session.getMapper(CreditCallbackMapper.class), states), CreditDepositApi.class, manager);
        contracts = transactional(new ContractSigningServiceImpl(session.getMapper(ContractSigningMapper.class),
                session.getMapper(AgreementCallbackMapper.class)), ContractSigningApi.class, manager);
    }

    @AfterEach
    void clear() {
        TenantContextHolder.clear();
    }

    @Test
    void repeatFreezeChangesCashAndVersionOnlyOnce() {
        long id = 101;
        prepareCredit(id);
        freeze(id);
        freeze(id);
        assertEquals(10000L, fixture.amount(id));
        assertEquals(1, fixture.actions(id));
        assertEquals(1, counts.orderEvents(id));
        assertEquals(1, counts.orderFlows(id));
        assertThrows(ServiceException.class,
                () -> tx.executeWithoutResult(s -> states.deductCreditDeposit(8, id, 0, 1000)));
        assertEquals(10000L, fixture.amount(id));
        assertEquals(1, counts.orderEvents(id));
    }

    @Test
    void paymentWinsAgainstFreeze() throws Exception {
        verifyCompetingFreeze(102, true);
    }

    @Test
    void cancellationWinsAgainstFreeze() throws Exception {
        verifyCompetingFreeze(103, false);
    }

    private void prepareCredit(long id) {
        fixture.order(id, 1);
        fixture.deposit(id, 1);
        fixture.credit(id);
    }

    private void freeze(long id) {
        var work = new Work(8, 11, id, "CR-" + id, "CREDIT", 4, null, null, 3L);
        tx.executeWithoutResult(s -> credits.freeze(work, 3, "AUTH-" + id, 20000));
    }

    /** 先锁住主单，在第二个连接上启动冻结，主事务提交后冻结必须重新判断。 */
    private void verifyCompetingFreeze(long id, boolean payment) throws Exception {
        prepareCredit(id);
        var executor = Executors.newSingleThreadExecutor();
        var started = new CountDownLatch(1);
        try {
            var competing = tx.execute(s -> {
                int version = states.lockVersion(8, id, 1);
                var future = executor.submit(() -> {
                    TenantContextHolder.setTenantId(8L);
                    try {
                        tx.executeWithoutResult(other -> {
                            started.countDown();
                            freeze(id);
                        });
                    } finally {
                        TenantContextHolder.clear();
                    }
                });
                assertTrue(assertDoesNotThrow(() -> started.await(10, TimeUnit.SECONDS)));
                if (payment) {
                    states.paid(8, id, 40000);
                } else {
                    assertEquals(1, session.getMapper(RentalBookingMapper.class).cancel(8L, id, 1, 1, version));
                    states.record(8, id, 1, 8, 11L, 2, "客户取消");
                }
                return future;
            });
            var failure = assertThrows(java.util.concurrent.ExecutionException.class,
                    () -> competing.get(15, TimeUnit.SECONDS));
            assertInstanceOf(ServiceException.class, failure.getCause());
            assertEquals(30000L, fixture.amount(id));
            assertEquals(0, fixture.actions(id));
            assertEquals(1, counts.orderEvents(id));
        } finally {
            executor.shutdownNow();
        }
    }

    @Test
    void earlierContractWithoutSignedAmendmentCannotBeVoided() {
        long id = 104;
        fixture.order(id, 2);
        fixture.change(id, 2);
        fixture.contract(id, 1);
        assertThrows(ServiceException.class, () -> tx.execute(s -> lockContract(id, true)));
        assertEquals(3, fixture.signed(id));
    }

    @Test
    void currentContractRequiresMatchingActionAndReference() {
        long id = 105;
        fixture.order(id, 2);
        fixture.change(id, 2);
        fixture.contract(id, 2);
        assertThrows(ServiceException.class, () -> tx.execute(s -> lockContract(id, false)));
        assertThrows(ServiceException.class, () -> tx.execute(s ->
                contracts.lockAgreement(id, "C-" + id, 3, "OLD", 0, true)));
        tx.executeWithoutResult(s -> contracts.voidContract(lockContract(id, true)));
        assertEquals(5, fixture.signed(id));
        assertThrows(ServiceException.class, () -> tx.execute(s -> lockContract(id, true)));
    }

    private ContractSigningApi.Agreement lockContract(long id, boolean cancel) {
        return contracts.lockAgreement(id, "C-" + id, 3, "REF-" + id, 0, cancel);
    }

    @Test
    void submittedRefundPreventsDecline() {
        long id = 106;
        fixture.order(id, 2);
        fixture.change(id, 1);
        fixture.refund(id, 2);
        assertThrows(ServiceException.class, () -> decline(id));
        assertEquals(1, fixture.changeStatus(id));
        assertEquals(2, fixture.refundStatus(id));
    }

    @Test
    void missingDepositActionRollsBackDecline() {
        long id = 107;
        fixture.order(id, 2);
        fixture.change(id, 1);
        fixture.refund(id, 1);
        fixture.deposit(id, 3);
        fixture.paymentItem(id);
        var refunds = session.getMapper(RefundAllocationMapper.class);
        assertEquals(1, refunds.insertItem(8, id, id, 20000));
        var failure = assertThrows(ServiceException.class, () -> decline(id));
        assertTrue(failure.getMessage().contains("押金预留"));
        assertEquals(1, fixture.changeStatus(id));
        assertEquals(1, fixture.refundStatus(id));
        assertEquals(1, refunds.insertAction(8, id, id, 20000));
        decline(id);
        assertEquals(4, fixture.changeStatus(id));
        assertEquals(6, fixture.refundStatus(id));
    }

    private void decline(long id) {
        var refunds = transactional(new OrderRefundAllocationServiceImpl(mock(),
                session.getMapper(RefundAllocationMapper.class)), OrderRefundAllocationApi.class, tx.getTransactionManager());
        var changes = new RentalChangeServiceImpl(mock(), states, session.getMapper(RentalChangeMapper.class),
                mock(), mock(), mock(), mock(), mock(), mock(), mock(), refunds, contracts, mock());
        transactional(changes, RentalChangeApi.class, tx.getTransactionManager()).decline(8, id, 1);
    }
}
