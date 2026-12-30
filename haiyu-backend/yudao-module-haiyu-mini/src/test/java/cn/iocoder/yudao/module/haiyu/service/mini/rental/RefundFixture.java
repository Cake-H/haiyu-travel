package cn.iocoder.yudao.module.haiyu.service.mini.rental;

import org.apache.ibatis.annotations.Insert;
import org.apache.ibatis.annotations.Param;
import org.apache.ibatis.annotations.Select;
import org.apache.ibatis.annotations.Update;

interface RefundFixture {

    @Insert("""
            INSERT INTO pay_app(id,app_key,name,status,order_notify_url,refund_notify_url,tenant_id)
            VALUES (70,'haiyu-rental','test',0,'local','local',8)
            """)
    int createApp();

    @Insert("""
            INSERT INTO pay_order(id,app_id,channel_id,channel_code,merchant_order_id,subject,body,
                    notify_url,price,status,user_ip,expire_time,refund_price,tenant_id,channel_order_no)
            SELECT pay_order_id,70,33,'wx_lite',payment_no,'test','test','local',amount_cent,10,
                   '127.0.0.1',UTC_TIMESTAMP(),0,tenant_id,#{trade}
            FROM fin_payment WHERE tenant_id=8 AND pay_order_id=#{id}
            """)
    int createOrder(@Param("id") long id, @Param("trade") String trade);

    @Update("UPDATE pay_order SET status=#{status} WHERE tenant_id=8 AND id=50")
    int state(@Param("status") int status);

    @Insert("""
            INSERT INTO pay_refund(id,no,app_id,channel_id,channel_code,order_id,order_no,merchant_order_id,
                    merchant_refund_id,notify_url,status,pay_price,refund_price,reason,channel_order_no,channel_refund_no,tenant_id)
            SELECT 90,'R90',app_id,channel_id,channel_code,id,'P50',merchant_order_id,#{number},'local',
                   10,price,20000,'test','T001','RT001',tenant_id FROM pay_order WHERE tenant_id=8 AND id=50
            """)
    int createRefund(@Param("number") String number);

    @Select("SELECT COUNT(*) FROM fin_refund WHERE tenant_id=8 AND status=3 AND pay_refund_id IS NULL")
    int pending();

    @Select("SELECT COUNT(*) FROM sys_review_record WHERE tenant_id=8 AND action_code='SUBMIT_REFUND'")
    int audits();

    @Select("SELECT payment_no FROM fin_payment WHERE tenant_id=8 AND pay_order_id=50")
    String paymentNumber();

    @Select("SELECT COUNT(*) FROM fin_fund_ledger WHERE tenant_id=8 AND source_type=2")
    int ledgerEntries();

    @Insert("""
            INSERT INTO fin_payment(tenant_id,payment_no,order_id,store_id,provider_account_id,
                payment_method,amount_cent,expire_at,pay_order_id,status)
            WITH RECURSIVE seq(n) AS (SELECT 1 UNION ALL SELECT n+1 FROM seq WHERE n<101)
            SELECT p.tenant_id,CONCAT('expire-',seq.n),p.order_id,p.store_id,p.provider_account_id,
                   1,100,UTC_TIMESTAMP()-INTERVAL 1 HOUR,1000+seq.n,1
            FROM fin_payment p CROSS JOIN seq WHERE p.tenant_id=8 AND p.pay_order_id=50
            """)
    int pendingPayments();

    @Insert("""
            INSERT INTO pay_order(id,app_id,channel_id,channel_code,merchant_order_id,subject,body,
                    notify_url,price,status,user_ip,expire_time,refund_price,tenant_id)
            SELECT pay_order_id,70,33,'wx_lite',payment_no,'test','test','local',amount_cent,0,
                   '127.0.0.1',UTC_TIMESTAMP(),0,tenant_id
            FROM fin_payment WHERE tenant_id=8 AND pay_order_id BETWEEN 1001 AND 1101
            """)
    int mirrorPendingPayments();

    @Update("""
            UPDATE sys_provider_dispatch SET retry_at=UTC_TIMESTAMP()-INTERVAL 1 MINUTE
            WHERE tenant_id=8 AND job_key=#{key}
            """)
    int expireLease(@Param("key") String key);

    @Select("""
            SELECT COUNT(*) FROM sys_channel_receipt WHERE tenant_id=8 AND action_code='PAY_CHECK'
              AND job_key=#{key} AND state='READY'
            """)
    int reviewCount(@Param("key") String key);

    @Insert("INSERT INTO sys_config(tenant_id,store_id,config_key,config_value) VALUES(8,0,'finance.approval_minutes','60')")
    int approvalPolicy();


    /** 强制非 UTC 会话，验证真实下单显式写入 UTC 时间。 */
    @Select("""
            SELECT @@session.time_zone = '+08:00' AND ABS(TIMESTAMPDIFF(SECOND, gmt_create, UTC_TIMESTAMP(3))) < 60
            FROM rent_rental_order WHERE tenant_id = 8 AND order_no = #{number}
            """)
    boolean createdInUtc(@Param("number") String number);

    @Insert("""
            INSERT INTO pay_order(id,app_id,merchant_order_id,subject,body,notify_url,price,status,user_ip,
                                  expire_time,refund_price,tenant_id,user_id,user_type)
            SELECT p.pay_order_id,70,p.payment_no,'test','test','local',p.amount_cent,0,'127.0.0.1',
                   DATE_ADD(UTC_TIMESTAMP(), INTERVAL 2 DAY),0,p.tenant_id,c.member_user_id,1
            FROM fin_payment p JOIN rent_rental_order o ON o.id=p.order_id AND o.tenant_id=p.tenant_id
            JOIN cust_customer c ON c.id=o.customer_id AND c.tenant_id=o.tenant_id
            WHERE p.tenant_id=8 AND p.pay_order_id=50
            """)
    int pendingNativeOrder();

    @Update("""
            UPDATE fin_payment_item i JOIN fin_payment p ON p.tenant_id=i.tenant_id AND p.id=i.payment_id
            SET i.account_type=2 WHERE p.tenant_id=8 AND p.pay_order_id=50 AND i.line_no=1
            """)
    int swapRentAccount();


    @Update("""
            UPDATE fin_refund SET status=3,gmt_modified=DATE_SUB(UTC_TIMESTAMP(),INTERVAL 2 HOUR)
            WHERE tenant_id=8 AND id=#{id} AND status=2
            """)
    int interruptBeforePay(@Param("id") long id);


    @Update("UPDATE pay_refund SET status=0 WHERE tenant_id=8 AND id=90")
    int awaitingProvider();

    @Update("UPDATE fin_refund SET status=2 WHERE tenant_id=8 AND id=#{id} AND status=3 AND pay_refund_id IS NULL")
    int restoreApprovedFixture(@Param("id") long id);

}
