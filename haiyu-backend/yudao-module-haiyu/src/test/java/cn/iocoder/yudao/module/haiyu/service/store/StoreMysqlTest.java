package cn.iocoder.yudao.module.haiyu.service.store;

import cn.iocoder.yudao.framework.common.biz.system.permission.dto.DeptDataPermissionRespDTO;
import cn.iocoder.yudao.framework.common.enums.UserTypeEnum;
import cn.iocoder.yudao.framework.common.exception.ServiceException;
import cn.iocoder.yudao.framework.datapermission.core.rule.dept.DeptDataPermissionRule;
import cn.iocoder.yudao.framework.security.core.LoginUser;
import cn.iocoder.yudao.framework.security.core.service.SecurityFrameworkService;
import cn.iocoder.yudao.framework.tenant.core.context.TenantContextHolder;
import cn.iocoder.yudao.framework.tenant.core.util.TenantUtils;
import cn.iocoder.yudao.module.haiyu.controller.admin.platform.PlatformOverviewController;
import cn.iocoder.yudao.module.haiyu.controller.admin.platform.vo.PlatformGrantReqVO;
import cn.iocoder.yudao.module.haiyu.controller.admin.report.BusinessReportController;
import cn.iocoder.yudao.module.haiyu.controller.admin.store.StoreController;
import cn.iocoder.yudao.module.haiyu.controller.admin.store.vo.StorePageReqVO;
import cn.iocoder.yudao.module.haiyu.controller.admin.store.vo.StoreSaveReqVO;
import cn.iocoder.yudao.module.haiyu.dal.mysql.operations.StoreOrderMapper;
import cn.iocoder.yudao.module.haiyu.dal.mysql.operations.StoreStockMapper;
import cn.iocoder.yudao.module.haiyu.dal.mysql.operations.StoreVehicleMapper;
import cn.iocoder.yudao.module.haiyu.dal.mysql.operations.WorkspaceMapper;
import cn.iocoder.yudao.module.haiyu.dal.mysql.platform.BusinessDefaultsMapper;
import cn.iocoder.yudao.module.haiyu.dal.mysql.platform.PlatformOverviewMapper;
import cn.iocoder.yudao.module.haiyu.dal.mysql.platform.TenantCapabilityMapper;
import cn.iocoder.yudao.module.haiyu.dal.mysql.report.BusinessReportMapper;
import cn.iocoder.yudao.module.haiyu.dal.mysql.report.StoreBusinessDay;
import cn.iocoder.yudao.module.haiyu.dal.mysql.store.StoreMapper;
import cn.iocoder.yudao.module.haiyu.framework.datapermission.HaiyuDataPermissionConfiguration;
import cn.iocoder.yudao.module.haiyu.service.operations.StoreOperationsServiceImpl;
import cn.iocoder.yudao.module.haiyu.service.operations.WorkspaceServiceImpl;
import cn.iocoder.yudao.module.haiyu.service.platform.PlatformOverviewService;
import cn.iocoder.yudao.module.haiyu.service.platform.PlatformOverviewServiceImpl;
import cn.iocoder.yudao.module.haiyu.service.provider.ProviderAccountService.Provider;
import cn.iocoder.yudao.module.haiyu.service.report.BusinessReportService;
import cn.iocoder.yudao.module.haiyu.service.report.BusinessReportServiceImpl;
import cn.iocoder.yudao.module.haiyu.service.report.OperationsDataSets;
import cn.iocoder.yudao.module.haiyu.service.tenant.BusinessDefaultsService;
import cn.iocoder.yudao.module.haiyu.support.MapperFixture;
import cn.iocoder.yudao.module.system.api.dept.DeptApi;
import cn.iocoder.yudao.module.system.api.permission.PermissionApi;
import org.apache.poi.ss.usermodel.WorkbookFactory;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.condition.EnabledIfEnvironmentVariable;
import org.mybatis.spring.SqlSessionTemplate;
import org.springframework.aop.support.AopUtils;
import org.springframework.context.annotation.AnnotationConfigApplicationContext;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import org.springframework.jdbc.datasource.DataSourceTransactionManager;
import org.springframework.jdbc.datasource.DriverManagerDataSource;
import org.springframework.mock.web.MockHttpServletResponse;
import org.springframework.security.access.AccessDeniedException;
import org.springframework.security.authentication.UsernamePasswordAuthenticationToken;
import org.springframework.security.config.annotation.method.configuration.EnableMethodSecurity;
import org.springframework.security.core.context.SecurityContextHolder;
import org.springframework.test.util.ReflectionTestUtils;
import org.springframework.transaction.annotation.EnableTransactionManagement;
import org.springframework.transaction.support.TransactionTemplate;

import java.io.ByteArrayInputStream;
import java.io.IOException;
import java.math.BigDecimal;
import java.time.LocalDate;
import java.time.LocalDateTime;
import java.time.ZoneId;
import java.time.ZoneOffset;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.concurrent.CountDownLatch;
import java.util.concurrent.Executors;
import java.util.concurrent.Future;
import java.util.concurrent.TimeUnit;
import java.util.concurrent.TimeoutException;
import java.util.concurrent.atomic.AtomicReference;
import javax.sql.DataSource;

import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.Mockito.*;

/** 仅使用临时实例中单独创建的空测试库，拒绝默认端口及业务库。 */
@EnabledIfEnvironmentVariable(named = "HAIYU_STORE_TEST_PORT", matches = "[0-9]+")
class StoreMysqlTest {

    @Configuration
    @EnableTransactionManagement
    @EnableMethodSecurity
    static class Config {
        @Bean
        DataSourceTransactionManager transactions(DataSource db) {
            return new DataSourceTransactionManager(db);
        }
    }

    private final PermissionApi permissions = mock(PermissionApi.class);
    private final SecurityFrameworkService security = mock(SecurityFrameworkService.class);
    private final AnnotationConfigApplicationContext context = new AnnotationConfigApplicationContext();
    private StoreService stores;
    private SqlSessionTemplate session;
    private StoreMapper mapper;

    @BeforeEach
    void setup() throws Exception {
        int port = Integer.parseInt(System.getenv("HAIYU_STORE_TEST_PORT"));
        assertTrue(port > 1024 && port != 3306);
        DataSource db = new DriverManagerDataSource("jdbc:mysql://127.0.0.1:" + port
                + "/haiyu_store_test?allowPublicKeyRetrieval=true&useSSL=false", "root", System.getenv("MYSQL_PWD"));
        DeptDataPermissionRule rule = new DeptDataPermissionRule(permissions);
        new HaiyuDataPermissionConfiguration().haiyuStoreDataPermissionRuleCustomizer().customize(rule);
        session = MapperFixture.session(db, rule);
        session.getConfiguration().addMapper(StoreMapper.class);
        session.getConfiguration().addMapper(TenantCapabilityMapper.class);
        session.getConfiguration().addMapper(StoreVehicleMapper.class);
        session.getConfiguration().addMapper(StoreStockMapper.class);
        session.getConfiguration().addMapper(StoreOrderMapper.class);
        mapper = session.getMapper(StoreMapper.class);
        context.register(Config.class, StoreServiceImpl.class, StoreController.class,
                BusinessReportServiceImpl.class, BusinessReportController.class, PlatformOverviewController.class);
        context.registerBean(BusinessReportMapper.class, () -> session.getMapper(BusinessReportMapper.class));
        context.registerBean(PlatformOverviewService.class, () -> mock(PlatformOverviewService.class));
        context.registerBean(DataSource.class, () -> db);
        context.registerBean(StoreMapper.class, () -> mapper);
        context.registerBean(PermissionApi.class, () -> permissions);
        when(permissions.areTenantPermissionsEnabled(anySet())).thenReturn(true);
        context.registerBean(DeptApi.class, () -> mock(DeptApi.class));
        context.registerBean("ss", SecurityFrameworkService.class, () -> security);
        context.refresh();
        stores = context.getBean(StoreService.class);
        assertTrue(AopUtils.isAopProxy(stores));
        login(10L, Set.of(11L), false);
    }

    private void login(long tenant, Set<Long> departments, boolean all) {
        LoginUser user = new LoginUser().setId(99L).setTenantId(tenant).setUserType(UserTypeEnum.ADMIN.getValue());
        SecurityContextHolder.getContext().setAuthentication(
                new UsernamePasswordAuthenticationToken(user, null, List.of()));
        TenantContextHolder.setTenantId(tenant);
        when(permissions.getDeptDataPermission(99L))
                .thenReturn(new DeptDataPermissionRespDTO().setAll(all).setDeptIds(departments));
    }

    @AfterEach
    void clear() {
        context.close();
        SecurityContextHolder.clearContext();
        TenantContextHolder.clear();
    }

    @Test
    void realTenantAndDeptInterceptorsAlsoRestrictUnscopedMapperReads() {
        assertEquals(1, mapper.selectList(null).size());
        assertEquals("A", stores.getStore(1L).getStoreName());
        assertThrows(ServiceException.class, () -> stores.getStore(2L));
        assertThrows(ServiceException.class, () -> stores.getStore(3L));
        assertThrows(ServiceException.class, () -> stores.getStore(5L));
        assertEquals(1L, stores.getPage(new StorePageReqVO()).getTotal());
        login(20L, Set.of(), true);
        assertEquals(2, mapper.selectList(null).size());
        assertEquals("C", stores.getStore(3L).getStoreName());
        login(10L, Set.of(), false);
        assertEquals(0L, stores.getPage(new StorePageReqVO()).getTotal());
        assertTrue(stores.getWorkspaceStores().isEmpty());
    }

    @Test
    void endpointChecksPermissionAndTenantCapabilityUsesConfiguredMenu() {
        StoreController api = context.getBean(StoreController.class);
        assertThrows(AccessDeniedException.class, () -> api.getStore(1L));
        when(security.hasPermission("haiyu:store:query")).thenReturn(true);
        assertEquals("A", api.getStore(1L).getData().getStoreName());
        assertEquals(List.of(777L), session.getMapper(TenantCapabilityMapper.class).selectMenuIds("product"));
    }

    @Test
    void selfOnlyCannotReadOrCreateAStoreAndMethodPermissionStillApplies() {
        when(permissions.getDeptDataPermission(99L)).thenReturn(
                new DeptDataPermissionRespDTO().setSelf(true).setDeptIds(Set.of()));
        assertTrue(mapper.selectList(null).isEmpty());
        assertEquals(0L, stores.getPage(new StorePageReqVO()).getTotal());
        assertThrows(ServiceException.class, () -> stores.getStore(1L));
        StoreSaveReqVO form = storeForm();
        assertThrows(ServiceException.class, () -> stores.createStore(form));
        assertThrows(ServiceException.class, () -> stores.updateStore(1L, form));
        StoreController api = context.getBean(StoreController.class);
        assertThrows(AccessDeniedException.class, () -> api.createStore(form));
        assertThrows(AccessDeniedException.class, () -> api.updateStore(1L, form));
        assertThrows(AccessDeniedException.class, () -> api.getStorePage(new StorePageReqVO()));
    }

    @Test
    void disabledStoreHasNoAvailabilityAndTicketSummaryNeedsExplicitGrant() {
        new TransactionTemplate(context.getBean(DataSourceTransactionManager.class)).executeWithoutResult(status -> {
            status.setRollbackOnly();
            var form = storeForm();
            form.setStatus(2);
            stores.updateStore(1L, form);
            when(security.hasPermission("haiyu:operations:fleet")).thenReturn(true);
            when(security.hasPermission("haiyu:operations:stock")).thenReturn(true);
            var workspace = new WorkspaceServiceImpl(stores, security, session.getMapper(WorkspaceMapper.class));
            var branch = workspace.overview().branches().get(0);
            assertFalse(branch.active());
            assertEquals(0L, branch.available());
            assertNull(branch.tickets());
            when(security.hasPermission("haiyu:operations:ticket-summary")).thenReturn(true);
            assertEquals(1L, workspace.overview().branches().get(0).tickets());
        });
    }

    @Test
    void concurrentStoreLockIsReleasedAfterRollback() throws Exception {
        var executor = Executors.newSingleThreadExecutor();
        var tx = new TransactionTemplate(context.getBean(DataSourceTransactionManager.class));
        var started = new CountDownLatch(1);
        var second = new AtomicReference<Future<String>>();
        try {
            tx.executeWithoutResult(status -> {
                status.setRollbackOnly();
                stores.updateStore(1L, storeForm());
                second.set(executor.submit(() -> {
                    try {
                        login(10L, Set.of(11L), false);
                        return tx.execute(other -> {
                            started.countDown();
                            return stores.lockStore(1L).getStoreName();
                        });
                    } finally {
                        SecurityContextHolder.clearContext();
                        TenantContextHolder.clear();
                    }
                }));
                assertTrue(assertDoesNotThrow(() -> started.await(5, TimeUnit.SECONDS)));
                assertThrows(TimeoutException.class, () -> second.get().get(250, TimeUnit.MILLISECONDS));
            });
            assertEquals("A", second.get().get(5, TimeUnit.SECONDS));
        } finally {
            executor.shutdownNow();
        }
    }

    @Test
    void createUpdateAndDeniedMoves() {
        new TransactionTemplate(
                context.getBean(DataSourceTransactionManager.class)).executeWithoutResult(status -> {
            status.setRollbackOnly();
            exerciseStoreUpdates();
        });
    }

    private StoreSaveReqVO storeForm() {
        StoreSaveReqVO form = new StoreSaveReqVO();
        form.setOrgId(11L);
        form.setStoreCode("hy-test");
        form.setStoreName("新门店");
        form.setCityCode("510100");
        form.setTimeZone("Asia/Shanghai");
        form.setAddress("测试地址");
        form.setLatitude(BigDecimal.ONE);
        form.setLongitude(BigDecimal.TEN);
        form.setIsDeliverySupported(false);
        form.setStatus(1);
        return form;
    }

    private void exerciseStoreUpdates() {
        StoreSaveReqVO form = storeForm();
        Long id = stores.createStore(form);
        assertEquals("HY-TEST", stores.getStore(id).getStoreCode());
        assertThrows(ServiceException.class, () -> stores.createStore(form));
        form.setStatus(2);
        stores.updateStore(id, form);
        assertEquals(2, stores.getStore(id).getStatus());
        form.setOrgId(12L);
        assertThrows(ServiceException.class, () -> stores.updateStore(id, form));
        assertEquals(11L, stores.getStore(id).getOrgId());
        assertThrows(ServiceException.class, () -> stores.updateStore(3L, form));
    }

    @Test
    void reportSeparatesReturnedCompletedAndCancelledAcrossMonthEnd() {
        login(10L, Set.of(12L), false);
        LocalDate day = LocalDate.of(2026, 2, 1);
        var report = new BusinessReportServiceImpl(stores, permissions, session.getMapper(BusinessReportMapper.class));
        var rows = report.orders(2L, day, day);
        assertEquals(1, rows.size());
        var row = rows.get(0);
        assertEquals(3L, row.getCreated());
        assertEquals(1L, row.getCompleted());
        assertEquals(1L, row.getCancelled());
        assertEquals(new BigDecimal("3.00"), row.getDue());
    }

    @Test
    void expiredPlansAndEmptyScopesCannotExposeAvailability() {
        var workspace = session.getMapper(WorkspaceMapper.class);
        LocalDate day = LocalDate.now(ZoneId.of("Asia/Shanghai"));
        var now = LocalDateTime.now(ZoneOffset.UTC);
        assertTrue(workspace.selectAvailable(new WorkspaceMapper.Scope(
                10L, List.of(1L), day, now.plusDays(2), null, null)).isEmpty());
        assertTrue(workspace.selectAvailable(new WorkspaceMapper.Scope(
                10L, List.of(), day, now, null, null)).isEmpty());
        assertEquals(1L, workspace.selectAvailable(new WorkspaceMapper.Scope(
                10L, List.of(1L), day, now, null, null)).get(0).amount());
    }

    @Test
    void backgroundTenantSwitchRestoresContextEvenOnFailure() {
        SecurityContextHolder.clearContext();
        assertThrows(IllegalStateException.class, () -> TenantUtils.execute(20L, (Runnable) () -> {
            assertEquals(2, mapper.selectList(null).size());
            assertNull(mapper.selectById(1L));
            assertEquals("C", mapper.selectById(3L).getStoreName());
            throw new IllegalStateException("test");
        }));
        assertEquals(10L, TenantContextHolder.getTenantId());
        assertNull(mapper.selectById(3L));
        assertThrows(ServiceException.class, () -> stores.getStore(1L));
    }

    @Test
    void pageTotalsWorkspaceAndLocalMidnight() {
        var operations = new StoreOperationsServiceImpl(stores, session.getMapper(StoreVehicleMapper.class),
                session.getMapper(StoreStockMapper.class), session.getMapper(StoreOrderMapper.class));
        var page = operations.orders(1L, 1, 1, null);
        assertEquals(2L, page.getTotal());
        assertEquals(1, page.getList().size());
        assertEquals("prior", page.getList().get(0).getOrderNo());
        assertEquals(new BigDecimal("12.345"), operations.vehicles(1L, 1, 10, 1).getList().get(0).getMileageKm());
        assertEquals(1L, operations.stock(1L, 1, 10, 1, LocalDate.now(ZoneId.of("Asia/Shanghai"))).getTotal());
        assertThrows(ServiceException.class, () -> operations.orders(2L, 1, 1, null));
        var reports = new BusinessReportServiceImpl(stores, permissions, session.getMapper(BusinessReportMapper.class));
        LocalDate day = LocalDate.of(2026, 1, 2);
        var rows = reports.orders(1L, day.minusDays(1), day);
        assertEquals(2, rows.size());
        assertEquals("2026-01-02", rows.get(1).getDay());
        assertEquals(new BigDecimal("10.05"), rows.get(1).getDue());
        assertThrows(ServiceException.class, () -> reports.payments(day, day));
        when(security.hasPermission(anyString())).thenReturn(true);
        var overview = new WorkspaceServiceImpl(stores, security, session.getMapper(WorkspaceMapper.class)).overview();
        assertEquals(1, overview.branches().size());
        assertEquals(1L, overview.branches().get(0).tickets());
        assertEquals(1L, overview.branches().get(0).available());
    }

    @Test
    void platformRequiresOwnerAndSwitchesOnlyForAuthorizedTarget() {
        PlatformOverviewMapper platform = session.getMapper(PlatformOverviewMapper.class);
        var defaults = new BusinessDefaultsService(session.getMapper(BusinessDefaultsMapper.class), platform);
        var service = new PlatformOverviewServiceImpl(platform, defaults);
        ReflectionTestUtils.setField(service, "owner", 99L);
        ReflectionTestUtils.setField(service, "platformTenant", 20L);
        assertThrows(ServiceException.class, service::overview);
        login(20L, Set.of(), true);
        assertEquals(1, service.overview().enterprises());
        assertEquals(2, service.overview().providers().get(0).enabled());
        service.grant(new PlatformGrantReqVO(10L, Provider.WECHAT, true, 10));
        assertTrue(service.grants(10L).get(0).enabled());
        service.grant(new PlatformGrantReqVO(10L, Provider.WECHAT, false, 5));
        assertEquals(1, service.overview().providers().get(0).enabled());
        assertTrue(service.grants(20L).isEmpty());
        assertEquals(20L, TenantContextHolder.getTenantId());
        assertThrows(ServiceException.class, () -> service.grant(new PlatformGrantReqVO(999L, Provider.WECHAT, true, 5)));
        service.initializeBusiness(10L);
        service.initializeBusiness(10L);
    }

    @Test
    void financialDatasetUsesTenantAndRequiresFullScope() {
        var reports = new BusinessReportServiceImpl(stores, permissions, session.getMapper(BusinessReportMapper.class));
        LocalDate day = LocalDate.of(2026, 1, 1);
        login(901L, Set.of(), true);
        assertEquals(new BigDecimal("9.00"), reports.payments(day, day).get(0).getNet());
        login(902L, Set.of(), true);
        assertEquals(new BigDecimal("56.00"), reports.payments(day, day).get(0).getNet());
    }

    @Test
    void reportExportEnforcesSameScopeAndPlatformRequiresRole() throws IOException {
        LocalDate day = LocalDate.of(2026, 1, 2);
        var reports = context.getBean(BusinessReportController.class);
        var response = new MockHttpServletResponse();
        assertThrows(AccessDeniedException.class, () -> reports.exportOrders(1L, day, day, response));
        when(security.hasPermission("haiyu:report:orders")).thenReturn(true);
        assertThrows(AccessDeniedException.class, () -> reports.orders(1L, day, day));
        assertThrows(AccessDeniedException.class, () -> reports.exportOrders(1L, day, day, response));
        when(security.hasPermission("haiyu:store:query")).thenReturn(true);
        assertThrows(ServiceException.class, () -> reports.exportOrders(2L, day, day, response));
        assertThrows(ServiceException.class, () -> reports.exportOrders(3L, day, day, response));
        assertEquals(0, response.getContentAsByteArray().length);
        reports.exportOrders(1L, day, day, response);
        try (var workbook = WorkbookFactory.create(new ByteArrayInputStream(response.getContentAsByteArray()))) {
            var sheet = workbook.getSheetAt(0);
            assertEquals(1, sheet.getLastRowNum());
            assertEquals("未取消订单应付（元）", sheet.getRow(0).getCell(4).getStringCellValue());
            assertEquals(day.toString(), sheet.getRow(1).getCell(0).getStringCellValue());
            assertEquals(10.05, sheet.getRow(1).getCell(4).getNumericCellValue());
        }

        PlatformOverviewController platform = context.getBean(PlatformOverviewController.class);
        when(security.hasPermission("haiyu:platform:query")).thenReturn(true);
        assertThrows(AccessDeniedException.class, platform::overview);
        when(security.hasRole("super_admin")).thenReturn(true);
        platform.overview();
        verify(context.getBean(PlatformOverviewService.class)).overview();
    }

    @Test
    void fundsSeparateDepositsCurrenciesAndReversalsAtLocalMidnight() {
        login(10L, Set.of(12L), false);
        when(security.hasPermission("haiyu:report:funds")).thenReturn(true);
        when(security.hasPermission("haiyu:store:query")).thenReturn(true);
        var reports = context.getBean(BusinessReportController.class);
        LocalDate day = LocalDate.of(2026, 2, 1);
        var rows = reports.funds(2L, day, day.plusDays(1)).getData();
        assertEquals(3, rows.size());
        var first = rows.get(0);
        assertEquals("2026-02-01", first.getDay());
        assertEquals("CNY", first.getCurrency());
        assertEquals(new BigDecimal("100.88"), first.getIncome());
        assertEquals(new BigDecimal("197.00"), first.getRentalDeposit());
        assertEquals(new BigDecimal("40.00"), first.getViolationDeposit());
        assertEquals(new BigDecimal("12.13"), first.getRefund());
        assertEquals(new BigDecimal("-2.01"), first.getSharing());
        assertEquals("USD", rows.get(1).getCurrency());
        assertEquals(new BigDecimal("0.55"), rows.get(1).getIncome());
        assertEquals("2026-02-02", rows.get(2).getDay());
        assertEquals(new BigDecimal("-3.00"), rows.get(2).getIncome());
        assertEquals(new BigDecimal("3.00"), rows.get(2).getRentalDeposit());
        assertEquals(new BigDecimal("0.00"), rows.get(2).getRefund());
        assertThrows(ServiceException.class, () -> reports.funds(2L, day, day.plusDays(31)));
    }

    @Test
    void fundsExportRequiresSeparateGrantAndRechecksStoreScope() throws IOException {
        var reports = context.getBean(BusinessReportController.class);
        LocalDate day = LocalDate.of(2026, 2, 1);
        var response = new MockHttpServletResponse();
        when(security.hasPermission("haiyu:store:query")).thenReturn(true);
        assertThrows(AccessDeniedException.class, () -> reports.funds(1L, day, day));
        when(security.hasPermission("haiyu:report:funds")).thenReturn(true);
        assertThrows(AccessDeniedException.class, () -> reports.exportFunds(1L, day, day, response));
        when(security.hasPermission("haiyu:report:funds-export")).thenReturn(true);
        assertThrows(ServiceException.class, () -> reports.exportFunds(2L, day, day, response));
        assertThrows(ServiceException.class, () -> reports.exportFunds(3L, day, day, response));
        login(10L, Set.of(), false);
        assertThrows(ServiceException.class, () -> reports.exportFunds(1L, day, day, response));
        assertEquals(0, response.getContentAsByteArray().length);
        login(10L, Set.of(11L), false);
        reports.exportFunds(1L, day, day, response);
        assertTrue(response.getContentAsByteArray().length > 0);
    }

    @Test
    void channelExportRequiresFullDataScopeAndAllThreePermissions() throws IOException {
        var reports = context.getBean(BusinessReportController.class);
        LocalDate day = LocalDate.of(2026, 1, 1);
        var response = new MockHttpServletResponse();
        when(security.hasPermission("haiyu:report:payment")).thenReturn(true);
        when(security.hasPermission("pay:order:query")).thenReturn(true);
        assertThrows(AccessDeniedException.class, () -> reports.exportPayments(day, day, response));
        when(security.hasPermission("pay:refund:query")).thenReturn(true);
        assertThrows(ServiceException.class, () -> reports.exportPayments(day, day, response));
        assertEquals(0, response.getContentAsByteArray().length);
        login(901L, Set.of(), true);
        reports.exportPayments(day, day, response);
        try (var workbook = WorkbookFactory.create(new ByteArrayInputStream(response.getContentAsByteArray()))) {
            var sheet = workbook.getSheetAt(0);
            assertEquals(1, sheet.getLastRowNum());
            assertEquals("净收款（元）", sheet.getRow(0).getCell(5).getStringCellValue());
            assertEquals(day.toString(), sheet.getRow(1).getCell(0).getStringCellValue());
            assertEquals(9.00, sheet.getRow(1).getCell(5).getNumericCellValue());
        }
    }

    @Test
    void mixedOrderCurrencyBlocksQueryDatasetAndDownload() {
        login(10L, Set.of(12L), false);
        when(security.hasPermission(anyString())).thenReturn(true);
        var reports = context.getBean(BusinessReportController.class);
        var datasets = new OperationsDataSets(context.getBean(BusinessReportService.class), security);
        var response = new MockHttpServletResponse();
        var operations = new StoreOperationsServiceImpl(stores, session.getMapper(StoreVehicleMapper.class),
                session.getMapper(StoreStockMapper.class), session.getMapper(StoreOrderMapper.class));
        assertThrows(ServiceException.class, () -> operations.orders(2L, 1, 100, null));
        LocalDate day = LocalDate.of(2024, 5, 1);
        assertThrows(ServiceException.class, () -> reports.orders(2L, day, day));
        assertThrows(ServiceException.class, () -> reports.exportOrders(2L, day, day, response));
        assertThrows(ServiceException.class, () -> datasets.query("biz_store_orders_daily",
                Map.of("storeId", 2, "start", day, "end", day)));
        assertEquals(0, response.getContentAsByteArray().length);
    }

    @Test
    void invalidLedgerEntriesCannotDisappearFromExport() {
        login(10L, Set.of(12L), false);
        when(security.hasPermission(anyString())).thenReturn(true);
        var reports = context.getBean(BusinessReportController.class);
        var response = new MockHttpServletResponse();
        for (LocalDate day : List.of(LocalDate.of(2024, 5, 1), LocalDate.of(2024, 5, 2))) {
            assertThrows(ServiceException.class, () -> reports.funds(2L, day, day));
            assertThrows(ServiceException.class, () -> reports.exportFunds(2L, day, day, response));
        }
        assertEquals(0, response.getContentAsByteArray().length);
    }

    @Test
    void missingSuccessTimeIsTenantScopedAndNativeDaysRemainSeparate() {
        var reports = context.getBean(BusinessReportController.class);
        when(security.hasPermission(anyString())).thenReturn(true);
        LocalDate day = LocalDate.of(2026, 2, 1);
        for (long tenant : List.of(903L, 905L)) {
            login(tenant, Set.of(), true);
            assertThrows(ServiceException.class, () -> reports.payments(day, day));
        }
        login(904L, Set.of(), true);
        var rows = reports.payments(day, day.plusDays(1)).getData();
        assertEquals(2, rows.size());
        assertEquals(new BigDecimal("9.99"), rows.get(0).getNet());
        assertEquals(new BigDecimal("-2.22"), rows.get(1).getNet());
    }

    @Test
    void revokedPackageOverridesRoleAndExportMatchesLedger() throws IOException {
        login(10L, Set.of(12L), false);
        when(security.hasPermission(anyString())).thenReturn(true);
        var reports = context.getBean(BusinessReportController.class);
        var response = new MockHttpServletResponse();
        LocalDate day = LocalDate.of(2026, 2, 1);
        reports.exportFunds(2L, day, day, response);
        try (var workbook = WorkbookFactory.create(new ByteArrayInputStream(response.getContentAsByteArray()))) {
            var sheet = workbook.getSheetAt(0);
            assertEquals(2, sheet.getLastRowNum());
            assertEquals("门店营业日", sheet.getRow(0).getCell(0).getStringCellValue());
            assertEquals(day.toString(), sheet.getRow(1).getCell(0).getStringCellValue());
            assertEquals("CNY", sheet.getRow(1).getCell(1).getStringCellValue());
            assertEquals("USD", sheet.getRow(2).getCell(1).getStringCellValue());
            assertEquals(100.88, sheet.getRow(1).getCell(2).getNumericCellValue());
            assertEquals(12.13, sheet.getRow(1).getCell(5).getNumericCellValue());
        }
        var denied = new MockHttpServletResponse();
        when(permissions.areTenantPermissionsEnabled(argThat(
                actions -> actions != null && actions.contains("haiyu:report:funds-export")))).thenReturn(false);
        assertThrows(ServiceException.class, () -> reports.exportFunds(2L, day, day, denied));
        assertEquals(0, denied.getContentAsByteArray().length);
        when(permissions.areTenantPermissionsEnabled(argThat(
                actions -> actions != null && actions.contains("haiyu:report:funds")))).thenReturn(false);
        assertThrows(ServiceException.class, () -> reports.funds(2L, day, day));
    }

    @Test
    void storeMovedAfterAuthorizationRejectsOldScope() throws Exception {
        login(10L, Set.of(12L), false);
        var original = stores.getStore(2L);
        var executor = Executors.newSingleThreadExecutor();
        var reports = context.getBean(BusinessReportController.class);
        when(security.hasPermission(anyString())).thenReturn(true);
        var response = new MockHttpServletResponse();
        LocalDate day = LocalDate.of(2026, 2, 1);
        try {
            // 套餐校验发生在门店范围读取后，让另一连接在最终聚合前提交改绑。
            when(permissions.areTenantPermissionsEnabled(argThat(
                    actions -> actions != null && actions.contains("haiyu:report:funds")))).thenAnswer(call ->
                    executor.submit(() -> {
                        try {
                            TenantContextHolder.setTenantId(10L);
                            var moved = mapper.selectById(2L);
                            moved.setOrgId(11L);
                            return mapper.updateStore(moved, 12L) == 1;
                        } finally {
                            TenantContextHolder.clear();
                        }
                    }).get(10, java.util.concurrent.TimeUnit.SECONDS));
            assertThrows(ServiceException.class, () -> reports.exportFunds(2L, day, day, response));
            assertEquals(0, response.getContentAsByteArray().length);
            assertThrows(ServiceException.class, () -> stores.getStore(2L));
            var transaction = new TransactionTemplate(context.getBean(DataSourceTransactionManager.class));
            assertThrows(ServiceException.class, () -> transaction.execute(status -> stores.lockStore(2L)));
            var projection = session.getMapper(BusinessReportMapper.class);
            var period = StoreBusinessDay.of(day, ZoneId.of(original.getTimeZone()));
            assertTrue(projection.selectOrders(10, 2, 12, original.getTimeZone(),
                    period.start(), period.end(), List.of(period)).isEmpty());
            assertTrue(projection.selectFunds(10, 2, 12, original.getTimeZone(),
                    period.start(), period.end(), List.of(period)).isEmpty());
        } finally {
            executor.shutdownNow();
            login(10L, Set.of(), true);
            assertEquals(1, mapper.updateStore(original, 11L));
        }
    }
}
