package cn.iocoder.yudao.module.haiyu.framework;

import cn.iocoder.yudao.framework.common.enums.UserTypeEnum;
import cn.iocoder.yudao.framework.common.exception.ServiceException;
import cn.iocoder.yudao.framework.security.core.LoginUser;
import cn.iocoder.yudao.framework.tenant.core.context.TenantContextHolder;
import cn.iocoder.yudao.module.haiyu.api.rental.dto.RentalForms;
import cn.iocoder.yudao.module.haiyu.controller.admin.customer.vo.CustomerBlacklistCreateReqVO;
import cn.iocoder.yudao.module.haiyu.controller.admin.fleet.vo.*;
import cn.iocoder.yudao.module.haiyu.controller.admin.operations.vo.ViolationCreateReqVO;
import cn.iocoder.yudao.module.haiyu.controller.admin.store.vo.StoreDeliveryRuleVO;
import cn.iocoder.yudao.module.haiyu.controller.admin.store.vo.StoreServiceHourVO;
import cn.iocoder.yudao.module.haiyu.dal.dataobject.store.StoreDO;
import cn.iocoder.yudao.module.haiyu.dal.mysql.customer.CustomerBlacklistMapper;
import cn.iocoder.yudao.module.haiyu.dal.mysql.fleet.FleetAssetAdminMapper;
import cn.iocoder.yudao.module.haiyu.dal.mysql.operations.OperationsDeskMapper;
import cn.iocoder.yudao.module.haiyu.dal.mysql.store.StoreRuleMapper;
import cn.iocoder.yudao.module.haiyu.service.customer.CustomerBlacklistServiceImpl;
import cn.iocoder.yudao.module.haiyu.service.fleet.FleetAssetServiceImpl;
import cn.iocoder.yudao.module.haiyu.service.operations.OperationsDeskServiceImpl;
import cn.iocoder.yudao.module.haiyu.service.rental.RentalCatalog;
import cn.iocoder.yudao.module.haiyu.service.store.StoreRuleServiceImpl;
import cn.iocoder.yudao.module.haiyu.service.store.StoreService;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.Test;
import org.springframework.security.authentication.UsernamePasswordAuthenticationToken;
import org.springframework.security.core.context.SecurityContextHolder;

import java.math.BigDecimal;
import java.nio.file.Files;
import java.nio.file.Path;
import java.time.LocalDate;
import java.time.LocalDateTime;
import java.time.ZoneOffset;
import java.util.List;

import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.ArgumentMatchers.*;
import static org.mockito.Mockito.*;

/** 第 3 批核心功能（门店规则、黑名单、车辆证照/导入/二维码/GPS、工单违章与 Flyway 治理）验证测试。 */
class Batch3FeatureAndSecurityTest {

    @AfterEach
    void cleanupContexts() {
        SecurityContextHolder.clearContext();
        TenantContextHolder.clear();
    }

    @Test
    void storeRulesValidateMinuteOrderDuplicatesAndDistanceBounds() {
        StoreService storeService = mock(StoreService.class);
        StoreRuleMapper ruleMapper = mock(StoreRuleMapper.class);
        StoreDO store = activeStore(100L, 10L);
        when(storeService.getStore(10L)).thenReturn(store);

        StoreRuleServiceImpl service = new StoreRuleServiceImpl(storeService, ruleMapper);

        // 开始分钟 >= 结束分钟应被拒绝
        assertThrows(ServiceException.class, () -> service.replaceServiceHours(10L,
                List.of(new StoreServiceHourVO(null, 1, 1, 600, 600))));
        // 同类型同星期同起始分钟重复应被拒绝
        assertThrows(ServiceException.class, () -> service.replaceServiceHours(10L, List.of(
                new StoreServiceHourVO(null, 1, 1, 480, 720),
                new StoreServiceHourVO(null, 1, 1, 480, 1200))));
        // 合法时段替换写入
        service.replaceServiceHours(10L, List.of(
                new StoreServiceHourVO(null, 1, 1, 480, 1320)));
        verify(ruleMapper).softDeleteServiceHours(100L, 10L);
        verify(ruleMapper).upsertServiceHour(100L, 10L, 1, 1, 480, 1320);

        // 最大距离 <= 最小距离应被拒绝
        assertThrows(ServiceException.class, () -> service.saveDeliveryRule(10L,
                new StoreDeliveryRuleVO(null, "D1", 3, 5000, 5000, 3000L, null, 1, true)));
        // 合法配送规则插入且规则编码大写化
        service.saveDeliveryRule(10L,
                new StoreDeliveryRuleVO(null, "d0_5km", 3, 0, 5000, 3000L, 50000L, 10, true));
        verify(ruleMapper).insertDeliveryRule(100L, 10L, "D0_5KM", 3, 0, 5000, 3000L, 50000L, 10, 1);
    }

    @Test
    void customerBlacklistEnforcesTenantBoundaryAndExpireValidation() {
        CustomerBlacklistMapper mapper = mock(CustomerBlacklistMapper.class);
        CustomerBlacklistServiceImpl service = new CustomerBlacklistServiceImpl(mapper);

        // 平台代访禁止修改企业黑名单
        mockAdminLogin(200L, 9L, 200L);
        assertThrows(ServiceException.class, () -> service.list(null, true, null, 0L));

        // 正常本租户管理员
        mockAdminLogin(200L, 9L, null);
        when(mapper.countCustomer(200L, 88L)).thenReturn(0);
        assertThrows(ServiceException.class, () -> service.create(
                new CustomerBlacklistCreateReqVO(88L, "ARREARS", "MANUAL", null, null, "欠费")));

        when(mapper.countCustomer(200L, 88L)).thenReturn(1);
        LocalDateTime past = LocalDateTime.now(ZoneOffset.UTC).minusHours(1);
        assertThrows(ServiceException.class, () -> service.create(
                new CustomerBlacklistCreateReqVO(88L, "ARREARS", "MANUAL", null, past, "过去时间应拒绝")));

        LocalDateTime future = LocalDateTime.now(ZoneOffset.UTC).plusDays(30);
        service.create(new CustomerBlacklistCreateReqVO(88L, "ARREARS", null, null, future, "严重逾期欠款"));
        verify(mapper).insertBlacklist(eq(200L), eq(88L), eq("ARREARS"), eq("MANUAL"), isNull(),
                any(LocalDateTime.class), eq(future), eq(9L), eq("严重逾期欠款"));
    }

    @Test
    void fleetAssetDocsAlertImportIsolationQrMaskingAndGpsLocation() {
        StoreService storeService = mock(StoreService.class);
        FleetAssetAdminMapper assetMapper = mock(FleetAssetAdminMapper.class);
        RentalCatalog catalog = mock(RentalCatalog.class);
        when(storeService.getStore(10L)).thenReturn(activeStore(100L, 10L));

        FleetAssetServiceImpl service = new FleetAssetServiceImpl(storeService, assetMapper, catalog);

        // 证照到期预警级别计算
        LocalDate today = LocalDate.now(java.time.ZoneId.of("Asia/Shanghai"));
        when(assetMapper.selectDocs(100L, 10L, null, null)).thenReturn(List.of(
                new FleetAssetAdminMapper.VehicleDocRow(1L, 5L, "琼A11111", "VC-1", 2, "INS-1", null,
                        today.minusYears(1), today.minusDays(2), 1),
                new FleetAssetAdminMapper.VehicleDocRow(2L, 5L, "琼A11111", "VC-1", 3, "CHK-1", null,
                        today.minusMonths(6), today.plusDays(15), 1),
                new FleetAssetAdminMapper.VehicleDocRow(3L, 5L, "琼A11111", "VC-1", 1, "DRV-1", null,
                        today.minusMonths(1), today.plusDays(90), 1)));
        List<VehicleDocRespVO> docs = service.listDocs(10L, null, null);
        assertEquals("EXPIRED", docs.get(0).alertLevel());
        assertEquals("WARNING", docs.get(1).alertLevel());
        assertEquals("NORMAL", docs.get(2).alertLevel());

        // 批量导入单行错误隔离：第 1 行 VIN 非法失败，第 2 行合法成功
        VehicleImportRowVO badRow = new VehicleImportRowVO(1L, "琼A00001", "SHORTVIN", 5, 2, 1, "C1");
        VehicleImportRowVO okRow = new VehicleImportRowVO(1L, "琼A00002", "LSVAM4187C2184847", 5, 2, 1, "C1");
        VehicleImportRespVO importResult = service.importVehicles(10L, List.of(badRow, okRow));
        assertEquals(2, importResult.total());
        assertEquals(1, importResult.created());
        assertEquals(1, importResult.failures().size());
        assertEquals(2, importResult.failures().get(0).rowNo());
        verify(catalog, times(1)).addVehicle(any(RentalForms.Vehicle.class));

        // 车辆二维码 VIN 脱敏
        when(assetMapper.selectVehicleQr(100L, 10L, 5L)).thenReturn(
                new FleetAssetAdminMapper.VehicleQrRow(5L, "VC-555", "琼A88888", "LSVAM4187C2184847", 10L, "三亚机场店"));
        VehicleQrCodeRespVO qr = service.getVehicleQr(10L, 5L);
        assertEquals("LSVA*********4847", qr.maskedVin());
        assertEquals("haiyu://vehicle?code=VC-555&store=10", qr.qrContent());

        // GPS 定位上报要求先绑定设备
        when(assetMapper.selectBoundDeviceId(100L, 10L, 5L)).thenReturn(null);
        assertThrows(ServiceException.class, () -> service.reportLocation(
                new GpsLocationReportReqVO(10L, 5L, new BigDecimal("18.252847"), new BigDecimal("109.511909"), 1)));

        when(assetMapper.selectBoundDeviceId(100L, 10L, 5L)).thenReturn(77L);
        service.reportLocation(new GpsLocationReportReqVO(
                10L, 5L, new BigDecimal("18.2528474"), new BigDecimal("109.5119096"), 1));
        verify(assetMapper).touchDeviceHeartbeat(eq(100L), eq(77L), any(LocalDateTime.class));
        verify(assetMapper).upsertVehicleLocation(eq(100L), eq(5L), eq(77L), eq(10L), any(LocalDateTime.class),
                eq(new BigDecimal("18.252847")), eq(new BigDecimal("109.511910")), eq(1));
    }

    @Test
    void operationsDeskValidatesOrderCustomerConstraintOnViolation() {
        StoreService storeService = mock(StoreService.class);
        OperationsDeskMapper deskMapper = mock(OperationsDeskMapper.class);
        when(storeService.getStore(10L)).thenReturn(activeStore(100L, 10L));
        when(deskMapper.selectStoreVehiclePlate(100L, 10L, 5L)).thenReturn("琼A66666");
        when(deskMapper.selectStoreOrderCustomer(100L, 10L, 999L)).thenReturn(null);

        OperationsDeskServiceImpl service = new OperationsDeskServiceImpl(storeService, deskMapper);

        // 订单不属于当前门店时拒绝登记违章
        assertThrows(ServiceException.class, () -> service.createViolation(
                new ViolationCreateReqVO(10L, 5L, 999L, "EXT-1", LocalDateTime.now(ZoneOffset.UTC),
                        null, "迎宾路", "超速", null, 20000L)));

        // 无订单号时以 status=1(待匹配) 登记
        service.createViolation(new ViolationCreateReqVO(10L, 5L, null, "EXT-2",
                LocalDateTime.now(ZoneOffset.UTC), null, "迎宾路", "违停", null, 10000L));
        verify(deskMapper).insertViolation(eq(100L), anyString(), eq("EXT-2"), eq(5L), eq("琼A66666"),
                eq(10L), isNull(), isNull(), any(LocalDateTime.class), isNull(), eq("迎宾路"), eq("违停"),
                isNull(), eq(10000L), eq(1));
    }

    @Test
    void flywayMigrationsAreContiguousCleanAndFreeOfHardcodedTenantOrMenuIds() throws Exception {
        Path repoRoot = Path.of("../..").toAbsolutePath().normalize();
        Path flywayDir = repoRoot.resolve("haiyu-backend/sql/flyway");
        assertTrue(Files.isDirectory(flywayDir), "Flyway 目录必须存在");

        for (int v = 1; v <= 30; v++) {
            String prefix = String.format("V%03d__", v);
            try (var stream = Files.list(flywayDir)) {
                long matches = stream.filter(p -> p.getFileName().toString().startsWith(prefix)).count();
                assertEquals(1, matches, "Flyway 版本号必须连续且唯一: " + prefix);
            }
        }

        // 核验 init SQL 已去除隐式回退租户 1 与旧状态 5 文案
        String initSql = Files.readString(repoRoot.resolve("haiyu_travel_init.sql"));
        assertFalse(initSql.contains("COALESCE(@haiyu_seed_tenant_id, 1)"),
                "haiyu_travel_init.sql 禁止回退默认租户 1");
        assertTrue(initSql.contains("'return_review', '待还车验收'"));
        assertTrue(initSql.contains("'transferring', '调拨中'"));

        // 核验 008 / 016 / 017 消除硬编码租户名/用户名/菜单 ID
        String sql008 = Files.readString(flywayDir.resolve("V008__haiyu_pay_access.sql"));
        assertFalse(sql008.contains("name='海域出行'"));
        String sql016 = Files.readString(flywayDir.resolve("V016__commerce_menus.sql"));
        assertFalse(sql016.contains("id=209"));
        String sql017 = Files.readString(flywayDir.resolve("V017__haiyu_commerce_access.sql"));
        assertFalse(sql017.contains("haiyuadmin"));
        assertFalse(sql017.contains("759,764"));

        // 核验 V030 覆盖 7 张缺失表的 is_deleted 补齐与 4 项新增 Web 菜单
        String sql030 = Files.readString(flywayDir.resolve("V030__batch3_governance_and_menus.sql"));
        for (String table : List.of("org_mini_staff", "rent_mini_reservation", "sys_mini_wechat_binding",
                "sys_provider_audit", "sys_provider_dispatch", "sys_channel_receipt", "sys_review_record")) {
            assertTrue(sql030.contains("sp_haiyu_add_is_deleted('" + table + "')"), "V030 缺少补列: " + table);
        }
        assertTrue(sql030.contains("haiyu/finance/deposit/index"));
        assertTrue(sql030.contains("haiyu/finance/reconciliation/index"));
        assertTrue(sql030.contains("haiyu/customer/blacklist/index"));
        assertTrue(sql030.contains("haiyu/fleet/index"));
    }

    private static StoreDO activeStore(long tenantId, long storeId) {
        StoreDO store = new StoreDO();
        store.setId(storeId);
        store.setTenantId(tenantId);
        store.setStatus(1);
        store.setTimeZone("Asia/Shanghai");
        return store;
    }

    private static void mockAdminLogin(long tenantId, long userId, Long visitTenantId) {
        TenantContextHolder.setTenantId(tenantId);
        TenantContextHolder.setIgnore(false);
        LoginUser loginUser = new LoginUser();
        loginUser.setId(userId);
        loginUser.setTenantId(tenantId);
        loginUser.setVisitTenantId(visitTenantId);
        loginUser.setUserType(UserTypeEnum.ADMIN.getValue());
        SecurityContextHolder.getContext().setAuthentication(
                new UsernamePasswordAuthenticationToken(loginUser, null, List.of()));
    }
}
