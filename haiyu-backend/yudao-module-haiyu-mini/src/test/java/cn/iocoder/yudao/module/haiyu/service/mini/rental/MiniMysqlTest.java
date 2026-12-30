package cn.iocoder.yudao.module.haiyu.service.mini.rental;

import cn.iocoder.yudao.module.haiyu.service.finance.RefundApprovalServiceImpl;
import cn.iocoder.yudao.module.haiyu.service.finance.FinanceReviewer;
import cn.iocoder.yudao.module.haiyu.enums.finance.ApprovalStageEnum;
import cn.iocoder.yudao.framework.security.core.util.SecurityFrameworkUtils;
import cn.iocoder.yudao.framework.common.biz.system.permission.dto.DeptDataPermissionRespDTO;
import cn.iocoder.yudao.framework.common.enums.UserTypeEnum;
import cn.iocoder.yudao.framework.common.exception.ServiceException;
import cn.iocoder.yudao.framework.security.core.LoginUser;
import cn.iocoder.yudao.framework.tenant.core.context.TenantContextHolder;
import cn.iocoder.yudao.module.haiyu.api.customer.CustomerAccessApi;
import cn.iocoder.yudao.module.haiyu.api.customer.CustomerCareApi;
import cn.iocoder.yudao.module.haiyu.api.customer.CustomerCenterApi;
import cn.iocoder.yudao.module.haiyu.api.customer.CustomerIdentityApi;
import cn.iocoder.yudao.module.haiyu.api.customer.CustomerProfileApi;
import cn.iocoder.yudao.module.haiyu.api.customer.CustomerRequestApi;
import cn.iocoder.yudao.module.haiyu.api.finance.CreditDepositApi;
import cn.iocoder.yudao.module.haiyu.api.finance.OrderRefundAllocationApi;
import cn.iocoder.yudao.module.haiyu.api.finance.PaymentRecoveryApi;
import cn.iocoder.yudao.module.haiyu.api.finance.RefundIntentApi;
import cn.iocoder.yudao.module.haiyu.api.finance.RentalInvoiceApi;
import cn.iocoder.yudao.module.haiyu.api.fulfillment.ContractDispatchApi;
import cn.iocoder.yudao.module.haiyu.api.fulfillment.ContractSigningApi;
import cn.iocoder.yudao.module.haiyu.api.fulfillment.DeliveryFeeApi;
import cn.iocoder.yudao.module.haiyu.api.fulfillment.PrivateEvidenceApi;
import cn.iocoder.yudao.module.haiyu.api.fulfillment.PrivateFileApi;
import cn.iocoder.yudao.module.haiyu.api.fulfillment.RentalHandoverApi;
import cn.iocoder.yudao.module.haiyu.api.integration.ChannelCallbackApi;
import cn.iocoder.yudao.module.haiyu.api.integration.ChannelResourceApi;
import cn.iocoder.yudao.module.haiyu.api.integration.DispatchLeaseApi;
import cn.iocoder.yudao.module.haiyu.api.integration.MessageReceiptApi;
import cn.iocoder.yudao.module.haiyu.api.integration.MiniRequestApi;
import cn.iocoder.yudao.module.haiyu.api.integration.ProviderQueueApi;
import cn.iocoder.yudao.module.haiyu.api.rental.FleetOperationApi;
import cn.iocoder.yudao.module.haiyu.api.rental.FleetTransferApi;
import cn.iocoder.yudao.module.haiyu.api.rental.RentalChangeApi;
import cn.iocoder.yudao.module.haiyu.api.rental.RentalOfferApi;
import cn.iocoder.yudao.module.haiyu.api.rental.RentalOrderQueryApi;
import cn.iocoder.yudao.module.haiyu.api.rental.RentalReservationApi;
import cn.iocoder.yudao.module.haiyu.api.rental.RentalReviewApi;
import cn.iocoder.yudao.module.haiyu.api.rental.dto.RentalForms;
import cn.iocoder.yudao.module.haiyu.convert.rental.RentalStoreConvert;
import cn.iocoder.yudao.module.haiyu.dal.mysql.customer.CustomerCareMapper;
import cn.iocoder.yudao.module.haiyu.dal.mysql.customer.CustomerCenterMapper;
import cn.iocoder.yudao.module.haiyu.dal.mysql.customer.CustomerIdentityMapper;
import cn.iocoder.yudao.module.haiyu.dal.mysql.customer.CustomerProfileMapper;
import cn.iocoder.yudao.module.haiyu.dal.mysql.customer.CustomerRequestMapper;
import cn.iocoder.yudao.module.haiyu.dal.mysql.customer.MiniStaffMapper;
import cn.iocoder.yudao.module.haiyu.dal.mysql.finance.CreditCallbackMapper;
import cn.iocoder.yudao.module.haiyu.dal.mysql.finance.CreditDepositMapper;
import cn.iocoder.yudao.module.haiyu.dal.mysql.finance.PaymentRecoveryMapper;
import cn.iocoder.yudao.module.haiyu.dal.mysql.finance.RefundAllocationMapper;
import cn.iocoder.yudao.module.haiyu.dal.mysql.finance.RentalInvoiceMapper;
import cn.iocoder.yudao.module.haiyu.dal.mysql.finance.RentalPaymentMapper;
import cn.iocoder.yudao.module.haiyu.dal.mysql.finance.RentalRefundMapper;
import cn.iocoder.yudao.module.haiyu.dal.mysql.finance.SettlementPostingMapper;
import cn.iocoder.yudao.module.haiyu.dal.mysql.fulfillment.AgreementCallbackMapper;
import cn.iocoder.yudao.module.haiyu.dal.mysql.fulfillment.ContractDispatchMapper;
import cn.iocoder.yudao.module.haiyu.dal.mysql.fulfillment.ContractSigningMapper;
import cn.iocoder.yudao.module.haiyu.dal.mysql.fulfillment.DeliveryFeeMapper;
import cn.iocoder.yudao.module.haiyu.dal.mysql.fulfillment.FulfillmentTaskMapper;
import cn.iocoder.yudao.module.haiyu.dal.mysql.fulfillment.PrivateFileLinkMapper;
import cn.iocoder.yudao.module.haiyu.dal.mysql.fulfillment.PrivateFileMapper;
import cn.iocoder.yudao.module.haiyu.dal.mysql.fulfillment.RentalHandoverMapper;
import cn.iocoder.yudao.module.haiyu.dal.mysql.integration.ChannelReceiptMapper;
import cn.iocoder.yudao.module.haiyu.dal.mysql.integration.ChannelResourceMapper;
import cn.iocoder.yudao.module.haiyu.dal.mysql.integration.ChannelTaskMapper;
import cn.iocoder.yudao.module.haiyu.dal.mysql.integration.EventOutboxMapper;
import cn.iocoder.yudao.module.haiyu.dal.mysql.integration.MiniRequestMapper;
import cn.iocoder.yudao.module.haiyu.dal.mysql.integration.ProviderDispatchMapper;
import cn.iocoder.yudao.module.haiyu.dal.mysql.integration.ProviderQueueMapper;
import cn.iocoder.yudao.module.haiyu.dal.mysql.rental.FleetOperationMapper;
import cn.iocoder.yudao.module.haiyu.dal.mysql.rental.OrderAccessMapper;
import cn.iocoder.yudao.module.haiyu.dal.mysql.rental.RentalBookingMapper;
import cn.iocoder.yudao.module.haiyu.dal.mysql.rental.RentalCatalogMapper;
import cn.iocoder.yudao.module.haiyu.dal.mysql.rental.RentalChangeMapper;
import cn.iocoder.yudao.module.haiyu.dal.mysql.rental.RentalOfferMapper;
import cn.iocoder.yudao.module.haiyu.dal.mysql.rental.RentalOrderQueryMapper;
import cn.iocoder.yudao.module.haiyu.dal.mysql.rental.RentalOrderStateMapper;
import cn.iocoder.yudao.module.haiyu.dal.mysql.rental.RentalPriceMapper;
import cn.iocoder.yudao.module.haiyu.dal.mysql.rental.RentalReservationMapper;
import cn.iocoder.yudao.module.haiyu.dal.mysql.rental.RentalReviewMapper;
import cn.iocoder.yudao.module.haiyu.dal.mysql.rental.RentalStockMapper;
import cn.iocoder.yudao.module.haiyu.enums.integration.MessageState;
import cn.iocoder.yudao.module.haiyu.job.integration.ReceiptOutboxJob;
import cn.iocoder.yudao.module.haiyu.service.customer.AssistedCustomerServiceImpl;
import cn.iocoder.yudao.module.haiyu.service.customer.CustomerAccessServiceImpl;
import cn.iocoder.yudao.module.haiyu.service.customer.CustomerCareServiceImpl;
import cn.iocoder.yudao.module.haiyu.service.customer.CustomerCenterServiceImpl;
import cn.iocoder.yudao.module.haiyu.service.customer.CustomerIdentityServiceImpl;
import cn.iocoder.yudao.module.haiyu.service.customer.CustomerPrivacyServiceImpl;
import cn.iocoder.yudao.module.haiyu.service.customer.CustomerProfileServiceImpl;
import cn.iocoder.yudao.module.haiyu.service.customer.CustomerRequestServiceImpl;
import cn.iocoder.yudao.module.haiyu.service.customer.StoreStaffServiceImpl;
import cn.iocoder.yudao.module.haiyu.service.finance.CreditDepositServiceImpl;
import cn.iocoder.yudao.module.haiyu.service.finance.OrderRefundAllocationServiceImpl;
import cn.iocoder.yudao.module.haiyu.service.finance.PaymentRecoveryServiceImpl;
import cn.iocoder.yudao.module.haiyu.service.finance.RefundAllocationServiceImpl;
import cn.iocoder.yudao.module.haiyu.service.finance.RefundIntentServiceImpl;
import cn.iocoder.yudao.module.haiyu.service.finance.RentalInvoiceServiceImpl;
import cn.iocoder.yudao.module.haiyu.service.finance.RentalPaymentServiceImpl;
import cn.iocoder.yudao.module.haiyu.service.finance.RentalRefundServiceImpl;
import cn.iocoder.yudao.module.haiyu.service.finance.SettlementPostingServiceImpl;
import cn.iocoder.yudao.module.haiyu.service.fulfillment.ContractDispatchServiceImpl;
import cn.iocoder.yudao.module.haiyu.service.fulfillment.ContractSigningServiceImpl;
import cn.iocoder.yudao.module.haiyu.service.fulfillment.DeliveryFeeServiceImpl;
import cn.iocoder.yudao.module.haiyu.service.fulfillment.FulfillmentReviewServiceImpl;
import cn.iocoder.yudao.module.haiyu.service.fulfillment.FulfillmentTaskServiceImpl;
import cn.iocoder.yudao.module.haiyu.service.fulfillment.PrivateEvidenceServiceImpl;
import cn.iocoder.yudao.module.haiyu.service.fulfillment.PrivateFileServiceImpl;
import cn.iocoder.yudao.module.haiyu.service.fulfillment.RentalHandoverServiceImpl;
import cn.iocoder.yudao.module.haiyu.service.integration.ChannelCallbackServiceImpl;
import cn.iocoder.yudao.module.haiyu.service.integration.ChannelResourceServiceImpl;
import cn.iocoder.yudao.module.haiyu.service.integration.ChannelTaskServiceImpl;
import cn.iocoder.yudao.module.haiyu.service.integration.DispatchLeaseServiceImpl;
import cn.iocoder.yudao.module.haiyu.service.integration.MessageReceiptServiceImpl;
import cn.iocoder.yudao.module.haiyu.service.integration.MiniRequestServiceImpl;
import cn.iocoder.yudao.module.haiyu.service.integration.ProviderQueueServiceImpl;
import cn.iocoder.yudao.module.haiyu.service.integration.ReceiptOutboxService;
import cn.iocoder.yudao.module.haiyu.service.integration.ReceiptOutboxServiceImpl;
import cn.iocoder.yudao.module.haiyu.service.mini.customer.MiniIdentityService;
import cn.iocoder.yudao.module.haiyu.service.mini.finance.MiniPaymentService;
import cn.iocoder.yudao.module.haiyu.api.finance.RentalSettlementApi;
import cn.iocoder.yudao.module.haiyu.dal.mysql.finance.RentalSettlementMapper;
import cn.iocoder.yudao.module.haiyu.service.finance.RentalSettlementServiceImpl;
import cn.iocoder.yudao.module.haiyu.service.mini.fulfillment.MiniFileService;
import cn.iocoder.yudao.module.haiyu.service.mini.integration.ChannelReceiptService;
import cn.iocoder.yudao.module.haiyu.service.mini.integration.MiniProviderJob;
import cn.iocoder.yudao.module.haiyu.service.mini.integration.MiniProviderService;
import cn.iocoder.yudao.module.haiyu.service.mini.integration.MiniVendorHttp;
import cn.iocoder.yudao.module.haiyu.service.provider.ProviderAccountService.Provider;
import cn.iocoder.yudao.module.haiyu.service.provider.ProviderCredentials;
import cn.iocoder.yudao.module.haiyu.service.provider.ProviderRuntime;
import cn.iocoder.yudao.module.haiyu.service.rental.FleetOperationServiceImpl;
import cn.iocoder.yudao.module.haiyu.service.rental.FleetTransferServiceImpl;
import cn.iocoder.yudao.module.haiyu.service.rental.FleetVehicleServiceImpl;
import cn.iocoder.yudao.module.haiyu.service.rental.OrderAccessServiceImpl;
import cn.iocoder.yudao.module.haiyu.service.rental.RentalBookingService;
import cn.iocoder.yudao.module.haiyu.service.rental.RentalBookingServiceImpl;
import cn.iocoder.yudao.module.haiyu.service.rental.RentalCatalog;
import cn.iocoder.yudao.module.haiyu.service.rental.RentalChangeServiceImpl;
import cn.iocoder.yudao.module.haiyu.service.rental.RentalOfferServiceImpl;
import cn.iocoder.yudao.module.haiyu.service.rental.RentalOrderQueryServiceImpl;
import cn.iocoder.yudao.module.haiyu.service.rental.RentalOrderStateService;
import cn.iocoder.yudao.module.haiyu.service.rental.RentalOrderStateServiceImpl;
import cn.iocoder.yudao.module.haiyu.service.rental.RentalPricePlanServiceImpl;
import cn.iocoder.yudao.module.haiyu.service.rental.RentalPricing;
import cn.iocoder.yudao.module.haiyu.service.rental.RentalReservationServiceImpl;
import cn.iocoder.yudao.module.haiyu.service.rental.RentalReviewServiceImpl;
import cn.iocoder.yudao.module.haiyu.service.rental.RentalStockService;
import cn.iocoder.yudao.module.haiyu.service.rental.RentalStockServiceImpl;
import cn.iocoder.yudao.module.haiyu.service.store.StoreService;
import cn.iocoder.yudao.module.haiyu.support.MiniMapperFixture;
import cn.iocoder.yudao.module.member.api.user.MemberUserApi;
import cn.iocoder.yudao.module.member.api.user.dto.MemberUserRespDTO;
import cn.iocoder.yudao.module.pay.api.order.PayOrderApi;
import cn.iocoder.yudao.module.pay.api.order.dto.PayOrderRespDTO;
import cn.iocoder.yudao.module.pay.framework.pay.config.PayProperties;
import cn.iocoder.yudao.module.system.api.permission.PermissionApi;
import cn.iocoder.yudao.module.system.api.user.AdminUserApi;
import cn.iocoder.yudao.module.system.api.user.dto.AdminUserRespDTO;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.Tag;
import org.junit.jupiter.api.TestInfo;
import org.junit.jupiter.api.condition.EnabledIfEnvironmentVariable;
import org.springframework.jdbc.datasource.DataSourceTransactionManager;
import org.springframework.jdbc.datasource.DriverManagerDataSource;
import org.springframework.security.authentication.UsernamePasswordAuthenticationToken;
import org.springframework.security.core.context.SecurityContextHolder;
import org.springframework.dao.DuplicateKeyException;
import org.springframework.transaction.IllegalTransactionStateException;
import org.springframework.transaction.TransactionDefinition;
import org.springframework.transaction.support.TransactionTemplate;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.util.Base64;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.concurrent.CountDownLatch;
import java.util.concurrent.Executors;

import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.Mockito.*;

/** 仅由 scripts/test_mysql.py 在临时实例运行。外部会员和权限 API 用测试替身。 */
@EnabledIfEnvironmentVariable(named = "MINI_MYSQL_TEST_PORT", matches = "[0-9]+")
class MiniMysqlTest {
    private final LocalDate day = LocalDate.now().plusDays(5);
    private PermissionApi permissions;
    private StoreService stores;
    private RefundFixture payFixture;
    private PrivateFileApi metadata;
    private PaymentRecoveryApi recovery;
    private DispatchLeaseApi leases;
    private RentalRefundMapper refundMapper;
    private ChannelResourceApi channelResources;
    private ChannelResourceFixture devices;
    private CustomerCenterApi center;
    private CustomerProfileApi profiles;
    private CreditDepositApi creditDeposits;
    private ContractSigningApi contracts;
    private RentalInvoiceApi invoiceApi;
    private CustomerRequestApi customerRequests;
    private CustomerIdentityApi proofApi;
    private CenterFixture inbox;
    private ProviderQueueApi queue;
    private MiniRequestApi ledger;
    private ChannelCallbackApi callbacks;
    private ReceiptOutboxService outbox;
    private OutboxFixture events;
    private MessageReceiptApi messages;
    private AdminUserApi employees;
    private OrderRefundAllocationApi allocation;
    private ContractDispatchApi dispatchApi;
    private ChannelTaskServiceImpl channelTasks;
    private MiniScenarioMapper scenario;
    private RentalStockService stockService;
    private RentalOrderStateService stateService;
    private org.mybatis.spring.SqlSessionTemplate session;
    private RentalPaymentMapper paymentMapper;
    private SettlementPostingServiceImpl posting;
    private RentalReservationApi rental;
    private RentalOfferApi catalog;
    private RentalOrderQueryApi orders;
    private CustomerAccessApi access;
    private RentalBookingService bookings;
    private RentalPricing pricing;
    private TransactionTemplate tx;
    private RentalChangeApi changes;
    private MemberUserApi memberApi;
    private RentalReviewApi review;
    private cn.iocoder.yudao.module.haiyu.service.provider.ProviderRuntime runtime;

    private void login(long id) {
        TenantContextHolder.setTenantId(8L);
        var user = new LoginUser();
        user.setId(id);
        user.setTenantId(8L);
        user.setUserType(UserTypeEnum.MEMBER.getValue());
        SecurityContextHolder.getContext().setAuthentication(
                new UsernamePasswordAuthenticationToken(user, null, List.of()));
    }

    @AfterEach
    void closeScenario() {
        clear();
    }

    void clear() {
        TenantContextHolder.clear();
        SecurityContextHolder.clearContext();
    }

    @BeforeEach
    void setup(TestInfo info) throws Exception {
        String schema = info.getTags().contains("capacity") ? "haiyu_capacity_test" : "haiyu_dev";
        String port = System.getenv("MINI_MYSQL_TEST_PORT");
        String sessionZone = info.getTags().contains("capacity") ? "&sessionVariables=time_zone='%2B08:00'" : "";
        var db = new DriverManagerDataSource("jdbc:mysql://127.0.0.1:" + port
                + "/" + schema + "?useSSL=false&allowPublicKeyRetrieval=true" + sessionZone, "root", System.getenv("MYSQL_PWD"));
        tx = new TransactionTemplate(new DataSourceTransactionManager(db));
        tx.setIsolationLevel(TransactionDefinition.ISOLATION_READ_COMMITTED);
        login(11);
        employees = mock(AdminUserApi.class);
        var employee = new AdminUserRespDTO();
        employee.setStatus(0);
        when(employees.getUser(55L)).thenReturn(employee);
        permissions = mock(PermissionApi.class);
        when(permissions.hasAnyPermissions(55L, "haiyu:operations:order")).thenReturn(true);
        var scope = new DeptDataPermissionRespDTO();
        scope.setDeptIds(Set.of(10L));
        when(permissions.getDeptDataPermission(55L)).thenReturn(scope);
        session = MiniMapperFixture.session(db);
        stockService = MiniMapperFixture.transactional(new RentalStockServiceImpl(
                session.getMapper(RentalStockMapper.class)), RentalStockService.class, tx.getTransactionManager());
        stateService = MiniMapperFixture.transactional(new RentalOrderStateServiceImpl(
                session.getMapper(RentalOrderStateMapper.class)), RentalOrderStateService.class, tx.getTransactionManager());
        dispatchApi = new ContractDispatchServiceImpl(stateService, session.getMapper(ContractDispatchMapper.class));
        allocation = new OrderRefundAllocationServiceImpl(new RefundAllocationServiceImpl(
                session.getMapper(RefundAllocationMapper.class)), session.getMapper(RefundAllocationMapper.class));
        paymentMapper = session.getMapper(RentalPaymentMapper.class);
        posting = new SettlementPostingServiceImpl(stateService, session.getMapper(SettlementPostingMapper.class));
        session.getConfiguration().addMapper(MiniScenarioMapper.class);
        scenario = session.getMapper(MiniScenarioMapper.class);
        session.getConfiguration().addMapper(RefundFixture.class);
        session.getConfiguration().addMapper(ChannelResourceFixture.class);
        session.getConfiguration().addMapper(CenterFixture.class);
        inbox = session.getMapper(CenterFixture.class);
        devices = session.getMapper(ChannelResourceFixture.class);
        memberApi = mock(MemberUserApi.class);
        var member = new MemberUserRespDTO();
        member.setStatus(0);
        member.setMobile("13800000000");
        when(memberApi.getUser(anyLong())).thenReturn(member);
        var staff = new StoreStaffServiceImpl(session.getMapper(MiniStaffMapper.class), employees, permissions);
        access = new CustomerAccessServiceImpl(memberApi, null, staff);
        creditDeposits = MiniMapperFixture.transactional(new CreditDepositServiceImpl(
                session.getMapper(CreditDepositMapper.class), session.getMapper(CreditCallbackMapper.class), stateService), CreditDepositApi.class, tx.getTransactionManager());
        contracts = MiniMapperFixture.transactional(new ContractSigningServiceImpl(
                session.getMapper(ContractSigningMapper.class), session.getMapper(AgreementCallbackMapper.class)), ContractSigningApi.class, tx.getTransactionManager());
        invoiceApi = MiniMapperFixture.transactional(new RentalInvoiceServiceImpl(
                session.getMapper(RentalInvoiceMapper.class)), RentalInvoiceApi.class, tx.getTransactionManager());
        customerRequests = MiniMapperFixture.transactional(new CustomerRequestServiceImpl(
                session.getMapper(CustomerRequestMapper.class)), CustomerRequestApi.class, tx.getTransactionManager());
        proofApi = MiniMapperFixture.transactional(new CustomerIdentityServiceImpl(
                session.getMapper(CustomerIdentityMapper.class)), CustomerIdentityApi.class, tx.getTransactionManager());
        profiles = MiniMapperFixture.transactional(new CustomerProfileServiceImpl(
                session.getMapper(CustomerProfileMapper.class), staff), CustomerProfileApi.class, tx.getTransactionManager());
        center = MiniMapperFixture.transactional(new CustomerCenterServiceImpl(
                session.getMapper(CustomerCenterMapper.class), staff), CustomerCenterApi.class, tx.getTransactionManager());
        channelResources = new ChannelResourceServiceImpl(session.getMapper(ChannelResourceMapper.class), staff);
        metadata = MiniMapperFixture.transactional(new PrivateFileServiceImpl(session.getMapper(PrivateFileMapper.class),
                session.getMapper(PrivateFileLinkMapper.class)), PrivateFileApi.class, tx.getTransactionManager());
        catalog = new RentalOfferServiceImpl(session.getMapper(RentalOfferMapper.class), metadata);
        var delivery = new DeliveryFeeServiceImpl(session.getMapper(DeliveryFeeMapper.class), Base64.getEncoder().encodeToString(new byte[32]));
        orders = new RentalOrderQueryServiceImpl(access, delivery, session.getMapper(RentalOrderQueryMapper.class), new OrderAccessServiceImpl(staff, session.getMapper(OrderAccessMapper.class)));
        stores = mock(StoreService.class);
        payFixture = session.getMapper(RefundFixture.class);

        leases = MiniMapperFixture.transactional(new DispatchLeaseServiceImpl(
                session.getMapper(ProviderDispatchMapper.class)), DispatchLeaseApi.class, tx.getTransactionManager());
        recovery = new PaymentRecoveryServiceImpl(session.getMapper(PaymentRecoveryMapper.class), leases);
        refundMapper = session.getMapper(RentalRefundMapper.class);
        ledger = MiniMapperFixture.transactional(new MiniRequestServiceImpl(session.getMapper(MiniRequestMapper.class),
                session.getMapper(ChannelReceiptMapper.class)), MiniRequestApi.class, tx.getTransactionManager());
        queue = MiniMapperFixture.transactional(new ProviderQueueServiceImpl(
                session.getMapper(ProviderQueueMapper.class), session.getMapper(ProviderDispatchMapper.class)),
                ProviderQueueApi.class, tx.getTransactionManager());
        session.getConfiguration().addMapper(OutboxFixture.class);
        events = session.getMapper(OutboxFixture.class);
        outbox = MiniMapperFixture.transactional(new ReceiptOutboxServiceImpl(session.getMapper(EventOutboxMapper.class),
                true), ReceiptOutboxService.class, tx.getTransactionManager());
        callbacks = MiniMapperFixture.transactional(new ChannelCallbackServiceImpl(
                session.getMapper(ChannelReceiptMapper.class), session.getMapper(ProviderDispatchMapper.class),
                outbox),
                ChannelCallbackApi.class, tx.getTransactionManager());
        messages = MiniMapperFixture.transactional(new MessageReceiptServiceImpl(session.getMapper(ChannelReceiptMapper.class)),
                MessageReceiptApi.class, tx.getTransactionManager());
        var admin = new RentalCatalog(stores, session.getMapper(RentalCatalogMapper.class));
        pricing = new RentalPricing(stockService, admin, memberApi, null, session.getMapper(RentalPriceMapper.class));
        var privacy = new CustomerPrivacyServiceImpl(Base64.getEncoder().encodeToString(new byte[32]));
        bookings = new RentalBookingServiceImpl(stockService, stateService, admin, pricing, stores, null, session.getMapper(RentalBookingMapper.class), posting,
                new AssistedCustomerServiceImpl(stores, null, session.getMapper(CustomerProfileMapper.class)),
                catalog, proofApi, privacy, memberApi);
        rental = new RentalReservationServiceImpl(access, catalog, delivery, pricing, bookings, session.getMapper(RentalReservationMapper.class),
                privacy, profiles, proofApi);
        changes = new RentalChangeServiceImpl(stockService, stateService, session.getMapper(RentalChangeMapper.class), access, orders, catalog, rental, delivery, pricing, bookings, allocation, contracts, dispatchApi);
        scenario.seedStores();
        runtime=mock(cn.iocoder.yudao.module.haiyu.service.provider.ProviderRuntime.class);
        when(runtime.tenant()).thenReturn(8L);
        channelTasks = new ChannelTaskServiceImpl(messages, session.getMapper(ChannelTaskMapper.class),
                permissions, runtime);
        review = new RentalReviewServiceImpl(posting, stores, runtime, session.getMapper(RentalReviewMapper.class), changes, null,
                invoiceApi, contracts, new FulfillmentReviewServiceImpl(runtime, session.getMapper(RentalHandoverMapper.class),
                        session.getMapper(FulfillmentTaskMapper.class), session.getMapper(ContractSigningMapper.class), stateService));
        when(stores.getStore(1L)).thenReturn(RentalStoreConvert.toStore(catalog.active(1L), 8));
        when(stores.lockStore(1L)).thenReturn(RentalStoreConvert.toStore(catalog.active(1L), 8));
        scenario.seedDelivery();
        scenario.seedProduct();
        scenario.seedModel();
        scenario.seedVehicle();
        var plans = new RentalPricePlanServiceImpl(admin, stores, session.getMapper(RentalCatalogMapper.class));
        tx.executeWithoutResult(s -> plans.publish(new RentalForms.Rates(1, 1, day, day.plusDays(2),
                10000, 500, 20000, 10000, 0, 0)));
    }

    private RentalReservationApi.Offer quote() {
        var point = new DeliveryFeeApi.Destination("登机口", new BigDecimal("30"), new BigDecimal("104"));
        return tx.execute(s -> rental.estimate(new RentalReservationApi.Estimate(
                1, 1, day.atTime(10, 0), day.plusDays(1).atTime(10, 0), null, point, null, null, null)));
    }

    private String book(RentalReservationApi.Offer offer) {
        return tx.execute(s -> rental.submit(offer.quoteId(), offer.terms()));
    }

    private void certify() {
        scenario.seedIdentity();
        scenario.seedLicense();
    }

    private void verifyInbox(long customer) {
        long employee = access.account().member();
        tx.executeWithoutResult(status -> {
            assertEquals(1, inbox.template());
            assertEquals(1, inbox.customer(customer));
            assertEquals(1, inbox.employee());
            assertEquals(2, inbox.faq());
            assertEquals(2, center.publishedFaq(1).size());
            assertTrue(center.publishedFaq(1).get(0).contains("airport"));
            assertEquals(1, center.publishedFaq(2).size());
            assertTrue(center.campaigns(1).isEmpty());
            assertTrue(center.queue(1).isEmpty());
            assertTrue(center.notices(null).isEmpty());
            var notice = center.notices(1L).get(0);
            assertFalse(notice.read());
            center.read(1L, notice.id());
            center.read(1L, notice.id());
            assertTrue(center.notices(1L).get(0).read());
            login(customer);
            try {
                var own = center.notices(null).get(0);
                assertFalse(own.read());
                center.read(null, own.id());
                assertTrue(center.notices(null).get(0).read());
                assertThrows(ServiceException.class, () -> center.read(null, notice.id()));
                assertThrows(ServiceException.class, () -> center.notices(1L));
            } finally {
                login(employee);
                status.setRollbackOnly();
            }
        });
    }

    private void verifyChannelResources() {
        assertEquals("A", channelResources.product(1, 1, true));
        assertThrows(ServiceException.class, () -> channelResources.product(2, 1, true));
        assertThrows(ServiceException.class, () -> channelResources.vehicle(1, 1, 7, false));
        when(permissions.hasAnyPermissions(55L, "haiyu:operations:fleet")).thenReturn(true);
        tx.executeWithoutResult(status -> {
            assertEquals(1, devices.bind());
            assertEquals("TEST", channelResources.vehicle(1, 1, 7, false));
            assertEquals("GPS-1", channelResources.vehicle(1, 1, 7, true));
            assertThrows(ServiceException.class, () -> channelResources.vehicle(1, 1, 8, true));
            assertThrows(ServiceException.class, () -> channelResources.vehicle(2, 1, 7, true));
            channelResources.heartbeat(1, 1, 7, "GPS-1", true);
            assertEquals(1, devices.online());
            when(permissions.hasAnyPermissions(55L, "haiyu:operations:fleet")).thenReturn(false);
            assertThrows(ServiceException.class, () -> channelResources.heartbeat(1, 1, 7, "GPS-1", false));
            when(permissions.hasAnyPermissions(55L, "haiyu:operations:fleet")).thenReturn(true);
            assertEquals(1, devices.transfer());
            assertThrows(ServiceException.class, () -> channelResources.heartbeat(1, 1, 7, "GPS-1", false));
            assertEquals(1, devices.online());
            status.setRollbackOnly();
        });
        when(permissions.hasAnyPermissions(55L, "haiyu:operations:fleet")).thenReturn(false);
    }

    private void verifyStaffRevocation() {
        var active = employees.getUser(55L);
        var scope = permissions.getDeptDataPermission(55L);
        when(employees.getUser(55L)).thenReturn(new AdminUserRespDTO().setStatus(1));
        assertStaffDenied();
        when(employees.getUser(55L)).thenReturn(active);
        when(permissions.hasAnyPermissions(55L, "haiyu:operations:order")).thenReturn(false);
        assertStaffDenied();
        when(permissions.hasAnyPermissions(55L, "haiyu:operations:order")).thenReturn(true);
        when(permissions.getDeptDataPermission(55L)).thenReturn(
                new DeptDataPermissionRespDTO().setSelf(true).setDeptIds(Set.of()));
        assertStaffDenied();
        when(permissions.getDeptDataPermission(55L)).thenReturn(scope);
        TenantContextHolder.setTenantId(9L);
        assertThrows(ServiceException.class, () -> access.requireStaff(1L));
        TenantContextHolder.setTenantId(8L);
        assertEquals(55L, access.requireStaff(1L).id());
    }

    private void assertStaffDenied() {
        assertTrue(access.profile().branches().isEmpty());
        assertFalse(access.profile().dispatcher());
        assertThrows(ServiceException.class, () -> access.requireStaff(1L));
    }

    @Test
    void sharedInventoryAccessAndRelease() throws Exception {
        verifyOutbox();
        var first = quote();
        assertEquals(11300, first.payableCent());
        assertThrows(ServiceException.class, () -> book(first));
        login(12);
        var second = quote();
        certify();
        assertThrows(ServiceException.class, () -> book(first));
        var gate = new CountDownLatch(1);
        var pool = Executors.newFixedThreadPool(2);
        long winner;
        try {
            var one = pool.submit(() -> compete(11L, first, gate));
            var two = pool.submit(() -> compete(12L, second, gate));
            gate.countDown();
            long a = one.get();
            long b = two.get();
            assertTrue((a == 0) != (b == 0));
            winner = a + b;
        } finally {
            pool.shutdownNow();
        }
        login(winner);
        String number = book(winner == 11 ? first : second);
        assertEquals(1, orders.list(null, null, null, 1).size());
        assertTrue(messages.claim(number, "NOTICE", 3L, "local:v1"));
        assertFalse(messages.claim(number, "NOTICE", 3L, "local:v1"));
        messages.record(number, "NOTICE", MessageState.ACCEPTED, null);
        messages.record(number, "NOTICE", MessageState.UNKNOWN, null);
        assertEquals("ACCEPTED", messages.delivery(number).get("NOTICE"));
        assertThrows(ServiceException.class, () -> messages.allowRetry(1L, "无管理权限"));
        var detail = orders.detail(null, number);
        assertEquals(11300, detail.lines().stream().mapToLong(RentalOrderQueryApi.Line::amount).sum());
        assertEquals("登机口", detail.point().address());
        assertFalse(available());
        login(23 - winner);
        assertTrue(messages.delivery(number).isEmpty());
        assertThrows(ServiceException.class, () -> messages.requireOrder(number));
        assertThrows(ServiceException.class, () -> orders.detail(null, number));
        assertThrows(ServiceException.class, () -> rental.cancel(number, "无权"));
        assertTrue(access.profile().branches().isEmpty());
        var work = new FulfillmentTaskServiceImpl(stateService, access, orders, dispatchApi, session.getMapper(FulfillmentTaskMapper.class));
        assertThrows(ServiceException.class, () -> work.tasks(1));
        scenario.bindStaff(23 - winner);
        assertEquals(1, access.profile().branches().size());
        verifyStaffRevocation();
        verifyChannelResources();
        verifyInbox(winner);
        assertThrows(ServiceException.class, () -> work.tasks(2));
        assertThrows(ServiceException.class, () -> work.vehicles(1));
        assertEquals(1, orders.list(1L, null, null, 1).size());
        scenario.disableStaff();
        assertThrows(ServiceException.class, () -> work.tasks(1));
        login(winner);
        tx.executeWithoutResult(s -> rental.cancel(number, "行程变更"));
        assertTrue(available());
        scenario.seedOptions();
        var assisted = new RentalReservationApi.Estimate(1, 1, day.atTime(10, 0), day.plusDays(1).atTime(10, 0),
                null, null, List.of(1L), "客户", "13800000000");
        assertThrows(ServiceException.class, () -> tx.execute(s -> rental.estimate(assisted)));
        var customerProfile = new MemberUserRespDTO();
        customerProfile.setId(winner);
        customerProfile.setStatus(0);
        customerProfile.setMobile("13800000000");
        when(memberApi.getUserByMobile("13800000000")).thenReturn(customerProfile);
        scenario.enableStaff();
        login(23 - winner);
        assertTrue(messages.delivery(number).isEmpty());
        assertThrows(ServiceException.class, () -> messages.requireOrder(number));
        assertTrue(profiles.lookup(1, winner).orders().contains(number));
        assertThrows(ServiceException.class, () -> profiles.lookup(2, winner));
        assertThrows(ServiceException.class, () -> profiles.resolve(1, 99999));
        var assistedOffer = tx.execute(s -> rental.estimate(assisted));
        assertEquals(11500, assistedOffer.payableCent());
        var web = tx.execute(s -> pricing.preview(new RentalForms.Request(1, 1, winner,
                assisted.start(), assisted.end(), null)));
        assertEquals(web.quote(), assistedOffer.quote());
        tx.executeWithoutResult(s -> {
            var action = new RentalForms.Action(1, web.quoteId());
            var created = bookings.book(action);
            assertEquals(created, bookings.book(action));
            assertEquals(1, scenario.deleteOrder(created));
            assertThrows(ServiceException.class, () -> bookings.book(action));
            assertFalse(available());
            s.setRollbackOnly();
        });
        assertTrue(available());
        login(winner);
        var self = tx.execute(s -> rental.estimate(new RentalReservationApi.Estimate(1, 1, assisted.start(),
                assisted.end(), null, null, assisted.options(), null, null)));
        assertEquals(web.quote(), self.quote());
        assertEquals(assistedOffer.payableCent(), self.payableCent());
        login(23 - winner);
        String manual = book(assistedOffer);
        assertEquals(2, scenario.orderOrigin(manual));
        when(permissions.hasAnyPermissions(55L, "haiyu:operations:fleet")).thenReturn(true);
        var fleetMapper = session.getMapper(FleetOperationMapper.class);
        var fleet = new FleetOperationServiceImpl(fleetMapper, access, null,
                new FleetVehicleServiceImpl(fleetMapper, access));
        var conflict = new FleetOperationApi.RecordForm(1, 1, "busy", "TIRE", "轮胎", true, 1, false, false, false);
        var rejected = assertThrows(ServiceException.class, () -> tx.executeWithoutResult(s -> fleet.register(conflict)));
        assertTrue(rejected.getMessage().contains("未履约订单"));
        when(permissions.hasAnyPermissions(55L, "haiyu:operations:fleet")).thenReturn(false);
        verifyOrderTransaction(orders.detail(1L, manual).order().id());
        verifyVehicleSwap(manual);
        assertThrows(ServiceException.class, () -> orders.detail(null, manual));
        login(winner);
        var proposal = new RentalChangeApi.Proposal(manual, null, "DATES", day.atTime(10, 0),
                day.plusDays(2).atTime(10, 0), null, "改变租期", 1, 11500L);
        assertEquals(11500, tx.execute(s -> changes.preview(proposal)).difference());
        tx.executeWithoutResult(s -> {
            scenario.raiseDailyRate();
            // 首日按原快照，只有新增的一天使用已含节假日系数的日价。
            assertEquals(13500, changes.preview(proposal).difference());
            s.setRollbackOnly();
        });
        tx.execute(s -> changes.submit(proposal));
        assertEquals(23000, orders.detail(null, manual).order().payable());
        assertEquals(23000, orders.detail(null, manual).lines().stream().mapToLong(RentalOrderQueryApi.Line::amount).sum());
        assertThrows(ServiceException.class, () -> tx.execute(s -> changes.submit(proposal)));
        tx.executeWithoutResult(s -> rental.cancel(manual, "行程有变"));
        assertTrue(available());
        var next = quote();
        tx.executeWithoutResult(s -> {
            assertEquals(1, scenario.expireQuote(next.quoteId()));
            assertThrows(ServiceException.class, () -> rental.submit(next.quoteId(), next.terms()));
            assertTrue(available());
            s.setRollbackOnly();
        });
        String overdue = book(next);
        scenario.expireOrder(overdue);
        long id = orders.detail(null, overdue).order().id();
        new ExpiryBacklogScenario(session, tx, scenario, bookings, this::available).exercise(id);
        assertTrue(available());
        assertEquals(8, orders.detail(null, overdue).order().status());
        verifyPaymentAndTasks();
    }

    private void verifyPaymentAndTasks() throws Exception {
        var offer = quote();
        String number = book(offer);
        tx.executeWithoutResult(status -> {
            status.setRollbackOnly();
            assertEquals(1, scenario.deleteOrder(number));
            assertThrows(ServiceException.class, () -> rental.submit(offer.quoteId(), offer.terms()));
        });
        PayOrderApi pay = mock(PayOrderApi.class);
        when(pay.createOrder(any())).thenReturn(50L);
        var payments = new MiniPaymentService(new RentalPaymentServiceImpl(stockService, stateService, pay, paymentMapper, posting), access);
        scenario.grantPayment();
        scenario.seedPaymentAccount();
        assertEquals(1, scenario.orderCurrency(number, "USD"));
        assertThrows(ServiceException.class, () -> tx.executeWithoutResult(s ->
                payments.prepare(access.account(), number, "test", "127.0.0.1")));
        verify(pay, never()).createOrder(any());
        assertEquals(1, scenario.orderCurrency(number, "CNY"));
        tx.executeWithoutResult(s -> assertEquals(50L,
                payments.prepare(access.account(), number, "test", "127.0.0.1")));
        assertThrows(ServiceException.class, () -> tx.executeWithoutResult(s ->
                payments.prepare(access.account(), number, "test", "127.0.0.1")));
        tx.executeWithoutResult(status -> {
            status.setRollbackOnly();
            assertEquals(1, payFixture.createApp());
            assertEquals(1, payFixture.pendingNativeOrder());
            assertEquals(50L, payments.prepare(access.account(), number, "test", "127.0.0.1"));
            assertEquals(1, payFixture.swapRentAccount());
            assertThrows(ServiceException.class, () -> payments.prepare(access.account(), number, "test", "127.0.0.1"));
        });
        assertEquals(1, scenario.paymentCurrency("USD"));
        assertThrows(ServiceException.class, () -> tx.executeWithoutResult(s ->
                payments.prepare(access.account(), number, "test", "127.0.0.1")));
        assertEquals(1, scenario.paymentCurrency("CNY"));
        verify(pay, times(1)).createOrder(any());
        assertThrows(ServiceException.class,
                () -> tx.executeWithoutResult(s -> rental.cancel(number, "已发起收款")));
        String ref = scenario.firstPaymentNumber();
        var verified = new PayOrderRespDTO();
        verified.setId(50L);
        verified.setMerchantOrderId(ref);
        verified.setPrice(1);
        verified.setChannelCode("wx_lite");
        verified.setStatus(10);
        verified.setChannelOrderNo("T001");
        verified.setSuccessTime(java.time.LocalDateTime.now());
        when(pay.getOrder(50L)).thenReturn(verified);
        assertThrows(ServiceException.class, () -> tx.executeWithoutResult(s -> payments.sync(50, ref)));
        tx.executeWithoutResult(status -> {
            status.setRollbackOnly();
            assertEquals(1, payFixture.createApp());
            assertEquals(101, payFixture.pendingPayments());
            assertTrue(recovery.pending().isEmpty());
            assertEquals(101, payFixture.mirrorPendingPayments());
            var batch = recovery.pending();
            assertEquals(100, batch.size());
            for (var task : batch) {
                assertFalse(task.refund());
                assertEquals(1, recovery.claim(task));
            }
            assertEquals(0, recovery.claim(batch.get(0)));
            assertEquals(1, recovery.pending().size());
            assertEquals(1101L, recovery.pending().get(0).payId());
            var first = batch.get(0);
            for (int attempt = 2; attempt <= 8; attempt++) {
                assertEquals(1, payFixture.expireLease(first.key()));
                assertEquals(attempt, recovery.claim(first));
            }
            payFixture.expireLease(first.key());
            assertEquals(0, recovery.claim(first));
            assertEquals(1, payFixture.reviewCount(first.key()));
            TenantContextHolder.setTenantId(9L);
            try {
                assertThrows(ServiceException.class, () -> recovery.complete(first, 8));
            } finally {
                TenantContextHolder.setTenantId(8L);
            }
        });
        assertEquals(1, payFixture.createApp());
        assertEquals(1, payFixture.createOrder(50, "T001"));
        verified.setPrice(41300);
        assertEquals(1, scenario.orderCurrency(number, "USD"));
        assertThrows(ServiceException.class, () -> tx.executeWithoutResult(s -> payments.sync(50, ref)));
        assertEquals(1, scenario.orderCurrency(number, "CNY"));
        // 使用合法支付编号和正确金额，另一个租户也必须在回查渠道之前被拒绝。
        TenantContextHolder.setTenantId(9L);
        try {
            assertThrows(ServiceException.class, () -> tx.executeWithoutResult(s -> payments.sync(50, ref)));
        } finally {
            TenantContextHolder.setTenantId(8L);
        }

        // 原渠道先关单，超时释放后又查到成功。只预留一次原路退款，不夺回新订单库存。
        tx.executeWithoutResult(s -> {
            payFixture.state(30);
            verified.setStatus(30);
            payments.sync(50, ref);
            scenario.expireOrder(number);
            long expiredId = orders.detail(null, number).order().id();
            bookings.expire(8, 1, expiredId);
            String replacement = book(quote());
            payFixture.state(10);
            verified.setStatus(10);
            payments.sync(50, ref);
            payments.sync(50, ref);
            assertEquals(8, orders.detail(null, number).order().status());
            assertEquals(1, orders.detail(null, replacement).order().status());
            assertEquals(41300, scenario.refundAmount());
            assertEquals(3, scenario.countRefundItems());
            assertEquals(1, scenario.refundStatus());
            assertEquals(2, scenario.stockOwned(orders.detail(null, replacement).order().id()));
            s.setRollbackOnly();
        });

        // 分项缺失时禁止写流水，异常退出后测试事务会恢复原分项。
        assertThrows(ServiceException.class, () -> tx.executeWithoutResult(s -> {
            assertEquals(1, scenario.removeOnePaymentItem());
            payments.sync(50, ref);
        }));
        assertEquals(0, scenario.countPaymentEntries());
        tx.executeWithoutResult(s -> payments.sync(50, ref));
        assertEquals(scenario.countPaymentItems(), scenario.countPaymentEntries());
        tx.executeWithoutResult(s -> payments.sync(50, ref));
        assertEquals(scenario.countPaymentItems(), scenario.countPaymentEntries());
        verified.setChannelOrderNo("CONFLICT");
        assertThrows(ServiceException.class, () -> tx.executeWithoutResult(s -> payments.sync(50, ref)));
        verified.setChannelOrderNo("T001");
        assertEquals(2, orders.detail(null, number).order().status());
        tx.executeWithoutResult(s -> {
            var proposal = new RentalChangeApi.Proposal(number, null, "DATES", day.atTime(11, 0),
                    day.plusDays(1).atTime(11, 0), null, "已支付改期", 1, 0L);
            assertEquals(1, changes.submit(proposal).status());
            long id = scenario.pendingChange();
            var check=new RentalReviewApi.Review(1,id,"变更复核",0);
            review.operate(check,RentalReviewApi.Kind.CHANGE);
            review.apply(check);
            assertEquals(3, changes.history(number, null).get(0).status());
            assertTrue(orders.detail(null, number).order().start().endsWith("11:00"));
            s.setRollbackOnly();
        });
        tx.executeWithoutResult(s -> {
            var proposed = new RentalChangeApi.Proposal(number,null,"DATES",day.atTime(10,0),
                    day.plusDays(2).atTime(10,0),null,"补差测试",1,null);
            long diff=changes.preview(proposed).difference();
            assertTrue(diff>0);
            changes.submit(new RentalChangeApi.Proposal(number,null,"DATES",proposed.start(),proposed.end(),
                    null,"补差测试",1,diff));
            long id=scenario.pendingChange();
            var check=new RentalReviewApi.Review(1,id,"核对补差",0);
            String changeNo=changes.history(number,null).get(0).changeNo();
            assertThrows(ServiceException.class,()->payments.difference(access.account(),number,"test","127.0.0.1",1,changeNo));
            review.operate(check,RentalReviewApi.Kind.CHANGE);
            assertThrows(ServiceException.class,()->review.apply(check));
            when(pay.createOrder(any())).thenReturn(51L);
            assertEquals(1, scenario.orderCurrency(number, "USD"));
        assertThrows(ServiceException.class, () ->
                payments.difference(access.account(), number, "test", "127.0.0.1", 1, changeNo));
        assertEquals(1, scenario.orderCurrency(number, "CNY"));
        assertEquals(51L,payments.difference(access.account(),number,"test","127.0.0.1",1,changeNo));
            String no=scenario.secondPaymentNumber();
            var success=new PayOrderRespDTO();
            success.setId(51L);
            success.setMerchantOrderId(no);
            success.setPrice(Math.toIntExact(diff));
            success.setChannelCode("wx_lite");
            success.setStatus(10);
            payFixture.createOrder(51, "T002");
            success.setChannelOrderNo("T002");
            success.setSuccessTime(java.time.LocalDateTime.now());
            when(pay.getOrder(51L)).thenReturn(success);
            payments.sync(51,no);
            payments.sync(51,no);
            assertTrue(changes.history(number,null).get(0).paid());
            review.apply(check);
            assertEquals(3,changes.history(number,null).get(0).status());
            s.setRollbackOnly();
        });
        tx.executeWithoutResult(s -> {
            review.cancellation(new RentalReviewApi.Cancellation(1,List.of(new RentalReviewApi.Tier(0,1000))));
            var cancel = new RentalChangeApi.Proposal(number, null, "CANCEL", null, null, null,
                    "已付款取消", 1, -10170L);
            assertEquals(1130, changes.submit(cancel).penalty());
            assertEquals(40170, scenario.refundAmount());
            assertEquals(3, scenario.countRefundItems());
            var o = orders.lock(null, number);
            assertThrows(ServiceException.class, () -> allocation.request(o, 2L, null, null, 10170, 0));
            assertThrows(ServiceException.class, () -> changes.submit(cancel));
            long id=scenario.pendingChange();
            review.decline(new RentalReviewApi.Review(1,id,"取消申请退回",0));
            assertEquals(4,changes.history(number,null).get(0).status());
            assertEquals(2,scenario.countFrozenDeposits());
            assertEquals(1130, changes.submit(cancel).penalty());
            var withdraw = new RentalChangeApi.Withdrawal(number, null, changes.history(number, null).get(0).changeNo());
            changes.withdraw(withdraw);
            changes.withdraw(withdraw);
            assertEquals(4, changes.history(number, null).get(0).status());
            assertEquals(2, scenario.countFrozenDeposits());
            s.setRollbackOnly();
        });
        assertEquals(2, scenario.countDepositActions());
        assertEquals(3, scenario.countPaymentItems());
        scenario.disableDispatcher();
        long employee = scenario.boundMember();
        long customer = access.account().member();
        long orderId = orders.detail(null, number).order().id();
        login(employee);
        var dispatch = dispatchApi;
        tx.executeWithoutResult(s -> dispatch.dispatch(orderId));
        assertEquals(0, scenario.countTasks());
        login(customer);
        signed(number);
        assertTrue(contracts.pendingDispatch(0).contains(orderId));
        assertFalse(contracts.pendingDispatch(orderId).contains(orderId));
        login(employee);
        tx.executeWithoutResult(s -> dispatch.dispatch(orderId));
        tx.executeWithoutResult(s -> dispatch.dispatch(orderId));
        assertFalse(contracts.pendingDispatch(0).contains(orderId));
        scenario.enableDispatcher();
        var work = new FulfillmentTaskServiceImpl(stateService, access, orders, dispatch, session.getMapper(FulfillmentTaskMapper.class));
        assertEquals(1, work.tasks(1).size());
        assertThrows(ServiceException.class, () -> tx.executeWithoutResult(s -> work.assign(1, 1, null, 55)));
        scenario.seedShift();
        tx.executeWithoutResult(s -> work.assign(1, 1, null, 55));
        assertTrue(work.tasks(1).get(0).canAccept());
        assertThrows(ServiceException.class, () -> tx.executeWithoutResult(s -> work.assign(1, 1, null, 77)));
        tx.executeWithoutResult(s -> work.accept(1, 1));
        tx.executeWithoutResult(s -> work.accept(1, 1));
        assertEquals(2, scenario.countTaskLogs());
        scenario.startRental(orderId);
        var handover = new RentalHandoverServiceImpl(session.getMapper(RentalHandoverMapper.class),
                access, dispatch, metadata, contracts, new FleetVehicleServiceImpl(session.getMapper(FleetOperationMapper.class), access),
                new CustomerCareServiceImpl(session.getMapper(CustomerCareMapper.class), access, orders, null, profiles), stockService);
        for (long task = 1; task <= 2; task++) {
            if (task == 2) {
                login(customer);
                verifyExtensionConflict(number, orderId);
                login(employee);
                tx.executeWithoutResult(s -> work.accept(1, 2));
            }
            login(customer);
            String token = tx.execute(s -> handover.issue(number));
            assertTrue(handover.qr(token).startsWith("data:image/png;base64,"));
            login(employee);
            var photos = new java.util.ArrayList<Long>();
            for (int i = 0; i < 6; i++) {
                int slot = i;
                long taskId = task;
                var photo = image(i);
                var files = new PrivateEvidenceServiceImpl(metadata, access, directory.toString(),
                        Base64.getEncoder().encodeToString(new byte[32]));
                photos.add(tx.execute(s -> {
                    try {
                        return files.upload(1, taskId, slot, photo);
                    } catch (java.io.IOException ex) {
                        throw new IllegalStateException(ex);
                    }
                }));
            }
            var form = new RentalHandoverApi.Form(1, task, token, BigDecimal.valueOf(task), 50, "钥匙", photos);
            tx.executeWithoutResult(s -> handover.confirm(form));
            assertThrows(ServiceException.class, () -> tx.executeWithoutResult(s -> handover.confirm(form)));
        }
        assertEquals(5, orders.detail(1L, number).order().status());
        assertEquals(1, scenario.countInspections());
        afterReturn(customer, employee, number, dispatch);
    }

    private void signed(String number) {
        var key = Base64.getEncoder().encodeToString(new byte[32]);
        var evidence = new PrivateEvidenceServiceImpl(metadata, access, directory.toString(), key);
        var provider = new MiniProviderService(customerRequests, access, new CustomerPrivacyServiceImpl(key), evidence, orders, queue, ledger, creditDeposits, contracts, invoiceApi);
        scenario.seedSignAccount();
        when(runtime.require("SIGN")).thenReturn(new ProviderRuntime.Route(8,101,"SIGN",Provider.WECHAT,"local:v1","test"));
        tx.executeWithoutResult(s -> review.template(new RentalReviewApi.Template(1,1,"T","验证签署")));
        var preview = tx.execute(s -> provider.contract(number, null));
        assertThrows(ServiceException.class, () -> tx.execute(s -> provider.sign(
                new MiniProviderService.Sign(number, true, preview.templateId(), preview.revision(), "invalid"))));
        String failed = tx.execute(s -> provider.sign(new MiniProviderService.Sign(number, true,
                preview.templateId(), preview.revision(), preview.digest())));
        tx.execute(s -> provider.claim(failed,101));
        tx.executeWithoutResult(s -> provider.reject(failed,101));
        assertThrows(ServiceException.class,()->tx.execute(s -> provider.claim(failed,101)));
        assertEquals(0,tx.execute(s -> provider.contract(number,null)).status());
        String request = tx.execute(s -> provider.sign(new MiniProviderService.Sign(number, true,
                preview.templateId(), preview.revision(), preview.digest())));
        tx.execute(s -> provider.claim(request, 101));
        tx.executeWithoutResult(s -> {
            try {
                byte[] pdf = "%PDF-1.4 test fixture".getBytes(java.nio.charset.StandardCharsets.US_ASCII);
                provider.archived(request, 101, "SIGN", pdf, null);
                var files = new MiniFileService(metadata, access, orders, evidence);
                assertArrayEquals(pdf, files.download(number, null, "CONTRACT", null, 0));
                var target = new MiniFileService.Selection(number, null, "CONTRACT", null, 0);
                long id = files.resolve(target);
                assertArrayEquals(pdf, files.download(target, id));
                assertThrows(ServiceException.class, () -> files.download(target, id + 1));
                verifyLocalRecovery(key, id, pdf);
            } catch (java.io.IOException ex) {
                throw new IllegalStateException(ex);
            }
        });
        tx.executeWithoutResult(s -> {
            var proposal=new RentalChangeApi.Proposal(number,null,"DATES",day.atTime(11,0),
                    day.plusDays(1).atTime(11,0),null,"补充协议测试",1,0L);
            changes.submit(proposal);
            long id=scenario.pendingChange();
            var check=new RentalReviewApi.Review(1,id,"复核签署",0);
            review.operate(check,RentalReviewApi.Kind.CHANGE);
            assertThrows(ServiceException.class,()->review.apply(check));
            var mapper=new com.fasterxml.jackson.databind.ObjectMapper().findAndRegisterModules();
            var secret=new ProviderCredentials("fixture",java.util.UUID.randomUUID().toString(),null,Map.of());
            when(runtime.receipt(101,"SIGN","local:v1")).thenReturn(secret);
            var http=mock(MiniVendorHttp.class);
            var privacy=new CustomerPrivacyServiceImpl(key);
            var worker=new MiniProviderJob(null,queue,provider,null,http,runtime,mapper,privacy);
            var amendment = queue.amendments().get(0);
            assertEquals("change:" + id, amendment.jobKey());
            assertTrue(mapper.valueToTree(amendment).has("amount_diff_cent"));
            Object point = s.createSavepoint();
            assertEquals(1, queue.claim(amendment.jobKey()));
            assertTrue(queue.amendments().isEmpty());
            assertEquals(0, queue.claim(amendment.jobKey()));
            s.rollbackToSavepoint(point);
            s.releaseSavepoint(point);
            worker.process(8);
            var change=changes.history(number,null).get(0);
            assertEquals("WAIT",change.agreement());
            var callback=new ChannelReceiptService(posting, changes, runtime, callbacks, metadata, provider,privacy,mapper,evidence, contracts, creditDeposits);
            byte[] bytes="%PDF-1.4 supplement".getBytes(java.nio.charset.StandardCharsets.US_ASCII);
            var event=mapper.createObjectNode().put("tenant",8).put("service","SIGN").put("account",101)
                    .put("request","change:"+id).put("action","AMEND").put("status","SUCCESS")
                    .put("reference","amend").put("contractRef","SIGN").put("amountCent",0)
                    .put("changeNo",change.changeNo()).put("pdf",Base64.getEncoder().encodeToString(bytes));
            assertDoesNotThrow(()->callback(callback,event,secret.apiSecret()));
            assertDoesNotThrow(()->callback(callback,event,secret.apiSecret()));
            var conflict = event.deepCopy().put("status", "REJECTED");
            assertThrows(ServiceException.class, () -> callback(callback, conflict, secret.apiSecret()));
            review.apply(check);
            assertEquals(3,changes.history(number,null).get(0).status());
            var files=new MiniFileService(metadata,access,orders,evidence);
            assertArrayEquals(bytes,assertDoesNotThrow(()->files.download(number,null,"AGREEMENT",change.changeNo(),0)));
            // 主合同只有一份，下一次变更必须能沿已生效的补充协议追溯到当前修订。
            var next = new RentalChangeApi.Proposal(number, null, "DATES", proposal.start().plusMinutes(5),
                    proposal.end().plusMinutes(5), null, "再次调整时间", 2, 0L);
            changes.submit(next);
            long nextId = scenario.pendingChange();
            review.operate(new RentalReviewApi.Review(1, nextId, "核对补充协议", 0), RentalReviewApi.Kind.CHANGE);
            var nextChange = changes.history(number, null).get(0);
            assertNotEquals(id, nextId);
            assertTrue(queue.amendments().stream().anyMatch(row -> row.jobKey().equals("change:" + nextId)));
            assertEquals(1, contracts.lockAgreement(nextId, nextChange.changeNo(), 101, "SIGN", 0, false).contractRevision());
            s.setRollbackOnly();
        });
    }

    private void afterReturn(long customer, long employee, String number, ContractDispatchApi dispatch) {
        var evidence = new PrivateEvidenceServiceImpl(metadata, access, directory.toString(),
                Base64.getEncoder().encodeToString(new byte[32]));
        var settlement = new RentalSettlementServiceImpl(posting, allocation,
                session.getMapper(RentalSettlementMapper.class), access, orders, dispatch);
        var care = new CustomerCareServiceImpl(session.getMapper(CustomerCareMapper.class), access, orders, evidence, profiles);
        var privacyService = new CustomerPrivacyServiceImpl(Base64.getEncoder().encodeToString(new byte[32]));
        var provider = new MiniProviderService(customerRequests, access, privacyService, evidence, orders, queue, ledger, creditDeposits, contracts, invoiceApi);
        var identities = new MiniIdentityService(access, privacyService, evidence, profiles, catalog, queue, ledger, proofApi);
        var fleetMapper = session.getMapper(FleetOperationMapper.class);
        var vehicles = new FleetVehicleServiceImpl(fleetMapper, access);
        var fleet = new FleetOperationServiceImpl(fleetMapper, access, evidence, vehicles);
        var transfers = new FleetTransferServiceImpl(fleetMapper, access, vehicles);
        var privateFiles = new MiniFileService(metadata, access, orders, evidence);
        var receipt = tx.execute(s -> settlement.summary(number, 1L)).evidence().get(0).number();
        assertDoesNotThrow(() -> tx.execute(s -> {
            try {
                return privateFiles.download(number, 1L, "HANDOVER", receipt, 0);
            } catch (java.io.IOException ex) {
                throw new IllegalStateException(ex);
            }
        }));
        assertThrows(ServiceException.class, () -> privateFiles.download(number, null, "HANDOVER", receipt, 0));
        var charge = new RentalSettlementApi.Calculation(number, 1);
        assertThrows(ServiceException.class, () -> tx.execute(s -> settlement.calculate(charge)));
        var handovers = review.list(1,RentalReviewApi.Kind.HANDOVER,0);
        assertEquals(2, handovers.size());
        tx.executeWithoutResult(s -> {
            var rejected = new RentalReviewApi.Review(1, handovers.get(0).id(), "仪表凭证不清晰", 0);
            review.returnHandover(rejected);
            assertThrows(ServiceException.class, () -> review.operate(rejected, RentalReviewApi.Kind.HANDOVER));
            assertThrows(ServiceException.class, () -> settlement.calculate(charge));
            assertEquals(5, orders.detail(1L, number).order().status());
            var handover = new RentalHandoverServiceImpl(session.getMapper(RentalHandoverMapper.class),
                    access, dispatch, metadata, contracts, vehicles, care, stockService);
            login(customer);
            String token = handover.issueCorrection(number, 1);
            login(employee);
            var photos = new java.util.ArrayList<Long>();
            for (int slot = 0; slot < 6; slot++) {
                try {
                    photos.add(evidence.upload(1, 1, slot, image(slot + 10)));
                } catch (java.io.IOException ex) {
                    throw new IllegalStateException(ex);
                }
            }
            handover.confirm(new RentalHandoverApi.Form(1, 1, token, BigDecimal.ONE, 50, "钥匙", photos));
            assertEquals(1, scenario.countInspections());
            assertEquals(2, review.list(1, RentalReviewApi.Kind.HANDOVER, 0).size());
            assertEquals(5, orders.detail(1L, number).order().status());
            login(customer);
            assertThrows(ServiceException.class, () -> handover.issueCorrection(number, 1));
            login(employee);
            s.setRollbackOnly();
        });
        for (var record : handovers) {
            var check=new RentalReviewApi.Review(1,record.id(),"稽核通过",0);
            tx.executeWithoutResult(s->review.operate(check,RentalReviewApi.Kind.HANDOVER));
            assertThrows(ServiceException.class,()->review.operate(check,RentalReviewApi.Kind.HANDOVER));
        }
        review.rates(new RentalReviewApi.Rate(1,100,500,0,100,0));
        assertTrue(review.configuration(1).rates().contains("hourly"));
        tx.executeWithoutResult(s -> {
            long order = orders.detail(1L, number).order().id();
            int events = scenario.orderEvents(order);
            assertEquals(1, scenario.clearActualReturn(order));
            assertThrows(ServiceException.class, () -> settlement.calculate(charge));
            assertEquals(5, orders.detail(1L, number).order().status());
            assertEquals(events, scenario.orderEvents(order));
            s.setRollbackOnly();
        });
        // 独立模拟首次结算即适用补缴费率，完整验证补缴与回执重放后回滚。
        tx.executeWithoutResult(s -> {
            login(employee);
            scenario.setReturnRates();
            assertEquals(150, settlement.calculate(charge).difference());
            login(customer);
            settlement.confirm(new RentalSettlementApi.Confirmation(number, 1));
            var gateway = mock(PayOrderApi.class);
            when(gateway.createOrder(any())).thenReturn(51L);
            var payment = new MiniPaymentService(new RentalPaymentServiceImpl(stockService, stateService, gateway, paymentMapper, posting), access);
            assertEquals(1, scenario.orderCurrency(number, "USD"));
            assertThrows(ServiceException.class, () ->
                    payment.supplement(access.account(), number, "test", "127.0.0.1"));
            verify(gateway, never()).createOrder(any());
            assertEquals(1, scenario.orderCurrency(number, "CNY"));
            payment.supplement(access.account(), number, "test", "127.0.0.1");
            String ref = scenario.secondPaymentNumber();
            var result = new PayOrderRespDTO();
            result.setId(51L);
            result.setMerchantOrderId(ref);
            result.setChannelCode("wx_lite");
            result.setPrice(150);
            result.setStatus(10);
            payFixture.createOrder(51, "T002");
            result.setChannelOrderNo("T002");
            result.setSuccessTime(java.time.LocalDateTime.now());
            when(gateway.getOrder(51L)).thenReturn(result);
            payment.sync(51, ref);
            payment.sync(51, ref);
            assertEquals(7, orders.detail(null, number).order().status());
            s.setRollbackOnly();
        });
        login(employee);
        assertEquals(0, tx.execute(s -> settlement.calculate(charge)).difference());
        assertEquals(2, tx.execute(s -> settlement.calculate(charge)).revision());
        tx.executeWithoutResult(s -> care.follow(new CustomerCareApi.Follow(1, number, 5, 9, "已回访")));
        long file = stage(evidence, 7);
        assertTrue(metadata.pendingBackups(4L).stream().noneMatch(item -> item.id() == file));
        var job = new FleetOperationApi.RecordForm(1, 1, "A", "SERVICE", "已清洁", false, file, true, true, true);
        assertThrows(ServiceException.class, () -> tx.executeWithoutResult(s -> fleet.register(job)));
        when(permissions.hasAnyPermissions(55L, "haiyu:operations:fleet")).thenReturn(true);
        tx.executeWithoutResult(s -> fleet.register(job));
        tx.executeWithoutResult(s -> fleet.register(job));
        var backup = metadata.pendingBackups(4L).stream().filter(item -> item.id() == file).findFirst().orElseThrow();
        assertTrue(backup.plainBytes() > 0);
        assertThrows(ServiceException.class, () -> metadata.objectKey(9L, file, "image/jpeg"));
        assertDoesNotThrow(() -> competeForBackup(file));
        long photo = stage(evidence, 8);
        var fault = new FleetOperationApi.RecordForm(1, 1, "B", "TIRE", "轮胎", true, photo, false, false, false);
        tx.executeWithoutResult(s -> fleet.register(fault));
        assertEquals(4, scenario.vehicleStatus());
        tx.executeWithoutResult(s -> fleet.restore(new FleetOperationApi.Vehicle(1, 1)));
        scenario.seedKey();
        var issue = new FleetOperationApi.Key(1, 1, "KEY", true, 100);
        tx.executeWithoutResult(s -> fleet.key(issue));
        assertThrows(ServiceException.class, () -> tx.executeWithoutResult(s -> fleet.key(issue)));
        tx.executeWithoutResult(s -> fleet.key(new FleetOperationApi.Key(1, 1, "KEY", false, 0)));
        login(customer);
        assertThrows(ServiceException.class, () -> tx.executeWithoutResult(s ->
                settlement.confirm(new RentalSettlementApi.Confirmation(number, 1))));
        // 后台改价不得改变已生成的结算费率。回滚本次重算，继续验证第二版确认。
        tx.executeWithoutResult(s -> {
            login(employee);
            scenario.setReturnRates();
            var recalculated = settlement.calculate(charge);
            assertEquals(3, recalculated.revision());
            assertEquals(0, recalculated.difference());
            s.setRollbackOnly();
        });
        login(customer);
        tx.executeWithoutResult(s -> settlement.confirm(new RentalSettlementApi.Confirmation(number, 2)));
        assertEquals(7, orders.detail(null, number).order().status());
        assertEquals(1, tx.execute(s -> settlement.summary(number, null)).refunds().get(0).status());
        refund();
        var rating = new CustomerCareApi.Review(number, 5, 4, 5, "满意", "整洁", null);
        tx.executeWithoutResult(s -> care.review(rating));
        assertThrows(ServiceException.class, () -> tx.executeWithoutResult(s -> care.review(rating)));
        long ticket = tx.execute(s -> care.create(new CustomerCareApi.Issue(1, number, 1, "如何开票", null, false)));
        assertEquals(1, care.tickets(null).size());
        tx.executeWithoutResult(status -> {
            assertEquals(1, scenario.hideTicketOrder(number));
            assertNull(care.tickets(null).get(0).orderNo());
            status.setRollbackOnly();
        });
        assertEquals(number, care.tickets(null).get(0).orderNo());
        var close = new CustomerCareApi.Reply(ticket, 1L, 4, null, "已回复");
        assertThrows(ServiceException.class, () -> tx.executeWithoutResult(s -> care.reply(close)));
        long title = tx.execute(s -> provider.title(new MiniProviderService.Title(1, "测试", null)));
        assertEquals("测试", tx.execute(s -> provider.overview()).titles().get(0).name());
        assertEquals(title, tx.execute(s -> provider.title(new MiniProviderService.Title(1, "测试", null))).longValue());
        var invoice = new MiniProviderService.Invoice(number, title, null);
        assertThrows(ServiceException.class, () -> tx.execute(s -> provider.invoice(invoice)));
        scenario.seedInvoiceAccount();
        tx.execute(s -> provider.invoice(invoice));
        assertThrows(ServiceException.class, () -> tx.execute(s -> provider.invoice(invoice)));
        var invoiceQueue=review.list(1,RentalReviewApi.Kind.INVOICE,0);
        var audit=new RentalReviewApi.Review(1,invoiceQueue.get(0).id(),"账单一致",0);
        tx.executeWithoutResult(s->review.operate(audit,RentalReviewApi.Kind.INVOICE));
        assertEquals(2,scenario.invoiceStatus());
        var ids = java.util.stream.IntStream.range(10, 14).mapToObj(i -> stage(evidence, i)).toList();
        String request = tx.execute(s -> identities.identity(new MiniIdentityService.Identity(1, ids, true)));
        assertThrows(ServiceException.class, () -> tx.execute(s -> provider.claim(request, 1)));
        tx.execute(s -> provider.claim(request, 2));
        assertTrue(queue.identityReady("identity:" + request, 4, "local:v1"));
        assertFalse(queue.identityReady("identity:" + request, 4, "local:v2"));
        String identity = "123456789012345678";
        tx.executeWithoutResult(s -> identities.verifiedDocuments(request, 2, new MiniIdentityService.Documents(
                "测试", identity, "测试", identity, "C1", null, day.minusDays(15), day.plusYears(1), "ref", true)));
        assertFalse(queue.identityReady("identity:" + request, 4, "local:v1"));
        var confirm = new MiniIdentityService.Confirmation(request, true);
        login(employee);
        assertThrows(ServiceException.class, () -> tx.executeWithoutResult(s -> identities.confirm(confirm)));
        assertThrows(ServiceException.class, () -> tx.execute(s -> care.history(ticket, null)));
        tx.executeWithoutResult(status -> {
            care.reply(close);
            assertEquals(1, care.history(ticket, 1L).size());
            status.setRollbackOnly();
        });
        assertTrue(tx.execute(s -> care.history(ticket, 1L)).isEmpty());
        tx.executeWithoutResult(s -> care.reply(close));
        assertThrows(ServiceException.class, () -> tx.executeWithoutResult(s -> care.reply(close)));
        login(customer);
        assertEquals(1, tx.execute(s -> care.history(ticket, null)).size());
        tx.executeWithoutResult(s -> identities.confirm(confirm));
        verifyPhoneOwnership(customer, employee);
        assertTrue(access.profile().qualified());
        assertThrows(ServiceException.class, () -> tx.executeWithoutResult(s ->
                ledger.saveResult(ledger.lock(request), 5, new byte[]{1})));
        assertEquals(4, tx.execute(s -> ledger.lock(request)).status());
        TenantContextHolder.setTenantId(9L);
        try {
            assertThrows(ServiceException.class, () -> tx.execute(s -> ledger.lock(request)));
        } finally {
            TenantContextHolder.setTenantId(8L);
        }
        scenario.seedCreditAccount();
        tx.executeWithoutResult(s -> {
            scenario.releaseStock();
            String next = book(quote());
            String evaluation = provider.credit(new MiniProviderService.Order(next, true));
            provider.claim(evaluation, 3);
            provider.verifiedCredit(evaluation, 3, new MiniProviderService.Credit(800, 30000, 650, "CR",
                    day.plusDays(30).atStartOfDay()));
            assertEquals(30000, orders.detail(null, next).order().deposit());
            provider.authorized(evaluation, 3, "AUTH", 20000);
            provider.authorized(evaluation, 3, "AUTH", 20000);
            assertEquals(10000, orders.detail(null, next).order().deposit());
            rental.cancel(next, "取消行程");
            String release = scenario.releaseAction();
            provider.released(3, release, "CLEAR", 20000);
            assertEquals(1, scenario.countReleasedDeposits());
            s.setRollbackOnly();
        });
        tx.executeWithoutResult(s -> {
            scenario.releaseStock();
            checkReceipts(provider);
            s.setRollbackOnly();
        });
        login(employee);
        tx.executeWithoutResult(s -> {
            scenario.releaseStock();
            transfers.apply(new FleetTransferApi.Application(1, 1, 2, "补充库存", day.atStartOfDay(), day.plusDays(1).atStartOfDay()));
            long transfer = transfers.pending(1).get(0).id();
            var approval = new FleetTransferApi.Decision(1, transfer, 2);
            assertThrows(ServiceException.class, () -> transfers.process(approval));
            scenario.changeApplicant(transfer);
            transfers.process(approval);
            transfers.process(new FleetTransferApi.Decision(1, transfer, 3));
            assertThrows(ServiceException.class, () -> transfers.process(new FleetTransferApi.Decision(2, transfer, 4)));
            var all = new DeptDataPermissionRespDTO();
            all.setDeptIds(Set.of(10L,20L));
            when(permissions.getDeptDataPermission(55L)).thenReturn(all);
            transfers.process(new FleetTransferApi.Decision(2, transfer, 4));
            assertEquals(2, scenario.vehicleStore());
            assertEquals(0, scenario.countOldStock());
            s.setRollbackOnly();
        });
    }

    private void checkReceipts(MiniProviderService provider) {
        var mapper=new com.fasterxml.jackson.databind.ObjectMapper().findAndRegisterModules();
        var secret=new ProviderCredentials("fixture",java.util.UUID.randomUUID().toString(),null,
                Map.of("receiptSecret",java.util.UUID.randomUUID().toString()));
        var privacy=new CustomerPrivacyServiceImpl(Base64.getEncoder().encodeToString(new byte[32]));
        var receipts=new ChannelReceiptService(posting, changes, runtime, callbacks, metadata, provider,privacy,mapper,null, contracts, creditDeposits);
        when(runtime.receipt(anyLong(),anyString(),eq("local:v1"))).thenReturn(secret);
        when(runtime.require("CREDIT")).thenReturn(new ProviderRuntime.Route(8,3,"CREDIT",Provider.WECHAT,"local:v1","test"));
        when(runtime.require("INVOICE")).thenReturn(new ProviderRuntime.Route(8,5,"INVOICE",Provider.WECHAT,"local:v1","test"));
        var http=mock(MiniVendorHttp.class);
        when(http.bridge(anyString(),anyLong(),anyString(),anyString(),any(),anyString())).thenReturn(mapper.createObjectNode().put("status","SUCCESS"));
        var worker=new MiniProviderJob(null,queue,provider,null,http,runtime,mapper,privacy);
        String next=book(quote());
        String key=provider.credit(new MiniProviderService.Order(next,true));
        worker.process(8);
        assertEquals("WAIT",scenario.receiptState(key));
        assertEquals(30000,orders.detail(null,next).order().deposit());
        String invoiceKey=scenario.invoiceRequest();
        assertEquals("WAIT",scenario.receiptState(invoiceKey));
        assertEquals(2,scenario.invoiceStatus());
        long amount=scenario.invoiceAmount();
        var bill=mapper.createObjectNode().put("request",invoiceKey).put("tenant",8).put("service","INVOICE")
                .put("account",5).put("action","SUBMIT").put("status","SUCCESS").put("reference","fixture-invoice")
                .put("invoiceCode","IN100").put("pdf",Base64.getEncoder().encodeToString("%PDF-1.4 test fixture".getBytes()))
                .put("amountCent",amount+1);
        assertThrows(ServiceException.class,()->callback(receipts,bill,secret.apiSecret()));
        assertDoesNotThrow(()->callback(receipts,bill.put("amountCent",amount),secret.apiSecret()));
        assertEquals(3,scenario.invoiceStatus());
        scenario.expireBeforeCredit(next);
        scenario.makeDispatchDue(key);
        worker.process(8);
        verify(http).bridge(eq("CREDIT"),eq(3L),eq("SUBMIT"),eq(key),any(),eq("local:v1"));
        verify(http).bridge(eq("CREDIT"),eq(3L),eq("QUERY"),eq(key),any(),eq("local:v1"));
        assertEquals("WAIT",scenario.receiptState(key));
        var event=mapper.createObjectNode().put("request",key).put("tenant",8).put("service","CREDIT")
                .put("account",3).put("action","SUBMIT").put("status","SUCCESS").put("reference","fixture-credit")
                .put("score",800).put("limit",30000).put("threshold",650).put("authorization","auth")
                .put("untilUtc",day.plusDays(30).atStartOfDay().toString()).put("frozenCent",20000);
        assertThrows(ServiceException.class,()->callback(receipts,event,"wrong-key"));
        assertThrows(ServiceException.class,()->callback(receipts,event.put("tenant",9),secret.apiSecret()));
        event.put("tenant",8);
        assertThrows(ServiceException.class,()->callback(receipts,event.put("frozenCent",1),secret.apiSecret()));
        event.put("frozenCent",20000);
        assertDoesNotThrow(()->callback(receipts,event,secret.apiSecret()));
        assertDoesNotThrow(()->callback(receipts,event,secret.apiSecret()));
        assertEquals("REVERSE",scenario.receiptState(key));
        String reverse="reverse:"+key;
        worker.process(8);
        verify(http).bridge(eq("CREDIT"),eq(3L),eq("REVERSE"),eq(reverse),any(),eq("local:v1"));
        assertEquals("WAIT",scenario.receiptState(reverse));
        event.put("request",reverse).put("action","REVERSE").put("amountCent",20000);
        assertDoesNotThrow(()->callback(receipts,event,secret.apiSecret()));
        assertEquals("SUCCESS",scenario.receiptState(reverse));
        scenario.seedSmsReceipt();
        verifyChannelScope();
        event.put("request","SMS:test").put("action","MESSAGE").put("service","SMS").put("delivery","DELIVERED");
        assertThrows(ServiceException.class,()->callback(receipts,event,secret.field("receiptSecret")));
        event.put("request","").put("reference","fixture-sms").put("delivery","ACCEPTED");
        assertThrows(ServiceException.class,()->callback(receipts,event,secret.field("receiptSecret")));
        event.put("delivery","DELIVERED");
        assertDoesNotThrow(()->callback(receipts,event,secret.field("receiptSecret")));
        assertDoesNotThrow(() -> callback(receipts, event, secret.field("receiptSecret")));
        event.put("status", "REJECTED");
        assertThrows(ServiceException.class, () -> callback(receipts, event, secret.field("receiptSecret")));
        assertEquals("SUCCESS",scenario.receiptState("SMS:test"));
    }

    /** 从部分门店权限切换为全企业范围，仍不允许人工重发等待送达的短信。 */
    private void verifyChannelScope() {
        var scope = new DeptDataPermissionRespDTO();
        scope.setAll(false);
        when(permissions.getDeptDataPermission(anyLong())).thenReturn(scope);
        assertThrows(ServiceException.class, () -> channelTasks.jobs(0));
        scope.setAll(true);
        var sms = channelTasks.jobs(0).stream().filter(row -> "SMS:test".equals(row.number()))
                .findFirst().orElseThrow();
        assertThrows(ServiceException.class, () -> channelTasks.retry(sms.id(), "送达状态未知"));
        assertEquals("WAIT", scenario.receiptState("SMS:test"));
        when(runtime.tenant()).thenReturn(9L);
        try {
            assertTrue(channelTasks.jobs(0).isEmpty());
        } finally {
            when(runtime.tenant()).thenReturn(8L);
            scope.setAll(false);
            scope.setDeptIds(Set.of(10L));
        }
    }

    private void callback(ChannelReceiptService service,com.fasterxml.jackson.databind.JsonNode data,String secret)
            throws Exception {
        byte[] bytes=data.toString().getBytes(java.nio.charset.StandardCharsets.UTF_8);
        var mac=javax.crypto.Mac.getInstance("HmacSHA256");
        mac.init(new javax.crypto.spec.SecretKeySpec(secret.getBytes(java.nio.charset.StandardCharsets.UTF_8),"HmacSHA256"));
        long time=java.time.Instant.now().getEpochSecond();
        var hex=java.util.HexFormat.of();
        String hash=hex.formatHex(java.security.MessageDigest.getInstance("SHA-256").digest(bytes));
        byte[] value=("callback\n"+time+"\n"+hash).getBytes(java.nio.charset.StandardCharsets.UTF_8);
        service.accept(time,hex.formatHex(mac.doFinal(value)),bytes);
    }

    private void refund() {
        var api = mock(cn.iocoder.yudao.module.pay.api.refund.PayRefundApi.class);

        var properties = new PayProperties();
        var reviewers = mock(FinanceReviewer.class);
        when(reviewers.authorized(anyLong(), any(), any(), anyBoolean())).thenReturn(true);
        var intent = MiniMapperFixture.transactional(new RefundIntentServiceImpl(refundMapper, stores, reviewers),
                RefundIntentApi.class, tx.getTransactionManager());
        var refunds = MiniMapperFixture.transactional(new RentalRefundServiceImpl(properties, intent, api, posting),
                RentalRefundServiceImpl.class, tx.getTransactionManager());
        String no = scenario.refundNumber();
        long member=access.account().member();
        var approval = new RefundApprovalServiceImpl(refundMapper, stores, reviewers);
        var check=new RentalReviewApi.Review(1,scenario.refundId(),"核对无误",0);
        properties.setHistoryNotificationsEnabled(true);
        assertThrows(ServiceException.class, () -> refunds.submitApproved(1L, check.id(), check.reason(), "127.0.0.1"));
        properties.setTransactionsEnabled(true);
        payFixture.approvalPolicy();
        login(71);
        SecurityFrameworkUtils.getLoginUser().setUserType(UserTypeEnum.ADMIN.getValue());
        tx.executeWithoutResult(s->approval.approve(check.storeId(), check.id(), ApprovalStageEnum.FIRST, check.reason()));
        assertThrows(ServiceException.class,()->approval.approve(check.storeId(), check.id(), ApprovalStageEnum.FINANCE, check.reason()));
        assertThrows(ServiceException.class, () -> tx.execute(s -> refunds.submitApproved(1L, check.id(), check.reason(), "127.0.0.1")));
        verifyNoInteractions(api);
        login(72);
        SecurityFrameworkUtils.getLoginUser().setUserType(UserTypeEnum.ADMIN.getValue());
        tx.executeWithoutResult(s->approval.approve(check.storeId(), check.id(), ApprovalStageEnum.FINANCE, check.reason()));
        verifyInterruptedRefund(intent, api, check.id(), no);
        when(reviewers.authorized(eq(71L), any(), eq(ApprovalStageEnum.FIRST), eq(false))).thenReturn(false);
        assertThrows(ServiceException.class, () -> refunds.submitApproved(1L, check.id(), check.reason(), "127.0.0.1"));
        verifyNoInteractions(api);
        assertDoesNotThrow(() -> RefundCrashWorker.run(check.id()));

        assertEquals(1, payFixture.pending());
        assertEquals(1, recovery.pending().size());
        assertTrue(recovery.pending().get(0).refund());
        assertEquals(90L, recovery.pending().get(0).payId());
        assertEquals(1, payFixture.audits());
        // 模拟通知先于同步回填：完整入账事务回滚后，原意图仍可用同一编号找回。
        var early = new cn.iocoder.yudao.module.pay.api.refund.dto.PayRefundRespDTO();
        early.setId(90L);
        early.setMerchantRefundId(no);
        early.setMerchantOrderId(payFixture.paymentNumber());
        early.setRefundPrice(20000);
        early.setChannelCode("wx_lite");
        early.setSuccessTime(java.time.LocalDateTime.now());
        early.setStatus(10);
        when(api.getRefund(90L)).thenReturn(early);
        TenantContextHolder.setTenantId(9L);
        try {
            assertThrows(ServiceException.class, () -> refunds.reconcile(90, no));
        } finally {
            TenantContextHolder.setTenantId(8L);
        }
        tx.executeWithoutResult(status -> {
            status.setRollbackOnly();
            refunds.reconcile(90L, no);
            refunds.reconcile(90L, no);
            assertEquals(1, payFixture.ledgerEntries());
        });
        assertEquals(0, payFixture.ledgerEntries());
        assertEquals(1, payFixture.pending());
        refunds.submitApproved(check.storeId(), check.id(), check.reason(), "127.0.0.1");
        refunds.submitApproved(check.storeId(), check.id(), check.reason(), "127.0.0.1");
        verify(api, never()).createRefund(any());
        assertEquals(1, payFixture.audits());
        assertEquals(3,scenario.refundStatus());
        login(member);
        var result = new cn.iocoder.yudao.module.pay.api.refund.dto.PayRefundRespDTO();
        result.setStatus(10);
        result.setSuccessTime(java.time.LocalDateTime.now());
        result.setChannelCode("wx_lite");
        result.setMerchantOrderId(scenario.firstPaymentNumber());
        result.setMerchantRefundId(no);
        properties.setTransactionsEnabled(false);
        result.setId(90L);
        result.setRefundPrice(1);
        when(api.getRefund(90L)).thenReturn(result);
        assertThrows(ServiceException.class, () -> tx.executeWithoutResult(s -> refunds.reconcile(90, no)));
        result.setRefundPrice(20000);
        tx.executeWithoutResult(s -> refunds.reconcile(90, no));
        tx.executeWithoutResult(s -> refunds.reconcile(90, no));
        assertEquals(1, scenario.countRefundEntries());
    }

    private void competeForBackup(long file) throws Exception {
        var pool = Executors.newFixedThreadPool(2);
        var gate = new CountDownLatch(1);
        java.util.concurrent.Callable<Integer> acquire = () -> {
            try {
                TenantContextHolder.setTenantId(8L);
                gate.await();
                return leases.claimBackup(4L, file);
            } finally {
                TenantContextHolder.clear();
            }
        };
        try {
            var first = pool.submit(acquire);
            var second = pool.submit(acquire);
            gate.countDown();
            assertEquals(1, first.get() + second.get());
            assertTrue(metadata.pendingBackups(4L).stream().noneMatch(item -> item.id() == file));
            leases.finishBackup(4L, file, 1);
            assertEquals(0, leases.claimBackup(4L, file));
        } finally {
            pool.shutdownNow();
        }
    }

    private long stage(PrivateEvidenceApi service, int i) {
        return tx.execute(s -> {
            try {
                return service.stage(image(i));
            } catch (java.io.IOException ex) {
                throw new IllegalStateException(ex);
            }
        });
    }

    @org.junit.jupiter.api.io.TempDir
    java.nio.file.Path directory;

    private org.springframework.mock.web.MockMultipartFile image(int index) {
        var image = new java.awt.image.BufferedImage(20, 20, java.awt.image.BufferedImage.TYPE_INT_RGB);
        var graphics = image.createGraphics();
        graphics.setColor(new java.awt.Color((30 * index) % 256, 0, 0));
        graphics.fillRect(0, 0, 20, 20);
        graphics.dispose();
        var bytes = new java.io.ByteArrayOutputStream();
        try {
            javax.imageio.ImageIO.write(image, "jpeg", bytes);
        } catch (java.io.IOException ex) {
            throw new IllegalStateException(ex);
        }
        return new org.springframework.mock.web.MockMultipartFile("file", bytes.toByteArray());
    }

    private boolean available() {
        return catalog.cars(1, day.atTime(10, 0), day.plusDays(1).atTime(10, 0)).get(0).available();
    }

    private long compete(long user, RentalReservationApi.Offer offer, CountDownLatch gate) throws Exception {
        login(user);
        try {
            gate.await();
            book(offer);
            return user;
        } catch (ServiceException conflict) {
            assertTrue(conflict.getMessage().contains("占用") || conflict.getMessage().contains("锁车"));
            return 0;
        } finally {
            clear();
        }
    }

    private void verifyOutbox() {
        String key = "NOTICE:receipt-fixture";
        assertEquals(1, events.prepare());
        tx.executeWithoutResult(status -> {
            callbacks.finish(key, "SUCCESS", new byte[32]);
            assertEquals(1, outbox.pending().size());
            status.setRollbackOnly();
        });
        assertTrue(outbox.pending().isEmpty());
        tx.executeWithoutResult(status -> callbacks.finish(key, "SUCCESS", new byte[32]));
        long id = outbox.pending().get(0);
        TenantContextHolder.setTenantId(9L);
        try {
            assertTrue(outbox.pending().isEmpty());
            assertNull(outbox.claim(id));
        } finally {
            TenantContextHolder.setTenantId(8L);
        }
        var tenants = mock(cn.iocoder.yudao.framework.tenant.core.service.TenantFrameworkService.class);
        when(tenants.getTenantIdList()).thenReturn(List.of(8L, 9L));
        var received = new java.util.ArrayList<String>();
        var job = new ReceiptOutboxJob(tenants, outbox, event -> {
            assertFalse(org.springframework.transaction.support.TransactionSynchronizationManager
                    .isActualTransactionActive());
            assertFalse(event.payload().contains("receipt-fixture"));
            received.add(event.uid());
            if (received.size() == 1) {
                throw new IllegalStateException("模拟消息队列断连");
            }
            return true;
        });
        job.run();
        assertEquals(4, events.state(id));
        job.run();
        assertEquals(1, received.size());
        assertEquals(1, events.due(id));
        var expired = outbox.claim(id);
        assertNotNull(expired);
        assertNull(outbox.claim(id));
        assertEquals(1, events.expire(id));
        job.run();
        assertEquals(2, received.size());
        assertEquals(received.get(0), received.get(1));
        assertEquals(3, events.state(id));
        assertFalse(outbox.finish(expired, false));
        assertTrue(outbox.pending().isEmpty());
    }

    private void verifyPhoneOwnership(long customer, long employee) {
        var first = new CustomerIdentityApi.Phone(new byte[32], new byte[]{1, 2}, "1200");
        var secondDigest = new byte[32];
        secondDigest[0] = 1;
        var second = new CustomerIdentityApi.Phone(secondDigest, new byte[]{2, 3}, "1300");
        tx.executeWithoutResult(status -> {
            Long owner = proofApi.lockOwnCustomer();
            assertNotNull(owner);
            proofApi.rebind(owner, first, second);
            assertEquals(2, inbox.phoneStatus(owner, first.digest()));
            assertEquals(1, inbox.phoneStatus(owner, second.digest()));
            login(employee);
            try {
                assertThrows(ServiceException.class, () -> proofApi.rebind(owner, second, first));
            } finally {
                login(customer);
                status.setRollbackOnly();
            }
        });
    }

    private void verifyLocalRecovery(String key, long id, byte[] expected) throws java.io.IOException {
        String object = metadata.objectKey(8L, id, "application/pdf");
        var replica = java.nio.file.Files.createTempDirectory(directory, "restore-");
        var recovered = replica.resolve(object).normalize();
        assertTrue(recovered.startsWith(replica.resolve("8")));
        java.nio.file.Files.createDirectories(recovered.getParent());
        java.nio.file.Files.copy(directory.resolve(object), recovered);
        var files = new PrivateEvidenceServiceImpl(metadata, access, replica.toString(), key);
        assertArrayEquals(expected, files.read(8L, id, "application/pdf"));
        // 同长度的副本也必须通过认证，不能仅以备份时的长度检查作为恢复依据。
        byte[] copy = java.nio.file.Files.readAllBytes(recovered);
        copy[copy.length - 1] ^= 1;
        java.nio.file.Files.write(recovered, copy);
        assertThrows(IllegalStateException.class, () -> files.read(8L, id, "application/pdf"));

        java.nio.file.Files.write(recovered, java.util.Arrays.copyOf(copy, copy.length - 1));
        assertThrows(IllegalStateException.class, () -> files.read(8L, id, "application/pdf"));
    }

    private void verifyVehicleSwap(String number) {
        var swap = new RentalChangeApi.Proposal(number, 1L, "SWAP", null, null, null,
                "同车型换车", 1, 0L, 201L);
        long order = orders.detail(1L, number).order().id();
        assertEquals(1, scenario.orderEvents(order));
        tx.executeWithoutResult(s -> {
            scenario.seedReplacement();
            scenario.seedReplacementDays(1);
            assertThrows(ServiceException.class, () -> changes.submit(swap));
            assertEquals(1, orders.lock(1L, number).vehicle());
            assertEquals(2, scenario.stockOwned(order));
            assertEquals(1, scenario.orderEvents(order));
            s.setRollbackOnly();
        });
        tx.executeWithoutResult(s -> {
            scenario.seedReplacement();
            scenario.seedReplacementDays(2);
            assertEquals(3, changes.submit(swap).status());
            assertEquals(201, orders.lock(1L, number).vehicle());
            assertEquals(2, scenario.stockOwned(order));
            assertEquals(2, scenario.orderEvents(order));
            s.setRollbackOnly();
        });
        assertEquals(1, scenario.orderEvents(order));
    }

    /** 续租试算成功后维修先占新增日，提交必须保留原租期和事件版本。 */
    private void verifyExtensionConflict(String number, long order) {
        var extension = new RentalChangeApi.Proposal(number, null, "EXTEND", null,
                day.plusDays(2).atTime(10, 0), null, "继续用车", null, null);
        var estimate = tx.execute(s -> changes.preview(extension));
        var submit = new RentalChangeApi.Proposal(number, null, extension.action(), null, extension.end(),
                null, extension.reason(), estimate.revision(), estimate.difference());
        int events = scenario.orderEvents(order);
        int occupied = scenario.stockOwned(order);
        tx.executeWithoutResult(s -> {
            var vehicles = new FleetVehicleServiceImpl(session.getMapper(FleetOperationMapper.class), access);
            vehicles.block(8, 1, 1, 901, 2);
            var failure = assertThrows(ServiceException.class, () -> changes.submit(submit));
            assertTrue(failure.getMessage().contains("车辆已占用"));
            assertEquals(occupied, scenario.stockOwned(order));
            assertEquals(events, scenario.orderEvents(order));
            s.setRollbackOnly();
        });
    }

    /** 对同一待支付订单分别注入缺日、旧写版本和重复事件，检查真实事务边界。 */
    private void verifyOrderTransaction(long order) {
        long tenant = 8L;
        var mapper = session.getMapper(RentalOrderStateMapper.class);
        var original = tx.execute(s -> mapper.lockState(tenant, order));
        int flows = scenario.orderFlows(order);
        int events = scenario.orderEvents(order);
        assertThrows(IllegalTransactionStateException.class, () -> stockService.release(tenant, order, true));
        assertThrows(ServiceException.class, () -> tx.execute(s -> stateService.lockStatus(9L, order)));
        assertThrows(ServiceException.class, () -> tx.executeWithoutResult(s -> {
            assertEquals(1, scenario.hideStockDay(order, day));
            stockService.release(tenant, order, true);
        }));
        tx.executeWithoutResult(s -> {
            assertEquals(0, mapper.markException(tenant, order, original.status(), original.version() + 1));
            assertEquals(original, mapper.lockState(tenant, order));
        });
        var conflict = assertThrows(DuplicateKeyException.class, () -> tx.executeWithoutResult(s -> {
            stateService.lockVersion(tenant, order, original.status());
            stockService.release(tenant, order, true);
            stateService.latePayment(tenant, order, original.status());
            assertEquals(events + 1, scenario.orderEvents(order));
            stateService.record(tenant, order, original.status(), original.status(), null, 4, "重复登记相同版本");
        }));
        assertTrue(conflict.getMessage().contains("uk_tenant_aggregate_event"));
        assertEquals(original, tx.execute(s -> mapper.lockState(tenant, order)));
        assertEquals(flows, scenario.orderFlows(order));
        assertEquals(events, scenario.orderEvents(order));
        assertEquals(2, scenario.stockOwned(order));
    }

    /** 独立临时库串行采样。每次提交真实下单事务并取消释放库存，不代替并发压测。 */
    @Test
    @Tag("capacity")
    void sampleRentalOperations() {
        quote();
        certify();
        int samples = 100;
        long[] search = new long[samples];
        long[] estimate = new long[samples];
        long[] create = new long[samples];
        long[] detail = new long[samples];
        long start = System.nanoTime();
        for (int i = 0; i < samples; i++) {
            long before = System.nanoTime();
            assertTrue(available());
            long found = System.nanoTime();
            var offer = quote();
            long quoted = System.nanoTime();
            String number = book(offer);
            long booked = System.nanoTime();
            assertEquals(1, orders.detail(null, number).order().status());
            long read = System.nanoTime();
            tx.executeWithoutResult(status -> rental.cancel(number, "隔离容量采样"));
            search[i] = found - before;
            estimate[i] = quoted - found;
            create[i] = booked - quoted;
            detail[i] = read - booked;
            if (i == 0) {
                assertTrue(payFixture.createdInUtc(number));
            }
        }
        System.out.printf("Rental sample count=%d totalMs=%d%n", samples, (System.nanoTime() - start) / 1_000_000);
        printLatency("search", search);
        printLatency("estimate", estimate);
        printLatency("create", create);
        printLatency("detail", detail);
    }

    private static void printLatency(String operation, long[] nanos) {
        java.util.Arrays.sort(nanos);
        System.out.printf(java.util.Locale.ROOT, "Rental sample %s p95Ms=%.3f p99Ms=%.3f%n", operation,
                nanos[(int) Math.ceil(nanos.length * 0.95) - 1] / 1_000_000.0,
                nanos[(int) Math.ceil(nanos.length * 0.99) - 1] / 1_000_000.0);
    }

    /** 先提交测试意图，再从独立事务查证，避免测试自身持有退款锁。 */
    private void verifyInterruptedRefund(RefundIntentApi intent,
                                         cn.iocoder.yudao.module.pay.api.refund.PayRefundApi api,
                                         long id, String number) {
        assertEquals(1, payFixture.interruptBeforePay(id));
        try {
            assertEquals(id, session.getMapper(PaymentRecoveryMapper.class).oldestUnbound(8, 30));
            assertFalse(intent.inspect(1L, id, "提交前中断，无原生凭据"));
            assertThrows(ServiceException.class, () -> intent.prepare(1L, id, "禁止自动补发"));
            tx.executeWithoutResult(status -> {
                status.setRollbackOnly();
                assertEquals(1, payFixture.createRefund(number));
                assertEquals(1, payFixture.awaitingProvider());
                assertTrue(intent.inspect(1L, id, "请求在途，仅绑定编号"));
                assertEquals(0, payFixture.pending());
                assertTrue(recovery.pending().stream().noneMatch(task -> task.refund()));
                assertEquals(0, payFixture.ledgerEntries());
            });
            verifyNoInteractions(api);
        } finally {
            assertEquals(1, payFixture.restoreApprovedFixture(id));
        }
    }

}
