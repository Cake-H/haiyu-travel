package cn.iocoder.yudao.module.haiyu.service.mini.rental;

import cn.iocoder.yudao.framework.common.enums.UserTypeEnum;
import cn.iocoder.yudao.framework.security.core.LoginUser;
import cn.iocoder.yudao.framework.tenant.core.context.TenantContextHolder;
import cn.iocoder.yudao.module.haiyu.controller.admin.customer.vo.CustomerBlacklistCreateReqVO;
import cn.iocoder.yudao.module.haiyu.controller.admin.customer.vo.CustomerBlacklistLiftReqVO;
import cn.iocoder.yudao.module.haiyu.controller.admin.fleet.vo.GpsBindReqVO;
import cn.iocoder.yudao.module.haiyu.controller.admin.fleet.vo.GpsLocationReportReqVO;
import cn.iocoder.yudao.module.haiyu.controller.admin.fleet.vo.VehicleDocSaveReqVO;
import cn.iocoder.yudao.module.haiyu.controller.admin.operations.vo.TicketProcessReqVO;
import cn.iocoder.yudao.module.haiyu.controller.admin.operations.vo.ViolationCreateReqVO;
import cn.iocoder.yudao.module.haiyu.controller.admin.operations.vo.ViolationStatusReqVO;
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
import com.baomidou.mybatisplus.spring.MybatisSqlSessionFactoryBean;
import org.apache.ibatis.annotations.Insert;
import org.apache.ibatis.annotations.Mapper;
import org.apache.ibatis.annotations.Param;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.condition.EnabledIfEnvironmentVariable;
import org.mybatis.spring.SqlSessionTemplate;
import org.springframework.core.io.ClassPathResource;
import org.springframework.jdbc.datasource.DataSourceTransactionManager;
import org.springframework.jdbc.datasource.DriverManagerDataSource;
import org.springframework.security.authentication.UsernamePasswordAuthenticationToken;
import org.springframework.security.core.context.SecurityContextHolder;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.time.LocalDateTime;
import java.time.ZoneOffset;
import java.util.List;

import static cn.iocoder.yudao.module.haiyu.support.MiniMapperFixture.transactional;
import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.Mockito.*;

/** 第 3 批新增 P0 业务（门店规则、黑名单、证照/二维码/GPS、工单违章异常）真实 MySQL 8 全链路验证。 */
@EnabledIfEnvironmentVariable(named = "MINI_MYSQL_TEST_PORT", matches = "[0-9]+")
class Batch3EndToEndMysqlTest {

    private static final long TENANT_ID = 8801L;
    private static final long OTHER_TENANT_ID = 8802L;
    private static final long STORE_ID = 9001L;
    private static final long MODEL_ID = 9101L;
    private static final long VEHICLE_ID = 9201L;
    private static final long CUSTOMER_ID = 9301L;
    private static final long ORDER_ID = 9401L;
    private static final long PROVIDER_ACCOUNT_ID = 9501L;
    private static final long TICKET_ID = 9601L;
    private static final long INCIDENT_ID = 9701L;

    @Mapper
    interface SeedMapper {
        @Insert("INSERT IGNORE INTO org_store (id,tenant_id,org_id,store_code,store_name,city_code,time_zone,address,latitude,longitude,is_delivery_supported,status,is_deleted) "
                + "VALUES (#{id},#{tenant},10,'B3S1','三亚凤凰测试店','460200','Asia/Shanghai','三亚市天涯区',18.302900,109.412300,1,1,0)")
        int seedStore(@Param("id") long id, @Param("tenant") long tenant);

        @Insert("INSERT IGNORE INTO fleet_car_model (id,tenant_id,model_code,brand_name,model_name,seat_count,gearbox_type,energy_type,license_class,status,is_deleted) "
                + "VALUES (#{id},#{tenant},'B3M1','丰田','凯美瑞',5,2,1,'C1',1,0)")
        int seedModel(@Param("id") long id, @Param("tenant") long tenant);

        @Insert("INSERT IGNORE INTO fleet_vehicle (id,tenant_id,store_id,model_id,vehicle_code,plate_no,vin,status,mileage_km,is_rentable,is_deleted) "
                + "VALUES (#{id},#{tenant},#{store},#{model},'B3VC001','琼B88899','LSVAM4187C2184999',1,12000.000,1,0)")
        int seedVehicle(@Param("id") long id, @Param("tenant") long tenant, @Param("store") long store, @Param("model") long model);

        @Insert("INSERT IGNORE INTO cust_customer (id,tenant_id,home_store_id,customer_no,display_name,customer_type,status,is_deleted) "
                + "VALUES (#{id},#{tenant},#{store},'B3C001','测试客户',1,1,0)")
        int seedCustomer(@Param("id") long id, @Param("tenant") long tenant, @Param("store") long store);

        @Insert("INSERT IGNORE INTO rent_rental_order (id,tenant_id,order_no,customer_id,store_id,return_store_id,model_id,vehicle_id,origin_type,pickup_type,return_type,"
                + "rent_start_at,rent_end_at,pay_expire_at,status,payable_cent,deposit_cent,currency_code,is_deleted) "
                + "VALUES (#{id},#{tenant},'B3ORD0001',#{customer},#{store},#{store},#{model},#{vehicle},1,1,1,"
                + "UTC_TIMESTAMP(3),DATE_ADD(UTC_TIMESTAMP(3), INTERVAL 2 DAY),DATE_ADD(UTC_TIMESTAMP(3), INTERVAL 30 MINUTE),4,50000,200000,'CNY',0)")
        int seedOrder(@Param("id") long id, @Param("tenant") long tenant, @Param("customer") long customer,
                      @Param("store") long store, @Param("model") long model, @Param("vehicle") long vehicle);

        @Insert("INSERT IGNORE INTO sys_provider_account (id,tenant_id,service_type,provider_code,account_code,is_enabled,is_deleted) "
                + "VALUES (#{id},#{tenant},'GPS','GPS','gps-main',1,0)")
        int seedProvider(@Param("id") long id, @Param("tenant") long tenant);

        @Insert("INSERT IGNORE INTO svc_ticket (id,tenant_id,ticket_no,customer_id,store_id,order_id,ticket_type,source_type,priority,subject,description,status,is_deleted) "
                + "VALUES (#{id},#{tenant},'B3TK001',#{customer},#{store},#{order},2,1,2,'空调异响','取车后发现空调异响',1,0)")
        int seedTicket(@Param("id") long id, @Param("tenant") long tenant, @Param("customer") long customer,
                       @Param("store") long store, @Param("order") long order);

        @Insert("INSERT IGNORE INTO rent_incident (id,tenant_id,incident_no,order_id,vehicle_id,customer_id,store_id,incident_type,occurred_at,charge_cent,description,status,is_deleted) "
                + "VALUES (#{id},#{tenant},'B3INC001',#{order},#{vehicle},#{customer},#{store},3,UTC_TIMESTAMP(3),35000,'右前保险杠刮擦',1,0)")
        int seedIncident(@Param("id") long id, @Param("tenant") long tenant, @Param("order") long order,
                         @Param("vehicle") long vehicle, @Param("customer") long customer, @Param("store") long store);
    }

    private StoreRuleServiceImpl storeRuleService;
    private CustomerBlacklistServiceImpl blacklistService;
    private FleetAssetServiceImpl fleetAssetService;
    private OperationsDeskServiceImpl deskService;

    @BeforeEach
    void setup() throws Exception {
        String port = System.getenv("MINI_MYSQL_TEST_PORT");
        var db = new DriverManagerDataSource("jdbc:mysql://127.0.0.1:" + port
                + "/haiyu_order_test?useSSL=false&allowPublicKeyRetrieval=true", "root", System.getenv("MYSQL_PWD"));
        var manager = new DataSourceTransactionManager(db);
        var factory = new MybatisSqlSessionFactoryBean();
        factory.setDataSource(db);
        factory.setMapperLocations(
                new ClassPathResource("mapper/store/StoreRuleMapper.xml"),
                new ClassPathResource("mapper/customer/CustomerBlacklistMapper.xml"),
                new ClassPathResource("mapper/fleet/FleetAssetAdminMapper.xml"),
                new ClassPathResource("mapper/operations/OperationsDeskMapper.xml"));
        SqlSessionTemplate session = new SqlSessionTemplate(factory.getObject());
        session.getConfiguration().addMapper(SeedMapper.class);

        SeedMapper seed = session.getMapper(SeedMapper.class);
        seed.seedStore(STORE_ID, TENANT_ID);
        seed.seedModel(MODEL_ID, TENANT_ID);
        seed.seedVehicle(VEHICLE_ID, TENANT_ID, STORE_ID, MODEL_ID);
        seed.seedCustomer(CUSTOMER_ID, TENANT_ID, STORE_ID);
        seed.seedOrder(ORDER_ID, TENANT_ID, CUSTOMER_ID, STORE_ID, MODEL_ID, VEHICLE_ID);
        seed.seedProvider(PROVIDER_ACCOUNT_ID, TENANT_ID);
        seed.seedTicket(TICKET_ID, TENANT_ID, CUSTOMER_ID, STORE_ID, ORDER_ID);
        seed.seedIncident(INCIDENT_ID, TENANT_ID, ORDER_ID, VEHICLE_ID, CUSTOMER_ID, STORE_ID);

        StoreService storeService = mock(StoreService.class);
        StoreDO store = new StoreDO();
        store.setId(STORE_ID);
        store.setTenantId(TENANT_ID);
        store.setStatus(1);
        store.setTimeZone("Asia/Shanghai");
        when(storeService.getStore(STORE_ID)).thenReturn(store);

        storeRuleService = transactional(
                new StoreRuleServiceImpl(storeService, session.getMapper(StoreRuleMapper.class)),
                StoreRuleServiceImpl.class, manager);
        blacklistService = transactional(
                new CustomerBlacklistServiceImpl(session.getMapper(CustomerBlacklistMapper.class)),
                CustomerBlacklistServiceImpl.class, manager);
        fleetAssetService = transactional(
                new FleetAssetServiceImpl(storeService, session.getMapper(FleetAssetAdminMapper.class), mock(RentalCatalog.class)),
                FleetAssetServiceImpl.class, manager);
        deskService = transactional(
                new OperationsDeskServiceImpl(storeService, session.getMapper(OperationsDeskMapper.class)),
                OperationsDeskServiceImpl.class, manager);
        login(TENANT_ID, 701L);
    }

    @AfterEach
    void tearDown() {
        SecurityContextHolder.clearContext();
        TenantContextHolder.clear();
    }

    @Test
    void endToEndStoreRulesBlacklistFleetAssetAndOperationsDeskOnRealMysql() {
        // 1. M1-2 门店营业时段与上门配送规则真实落库与替换
        storeRuleService.replaceServiceHours(STORE_ID, List.of(
                new StoreServiceHourVO(null, 1, 1, 480, 1320),
                new StoreServiceHourVO(null, 2, 1, 510, 1290)));
        var hours = storeRuleService.listServiceHours(STORE_ID);
        assertEquals(2, hours.size());

        storeRuleService.saveDeliveryRule(STORE_ID,
                new StoreDeliveryRuleVO(null, "B3_D1", 3, 0, 5000, 3500L, 50000L, 10, true));
        var rules = storeRuleService.listDeliveryRules(STORE_ID);
        assertEquals(1, rules.size());
        assertEquals("B3_D1", rules.get(0).ruleCode());
        storeRuleService.deleteDeliveryRule(STORE_ID, rules.get(0).id());
        assertTrue(storeRuleService.listDeliveryRules(STORE_ID).isEmpty());

        // 2. M2-17 客户黑名单真实落库、租户隔离、解除留痕
        blacklistService.create(new CustomerBlacklistCreateReqVO(
                CUSTOMER_ID, "ARREARS", "ORDER", ORDER_ID, LocalDateTime.now(ZoneOffset.UTC).plusDays(60), "真实库测试逾期"));
        var activeList = blacklistService.list(CUSTOMER_ID, true, null, 0L);
        assertEquals(1, activeList.size());
        assertEquals("B3C001", activeList.get(0).customerNo());

        // 跨租户不可见
        login(OTHER_TENANT_ID, 702L);
        assertTrue(blacklistService.list(CUSTOMER_ID, true, null, 0L).isEmpty());

        // 回到本租户解除黑名单
        login(TENANT_ID, 701L);
        blacklistService.lift(new CustomerBlacklistLiftReqVO(activeList.get(0).id(), "已补缴清零"));
        assertTrue(blacklistService.list(CUSTOMER_ID, true, null, 0L).isEmpty());

        // 3. M3-24/25/27/28 车辆证照到期预警、二维码、GPS 绑定/定位/解绑
        LocalDate expireSoon = LocalDate.now().plusDays(10);
        fleetAssetService.saveDoc(new VehicleDocSaveReqVO(
                null, STORE_ID, VEHICLE_ID, 2, "INS-2026-001", null, LocalDate.now().minusMonths(11), expireSoon, 1));
        var docs = fleetAssetService.listDocs(STORE_ID, VEHICLE_ID, 30);
        assertEquals(1, docs.size());
        assertEquals("WARNING", docs.get(0).alertLevel());
        fleetAssetService.deleteDoc(STORE_ID, docs.get(0).id());
        assertTrue(fleetAssetService.listDocs(STORE_ID, VEHICLE_ID, 30).isEmpty());

        var qr = fleetAssetService.getVehicleQr(STORE_ID, VEHICLE_ID);
        assertEquals("LSVA*********4999", qr.maskedVin());
        assertEquals("haiyu://vehicle?code=B3VC001&store=" + STORE_ID, qr.qrContent());

        fleetAssetService.bindGps(new GpsBindReqVO(STORE_ID, VEHICLE_ID, PROVIDER_ACCOUNT_ID, "GPS-SN-8801"));
        fleetAssetService.reportLocation(new GpsLocationReportReqVO(
                STORE_ID, VEHICLE_ID, new BigDecimal("18.252847"), new BigDecimal("109.511909"), 1));
        var gpsRows = fleetAssetService.listGps(STORE_ID);
        assertEquals(1, gpsRows.size());
        assertEquals("GPS-SN-8801", gpsRows.get(0).serialNo());
        assertTrue(gpsRows.get(0).online());
        assertEquals(new BigDecimal("18.252847"), gpsRows.get(0).latitude());

        fleetAssetService.unbindGps(STORE_ID, VEHICLE_ID);
        assertNull(fleetAssetService.listGps(STORE_ID).get(0).deviceId());

        // 4. 门店工单流转、交通违章关联订单（验证 store_id 修复）与异常台账查询
        var tickets = deskService.listTickets(STORE_ID, 1, 0L);
        assertEquals(1, tickets.size());
        deskService.processTicket(new TicketProcessReqVO(STORE_ID, TICKET_ID, 4, 701L));
        var closedTickets = deskService.listTickets(STORE_ID, 4, 0L);
        assertEquals(1, closedTickets.size());
        assertNotNull(closedTickets.get(0).closedAt());

        deskService.createViolation(new ViolationCreateReqVO(
                STORE_ID, VEHICLE_ID, ORDER_ID, "JG-2026-88",
                LocalDateTime.now(ZoneOffset.UTC).minusHours(3), null, "凤凰路 88 号", "压实线变道", null, 20000L));
        var violations = deskService.listViolations(STORE_ID, 2, 0L);
        assertEquals(1, violations.size());
        assertEquals(CUSTOMER_ID, violations.get(0).customerId());
        deskService.updateViolationStatus(new ViolationStatusReqVO(STORE_ID, violations.get(0).id(), 4, null));
        assertEquals(1, deskService.listViolations(STORE_ID, 4, 0L).size());

        var incidents = deskService.listIncidents(STORE_ID, 1, 0L);
        assertEquals(1, incidents.size());
        assertEquals("B3INC001", incidents.get(0).incidentNo());
    }

    private static void login(long tenantId, long userId) {
        TenantContextHolder.setTenantId(tenantId);
        TenantContextHolder.setIgnore(false);
        LoginUser user = new LoginUser().setId(userId).setTenantId(tenantId)
                .setUserType(UserTypeEnum.ADMIN.getValue());
        SecurityContextHolder.getContext().setAuthentication(
                new UsernamePasswordAuthenticationToken(user, null, List.of()));
    }
}
