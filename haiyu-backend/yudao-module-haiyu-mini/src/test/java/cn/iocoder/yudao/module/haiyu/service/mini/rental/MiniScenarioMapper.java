package cn.iocoder.yudao.module.haiyu.service.mini.rental;

import org.apache.ibatis.annotations.Insert;
import org.apache.ibatis.annotations.Param;
import org.apache.ibatis.annotations.Select;
import org.apache.ibatis.annotations.Update;

/** 仅使用隔离库的合成数据。具名场景通过测试用 MyBatis-Plus 会话执行。 */
interface MiniScenarioMapper {

    @Insert("""
            INSERT INTO org_store(tenant_id,org_id,store_code,store_name,city_code,address,latitude,longitude,
                is_delivery_supported) VALUES (8,10,'A','机场店','510100','机场',30,104,1),
                (8,20,'B','南店','510100','南站',30,104,0)
            """)
    int seedStores();

    @Insert("""
            INSERT INTO org_delivery_rule(tenant_id,store_id,rule_code,service_type,max_distance_meter,fee_cent)
            VALUES(8,1,'D',1,2000,800)
            """)
    int seedDelivery();

    @Insert("""
            INSERT INTO product_spu(tenant_id,name,status) VALUES(8,'GT',1)
            """)
    int seedProduct();

    @Insert("""
            INSERT INTO fleet_car_model(tenant_id,spu_id,model_code,brand_name,series_name,model_name,
              seat_count,gearbox_type,energy_type,license_class,status) VALUES(8,1,'A','GT','GT','GT',4,2,1,'C2',2)
            """)
    int seedModel();

    @Insert("""
            INSERT INTO fleet_vehicle(tenant_id,store_id,model_id,vehicle_code,plate_no,vin,is_rentable)
            VALUES(8,1,1,'CAR','TEST','TESTVIN0000000001',1)
            """)
    int seedVehicle();

    @Insert("""
            INSERT INTO cust_identity_auth(tenant_id,customer_id,legal_name_cipher,id_no_cipher,id_no_suffix,
                verify_status) SELECT 8,id,0x11,0x12,'0000',2 FROM cust_customer WHERE tenant_id=8
            """)
    int seedIdentity();

    @Insert("""
            INSERT INTO cust_driver_license(tenant_id,customer_id,license_no_cipher,holder_name_cipher,
              license_class,start_date,expire_date,verify_status)
            SELECT 8,id,0x13,0x14,'C1',CURRENT_DATE,DATE_ADD(CURRENT_DATE,INTERVAL 1 YEAR),2 FROM cust_customer
            """)
    int seedLicense();

    @Insert("""
            INSERT INTO org_mini_staff(tenant_id,member_user_id,staff_id,is_enabled,is_dispatcher)
            VALUES(8,#{member},55,1,1)
            """)
    int bindStaff(@Param("member") long member);

    @Update("""
            UPDATE org_mini_staff SET is_enabled=0 WHERE staff_id=55
            """)
    int disableStaff();

    @Insert("""
            INSERT INTO rent_service_option(tenant_id,store_id,option_code,option_name,fee_type,unit_price_cent)
            VALUES(8,1,'BABY','儿童座椅',2,1000)
            """)
    int seedOptions();

    @Update("""
            UPDATE org_mini_staff SET is_enabled=1 WHERE staff_id=55
            """)
    int enableStaff();

    @Select("""
            SELECT origin_type FROM rent_rental_order WHERE order_no=#{number}
            """)
    Integer orderOrigin(@Param("number") String number);

    @Update("""
            UPDATE rent_rental_order SET pay_expire_at=UTC_TIMESTAMP(3) WHERE order_no=#{number}
            """)
    int expireOrder(@Param("number") String number);

    @Insert("""
            INSERT INTO sys_provider_grant(tenant_id,provider_code,is_enabled,daily_limit,operator_id)
            VALUES(8,'WECHAT',1,10,55)
            """)
    int grantPayment();

    @Insert("""
            INSERT INTO sys_provider_account(id,tenant_id,service_type,provider_code,account_code,external_account_ref,secret_ref)
            VALUES(1,8,'PAY','WECHAT','haiyu-rental','test','local:v1')
            """)
    int seedPaymentAccount();

    @Select("""
            SELECT payment_no FROM fin_payment WHERE pay_order_id=50
            """)
    String firstPaymentNumber();

    @Select("""
            SELECT id FROM rent_order_change WHERE status=1
            """)
    Long pendingChange();

    @Select("""
            SELECT payment_no FROM fin_payment WHERE pay_order_id=51
            """)
    String secondPaymentNumber();

    @Select("""
            SELECT refund_cent FROM fin_refund WHERE tenant_id=8
            """)
    Long refundAmount();

    @Select("""
            SELECT COUNT(*) FROM fin_refund_item WHERE tenant_id=8
            """)
    Integer countRefundItems();

    @Select("""
            SELECT COUNT(*) FROM fin_deposit WHERE tenant_id=8 AND status=2
            """)
    Integer countFrozenDeposits();

    @Select("""
            SELECT COUNT(*) FROM fin_deposit_action
            """)
    Integer countDepositActions();

    @Select("""
            SELECT COUNT(*) FROM fin_payment_item
            """)
    Integer countPaymentItems();

    @Update("""
            UPDATE org_mini_staff SET is_enabled=1,is_dispatcher=0 WHERE staff_id=55
            """)
    int disableDispatcher();

    @Select("""
            SELECT member_user_id FROM org_mini_staff WHERE staff_id=55
            """)
    Long boundMember();

    @Select("""
            SELECT COUNT(*) FROM rent_fulfillment_task
            """)
    Integer countTasks();

    @Update("""
            UPDATE org_mini_staff SET is_dispatcher=1 WHERE staff_id=55
            """)
    int enableDispatcher();

    @Insert("""
            INSERT INTO org_staff_shift(tenant_id,store_id,staff_id,start_at,end_at)
            VALUES(8,1,55,UTC_TIMESTAMP(3),DATE_ADD(UTC_TIMESTAMP(3),INTERVAL 1 HOUR))
            """)
    int seedShift();

    @Select("""
            SELECT COUNT(*) FROM rent_task_log
            """)
    Integer countTaskLogs();

    @Update("""
            UPDATE rent_rental_order SET rent_start_at=DATE_SUB(UTC_TIMESTAMP(3),INTERVAL 1 HOUR) WHERE id=#{orderId}
            """)
    int startRental(@Param("orderId") long orderId);

    @Select("""
            SELECT COUNT(*) FROM fleet_inspection
            """)
    Integer countInspections();

    @Insert("""
            INSERT INTO sys_provider_account(id,tenant_id,service_type,provider_code,account_code,external_account_ref,secret_ref)
            VALUES(101,8,'SIGN','WECHAT','test-sign','test','local:v1')
            """)
    int seedSignAccount();

    @Select("""
            SELECT status FROM fleet_vehicle WHERE id=1
            """)
    Integer vehicleStatus();

    @Insert("""
            INSERT INTO fleet_vehicle_key(tenant_id,vehicle_id,key_code) VALUES(8,1,'KEY')
            """)
    int seedKey();

    @Update("""
            UPDATE sys_config SET config_value=JSON_OBJECT('includedKm',0,'excessKm',150,'hourly',100,'cap',500,'energy',0), version_no=version_no+1
            WHERE tenant_id=8 AND config_key='order.return_rates'
            """)
    int setReturnRates();

    @Insert("""
            INSERT INTO sys_provider_account(id,tenant_id,service_type,provider_code,account_code,secret_ref)
            VALUES(2,8,'OCR','WECHAT','test-ocr','local:v1'),(4,8,'IDENTITY','WECHAT','test-id','local:v1'),
                  (5,8,'INVOICE','WECHAT','invoice','local:v1')
            """)
    int seedInvoiceAccount();

    @Select("""
            SELECT status FROM fin_invoice WHERE tenant_id=8
            """)
    Integer invoiceStatus();

    @Insert("""
            INSERT INTO sys_provider_account(id,tenant_id,service_type,provider_code,account_code,external_account_ref,secret_ref)
            VALUES(3,8,'CREDIT','WECHAT','test-credit','test','local:v1')
            """)
    int seedCreditAccount();

    @Update("""
            UPDATE rent_stock_calendar SET stock_status=1,order_id=NULL WHERE stock_status=3
            """)
    int releaseStock();

    @Select("""
            SELECT action_no FROM fin_deposit_action WHERE action_type=3
            """)
    String releaseAction();

    @Select("""
            SELECT COUNT(*) FROM fin_deposit WHERE deposit_mode=2 AND status=4
            """)
    Integer countReleasedDeposits();

    @Update("""
            UPDATE fleet_transfer SET applicant_staff_id=88 WHERE id=#{transferId}
            """)
    int changeApplicant(@Param("transferId") long transferId);

    @Select("""
            SELECT store_id FROM fleet_vehicle WHERE id=1
            """)
    Integer vehicleStore();

    @Select("""
            SELECT COUNT(*) FROM rent_stock_calendar WHERE store_id=1 AND stock_date>=UTC_DATE()
            """)
    Integer countOldStock();

    @Select("""
            SELECT state FROM sys_channel_receipt WHERE tenant_id=8 AND job_key=#{request}
            """)
    String receiptState(@Param("request") String request);

    @Select("""
            SELECT request_no FROM sys_mini_request WHERE service_type='INVOICE'
            """)
    String invoiceRequest();

    @Select("""
            SELECT amount_cent FROM fin_invoice WHERE tenant_id=8
            """)
    Long invoiceAmount();

    @Update("""
            UPDATE rent_rental_order SET pay_expire_at=DATE_SUB(UTC_TIMESTAMP(3),INTERVAL 1 SECOND) WHERE order_no=#{number}
            """)
    int expireBeforeCredit(@Param("number") String number);

    @Update("""
            UPDATE sys_provider_dispatch SET retry_at=UTC_TIMESTAMP(3) WHERE tenant_id=8 AND job_key=#{request}
            """)
    int makeDispatchDue(@Param("request") String request);

    @Insert("""
            INSERT INTO sys_channel_receipt(tenant_id,job_key,service_type,account_id,version_ref,action_code,state,message_serial)
            VALUES(8,'SMS:test','SMS',3,'local:v1','MESSAGE','WAIT','fixture-sms')
            """)
    int seedSmsReceipt();

    @Select("""
            SELECT refund_no FROM fin_refund WHERE tenant_id=8
            """)
    String refundNumber();

    @Select("""
            SELECT id FROM fin_refund WHERE tenant_id=8
            """)
    Long refundId();

    @Select("""
            SELECT status FROM fin_refund WHERE tenant_id=8
            """)
    Integer refundStatus();

    @Select("""
            SELECT COUNT(*) FROM fin_fund_ledger WHERE source_type=2
            """)
    Integer countRefundEntries();

    /** 模拟原分项被标记为删除，调用方应拒绝不完整的到账分配。 */
    @Update("""
            UPDATE fin_payment_item SET is_deleted=1
            WHERE tenant_id=8 AND amount_cent>0 AND is_deleted=0 LIMIT 1
            """)
    int removeOnePaymentItem();

    /** 只核对本租户的收款流水，不将退款计入。 */
    @Select("SELECT COUNT(*) FROM fin_fund_ledger WHERE tenant_id=8 AND source_type=1")
    int countPaymentEntries();

    @Select("SELECT COUNT(*) FROM rent_stock_calendar WHERE tenant_id=8 AND order_id=#{order} AND is_deleted=0")
    int stockOwned(@Param("order") long order);

    @Insert("""
            INSERT INTO fleet_vehicle(id,tenant_id,store_id,model_id,vehicle_code,plate_no,vin,is_rentable)
            VALUES(201,8,1,1,'SWAP','SWAP','TESTVIN0000000201',1)
            """)
    int seedReplacement();

    @Insert("""
            INSERT INTO rent_stock_calendar(tenant_id,store_id,model_id,vehicle_id,stock_date)
            SELECT tenant_id,store_id,model_id,201,stock_date FROM rent_stock_calendar
            WHERE tenant_id=8 AND vehicle_id=1 ORDER BY stock_date LIMIT #{days}
            """)
    int seedReplacementDays(@Param("days") int days);

    @Select("""
            SELECT COUNT(*) FROM open_event_outbox WHERE tenant_id=8 AND aggregate_type='RENTAL_ORDER'
              AND event_type='order.status_changed' AND aggregate_id=#{order}
            """)
    int orderEvents(@Param("order") long order);

    @Update("UPDATE rent_quote SET valid_until=UTC_TIMESTAMP(3) WHERE tenant_id=8 AND id=#{quote}")
    int expireQuote(@Param("quote") long quote);

    @Update("UPDATE rent_price_calendar SET daily_price_cent=12000,holiday_factor=1.2 WHERE tenant_id=8 AND model_id=1")
    int raiseDailyRate();

    @Update("""
            UPDATE rent_rental_order SET actual_return_at = NULL
            WHERE tenant_id = 8 AND id = #{order} AND status = 5 AND is_deleted = 0
            """)
    int clearActualReturn(@Param("order") long order);

    @Select("SELECT COUNT(*) FROM rent_order_status_log WHERE tenant_id=8 AND order_id=#{order}")
    int orderFlows(@Param("order") long order);

    @Update("""
            UPDATE rent_stock_calendar SET is_deleted=1
            WHERE tenant_id=8 AND order_id=#{order} AND stock_date=#{date} AND is_deleted=0
            """)
    int hideStockDay(@Param("order") long order, @Param("date") java.time.LocalDate date);

    @Update("""
            UPDATE rent_rental_order SET is_deleted=1
            WHERE tenant_id=8 AND order_no=#{number} AND is_deleted=0
            """)
    int hideTicketOrder(@Param("number") String number);

    @Update("UPDATE rent_rental_order SET is_deleted=1 WHERE tenant_id=8 AND order_no=#{number}")
    int deleteOrder(@Param("number") String number);

    @Update("UPDATE rent_rental_order SET currency_code=#{currency} WHERE tenant_id=8 AND order_no=#{number}")
    int orderCurrency(@Param("number") String number, @Param("currency") String currency);

    @Update("UPDATE fin_payment SET currency_code=#{currency} WHERE tenant_id=8 AND pay_order_id=50")
    int paymentCurrency(@Param("currency") String currency);

    @Insert("""
            INSERT INTO rent_rental_order(tenant_id,order_no,customer_id,store_id,return_store_id,model_id,
                vehicle_id,origin_type,pickup_type,return_type,rent_start_at,rent_end_at,pay_expire_at,quote_id,payable_cent,deposit_cent)
            WITH RECURSIVE seq(n) AS (SELECT 1 UNION ALL SELECT n+1 FROM seq WHERE n<100)
            SELECT 8,CONCAT('BLOCK',n),customer_id,store_id,return_store_id,model_id,
                vehicle_id,origin_type,pickup_type,return_type,rent_start_at,rent_end_at,'2020-01-01',900000+n,payable_cent,deposit_cent
            FROM rent_rental_order CROSS JOIN seq WHERE tenant_id=8 AND id=#{id}
            """)
    int blockedOrders(@Param("id") long id);

    @Update("UPDATE rent_expiry_retry SET next_retry_at='2020-01-01' WHERE tenant_id=8 AND order_id=#{id}")
    int expireOrderLease(@Param("id") long id);

    @Update("UPDATE rent_rental_order SET is_deleted=1 WHERE tenant_id=8 AND order_no LIKE 'BLOCK%'")
    int clearBlockedOrders();

}
