package cn.iocoder.yudao.module.haiyu.service.mini.rental;

import cn.iocoder.yudao.framework.tenant.core.context.TenantContextHolder;
import cn.iocoder.yudao.module.haiyu.dal.mysql.rental.FleetOperationMapper;
import cn.iocoder.yudao.module.haiyu.dal.mysql.rental.RentalBookingMapper;
import cn.iocoder.yudao.module.haiyu.dal.mysql.rental.RentalPriceMapper;
import cn.iocoder.yudao.module.haiyu.support.MiniMapperFixture;
import org.apache.ibatis.annotations.Insert;
import org.apache.ibatis.annotations.Select;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.mybatis.spring.SqlSessionTemplate;
import org.springframework.jdbc.datasource.DataSourceTransactionManager;
import org.springframework.jdbc.datasource.DriverManagerDataSource;
import org.springframework.transaction.support.TransactionTemplate;

import java.time.LocalDate;
import java.time.OffsetDateTime;
import java.util.List;

import static org.junit.jupiter.api.Assertions.*;

/** 使用隔离库及真实租户插件，每个反例独立回滚。 */
class RentalConsistencyMysqlTest {

    private SqlSessionTemplate session;
    private TransactionTemplate transaction;
    private Fixture fixture;

    @BeforeEach
    void setup() throws Exception {
        TenantContextHolder.setTenantId(88L);
        var db = new DriverManagerDataSource("jdbc:mysql://127.0.0.1:" + System.getenv("MINI_MYSQL_TEST_PORT")
                + "/haiyu_order_test?useSSL=false&allowPublicKeyRetrieval=true", "root", System.getenv("MYSQL_PWD"));
        transaction = new TransactionTemplate(new DataSourceTransactionManager(db));
        session = MiniMapperFixture.session(db);
        session.getConfiguration().addMapper(Fixture.class);
        fixture = session.getMapper(Fixture.class);
    }

    @AfterEach
    void clear() {
        TenantContextHolder.clear();
    }

    @Test
    void foreignPlanAndQuoteCannotBecomeYuanOrder() {
        transaction.executeWithoutResult(status -> {
            status.setRollbackOnly();
            fixture.plan();
            fixture.price();
            fixture.quote();
            LocalDate date = LocalDate.of(2031, 1, 1);
            assertTrue(session.getMapper(RentalPriceMapper.class).selectRates(88L, 2L, 3L, date, date).isEmpty());
            assertTrue(session.getMapper(RentalBookingMapper.class).lockQuote(88L, 2L, 90001L).isEmpty());
        });
    }

    @Test
    void webReplayRequiresSameMemberEvenAtSameStore() {
        transaction.executeWithoutResult(status -> {
            status.setRollbackOnly();
            fixture.customer();
            fixture.order();
            var bookings = session.getMapper(RentalBookingMapper.class);
            assertEquals(List.of("O"), bookings.lockExisting(88L, 90001L, 2L, 802L));
            assertEquals(List.of(""), bookings.lockExisting(88L, 90001L, 2L, 801L));
        });
    }

    @Test
    void transferHonorsLocalMidnightOverdueStockAndSoftDelete() {
        transaction.executeWithoutResult(status -> {
            status.setRollbackOnly();
            fixture.stock();
            var vehicles = session.getMapper(FleetOperationMapper.class);
            LocalDate day = OffsetDateTime.parse("2031-01-01T18:00:00-08:00").toLocalDate();
            assertEquals(1, vehicles.lockOccupied(88L, 510L, day).size());
            assertTrue(vehicles.lockOccupied(88L, 510L, day.plusDays(1)).isEmpty());
            assertEquals(1, vehicles.lockActiveBookings(88, 510).size());
            assertEquals(1, vehicles.lockFreeStock(88, 2, 510, day).size());
            assertEquals(1, vehicles.transferStock(5L, 88L, 510L, 2L, day));
            assertEquals(2, fixture.deletedStore());
        });
    }

    interface Fixture {
        @Insert("""
                INSERT INTO rent_price_plan(id,tenant_id,store_id,model_id,plan_code,revision_no,base_daily_cent,
                    currency_code,effective_at,rules_snapshot,status)
                VALUES(90501,88,2,3,'U',1,12000,'USD','2020-01-01','{}',2)
                """)
        int plan();

        @Insert("""
                INSERT INTO rent_price_calendar(tenant_id,store_id,model_id,plan_id,price_date,daily_price_cent)
                VALUES(88,2,3,90501,'2031-01-01',12000)
                """)
        int price();

        @Insert("""
                INSERT INTO rent_quote(id,tenant_id,quote_no,request_digest,store_id,return_store_id,model_id,
                    start_at,end_at,valid_until,payable_cent,deposit_cent,currency_code,quote_snapshot)
                VALUES(90001,88,'Q',UNHEX(SHA2('test',256)),2,2,3,'2031-01-01','2031-01-02','2031-01-01',
                    12000,0,'USD',JSON_OBJECT('memberId',801))
                """)
        int quote();

        @Insert("""
                INSERT INTO cust_customer(id,tenant_id,home_store_id,customer_no,member_user_id)
                VALUES(80002,88,2,'OTHER',802)
                """)
        int customer();

        @Insert("""
                INSERT INTO rent_rental_order(tenant_id,order_no,customer_id,store_id,return_store_id,model_id,
                    vehicle_id,origin_type,pickup_type,return_type,rent_start_at,rent_end_at,pay_expire_at,
                    payable_cent,deposit_cent,quote_id)
                VALUES(88,'O',80002,2,2,3,510,2,1,1,'2031-01-01','2031-01-02','2031-01-01',12000,0,90001)
                """)
        int order();

        @Insert("""
                INSERT INTO rent_stock_calendar(tenant_id,store_id,model_id,vehicle_id,stock_date,stock_status,
                    order_id,is_deleted) VALUES(88,2,3,510,'2031-01-01',3,1001,0),
                    (88,2,3,510,'2031-01-02',1,NULL,0),(88,2,3,510,'2031-01-05',1,NULL,1)
                """)
        int stock();

        @Select("SELECT store_id FROM rent_stock_calendar WHERE tenant_id=88 AND vehicle_id=510 AND is_deleted=1")
        int deletedStore();
    }
}
