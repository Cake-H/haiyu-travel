package cn.iocoder.yudao.module.haiyu.service.mini.rental;

import org.apache.ibatis.annotations.Insert;
import org.apache.ibatis.annotations.Param;
import org.apache.ibatis.annotations.Select;
import org.apache.ibatis.annotations.Update;

/** 一个用例一个账号和订单，避免依赖测试顺序。 */
interface FinanceFixture {

    @Insert("""
            INSERT INTO sys_provider_account(id,tenant_id,service_type,provider_code,account_code,external_account_ref)
            VALUES(#{id},8,'PAY','WECHAT',CONCAT('A',#{id}),'merchant')
            """)
    int account(@Param("id") long id);

    @Insert("""
            INSERT INTO fin_payment(id,tenant_id,payment_no,order_id,store_id,provider_account_id,provider_trade_no,
                payment_method,amount_cent,paid_at,status,pay_order_id)
            VALUES(#{id},8,CONCAT('P',#{id}),#{id},1,#{id},CONCAT('T',#{id}),1,10000,'2026-01-01',3,#{id})
            """)
    int payment(@Param("id") long id);

    @Insert("""
            INSERT INTO fin_payment_item(tenant_id,payment_id,line_no,account_type,amount_cent)
            VALUES(8,#{id},1,1,10000)
            """)
    int rent(@Param("id") long id);

    @Insert("""
            INSERT INTO fin_fund_ledger(tenant_id,ledger_no,store_id,order_id,provider_account_id,source_type,
                source_id,source_line_no,account_type,direction,amount_cent,booked_at)
            VALUES(8,UUID(),1,#{id},#{id},1,#{id},1,1,1,10000,'2026-01-01')
            """)
    int ledger(@Param("id") long id);

    @Select("SELECT SUM(refund_cent) FROM fin_refund WHERE tenant_id=8 AND order_id=#{id}")
    long reserved(@Param("id") long id);

    @Select("SELECT COUNT(*) FROM fin_recon_batch WHERE tenant_id=8 AND provider_account_id=#{id}")
    int batches(@Param("id") long id);

    @Insert("""
            INSERT INTO fin_refund(id,tenant_id,refund_no,payment_id,order_id,store_id,provider_account_id,
                applicant_staff_id,refund_cent,reason,status)
            VALUES(#{id},8,UUID(),#{id},#{id},1,#{id},10,100,'历史退款',2)
            """)
    int historical(@Param("id") long id);

    @Insert("""
            INSERT INTO fin_approval_log(tenant_id,object_type,object_id,stage_no,decision_no,
                applicant_staff_id,reviewer_staff_id,decision,valid_until)
            VALUES(8,1,#{id},1,1,10,12,1,UTC_TIMESTAMP()-INTERVAL 1 MINUTE),
                  (8,1,#{id},2,1,10,13,1,UTC_TIMESTAMP()-INTERVAL 1 MINUTE)
            """)
    int expired(@Param("id") long id);

    @Select("SELECT COUNT(*) FROM fin_approval_log WHERE tenant_id=8 AND object_type=1 AND object_id=#{id}")
    int approvals(@Param("id") long id);

    @Insert("""
            INSERT INTO fin_deposit(id,tenant_id,deposit_no,order_id,store_id,deposit_type,deposit_mode,amount_cent,status)
            VALUES(#{id},8,UUID(),#{id},1,#{type},1,10000,2)
            """)
    int deposit(@Param("id") long id, @Param("type") int type);

    @Insert("""
            INSERT INTO fin_payment_item(tenant_id,payment_id,line_no,account_type,deposit_id,amount_cent)
            VALUES(8,#{id},1,#{type}+2,#{id},10000)
            """)
    int depositItem(@Param("id") long id, @Param("type") int type);

    @Insert("""
            INSERT INTO sys_file(id,tenant_id,bucket_name,object_key,object_digest,provider_code,content_type,
                file_size_byte,security_level,status)
            VALUES(#{id},8,'mini-private',CONCAT('8/',#{id}),UNHEX(SHA2(UUID(),256)),'LOCAL_GCM','image/jpeg',100,4,2)
            """)
    int file(@Param("id") long id);

    @Insert("""
            INSERT INTO sys_file_link(tenant_id,entity_type,entity_id,file_id,purpose_code)
            VALUES(8,'VIOLATION',#{id},#{id},'EVIDENCE')
            """)
    int evidence(@Param("id") long id);

    @Insert("""
            INSERT INTO rent_violation(id,tenant_id,violation_no,vehicle_id,plate_no,store_id,order_id,customer_id,
                occurred_at,deadline_at,location_description,violation_description,evidence_file_id,fine_cent,status)
            VALUES(#{id},8,UUID(),1,'test',1,#{id},11,'2025-01-01','2025-02-01','test','test',#{id},#{amount},2)
            """)
    int violation(@Param("id") long id, @Param("amount") long amount);

    @Insert("""
            INSERT INTO sys_config(tenant_id,store_id,config_key,config_value)
            VALUES(8,1,'finance.approval_minutes','30') ON DUPLICATE KEY UPDATE config_value=VALUES(config_value),version_no=version_no+1
            """)
    int policy();

    @Select("SELECT COUNT(*) FROM fin_fund_ledger WHERE tenant_id=8 AND order_id=#{id} AND source_type=#{type}")
    int entries(@Param("id") long id, @Param("type") int type);

    @Select("SELECT deduct_cent FROM rent_violation WHERE tenant_id=8 AND id=#{id}")
    long deducted(@Param("id") long id);

    @Insert("""
            INSERT INTO rent_rental_order(id,tenant_id,order_no,customer_id,store_id,return_store_id,model_id,
                vehicle_id,origin_type,pickup_type,return_type,rent_start_at,rent_end_at,actual_pickup_at,actual_return_at,
                payable_cent,deposit_cent,current_revision_no,status,completed_at,pay_expire_at)
            VALUES(#{id},8,CONCAT('ORDER-',#{id}),11,1,1,1,1,1,1,1,'2024-12-31','2025-01-02',
                '2024-12-31','2025-01-02',10000,10000,2,7,'2025-01-03','2024-12-30')
            """)
    int completed(@Param("id") long id);

    @Insert("""
            INSERT INTO rent_incident(id,tenant_id,incident_no,order_id,vehicle_id,customer_id,store_id,
                incident_type,occurred_at,description,status,charge_cent)
            VALUES(#{id},8,UUID(),#{id},1,11,1,#{type},UTC_TIMESTAMP(),'核定',3,IF(#{type}=2,0,250))
            """)
    int incident(@Param("id") long id, @Param("type") int type);

    @Insert("""
            INSERT INTO rent_handover(tenant_id,handover_no,order_id,task_id,vehicle_id,store_id,staff_id,
                handover_type,revision_no,mileage_km,fuel_percent,front_left_file_id,front_right_file_id,
                rear_left_file_id,rear_right_file_id,dashboard_file_id,confirmation_file_id,
                accessory_checklist,customer_confirmed_at,status)
            VALUES(8,UUID(),#{id},#{id}*2+#{type},1,1,11,#{type},1,IF(#{type}=1,1,1.500),60,
                #{id},2,3,4,5,6,JSON_OBJECT(),UTC_TIMESTAMP(),2)
            """)
    int handover(@Param("id") long id, @Param("type") int type);

    @Insert("""
            INSERT INTO sys_config(tenant_id,store_id,config_key,config_value)
            VALUES(8,1,'order.return_rates',JSON_OBJECT('hourly',150,'cap',200,'energy',0,'includedKm',0,'excessKm',1))
            ON DUPLICATE KEY UPDATE config_value=VALUES(config_value),version_no=version_no+1
            """)
    int rates();

    @Update("""
            UPDATE rent_rental_order SET actual_return_at=rent_end_at+INTERVAL 3601 SECOND
            WHERE tenant_id=8 AND id=#{id}
            """)
    int returned(@Param("id") long id);

    @Insert("""
            INSERT INTO fin_refund(id,tenant_id,refund_no,payment_id,order_id,store_id,provider_account_id,
                provider_ref,refund_cent,refunded_at,reason,status)
            VALUES(#{id},8,UUID(),#{id},#{id},1,#{id},CONCAT('RT',#{id}),200,'2026-01-01','差额',4)
            """)
    int succeeded(@Param("id") long id);

    @Insert("""
            INSERT INTO fin_refund_item(tenant_id,refund_id,payment_item_id,refund_cent)
            SELECT tenant_id,#{id},id,200 FROM fin_payment_item WHERE tenant_id=8 AND payment_id=#{id}
            """)
    int refundedItem(@Param("id") long id);

    @Insert("""
            INSERT INTO fin_fund_ledger(tenant_id,ledger_no,store_id,order_id,provider_account_id,source_type,
                    source_id,source_line_no,account_type,direction,amount_cent,booked_at)
            VALUES(8,UUID(),1,#{id},#{id},2,#{id},1,1,2,200,'2026-01-01')
            """)
    int refundedLedger(@Param("id") long id);

    @Select("SELECT source_file_id FROM fin_recon_batch WHERE tenant_id=8 AND id=#{id}")
    long sourceFile(@Param("id") long id);

    @Update("UPDATE fin_payment SET amount_cent=10001 WHERE tenant_id=8 AND id=712")
    int changePaymentTotal();

    @Update("UPDATE fin_payment SET store_id=2 WHERE tenant_id=8 AND id=713")
    int changePaymentStore();

    @Update("UPDATE fin_refund SET refund_cent=201 WHERE tenant_id=8 AND id=#{id}")
    int changeRefundTotal(@Param("id") long id);

    @Update("""
            UPDATE sys_config SET config_value=JSON_SET(config_value,'$.hourly',1),version_no=version_no+1
            WHERE tenant_id=8 AND store_id=1 AND config_key='order.return_rates'
            """)
    int changeRates();

    @Update("UPDATE fin_refund SET store_id=2 WHERE tenant_id=8 AND id=#{id}")
    int moveRefund(@Param("id") long id);

    @Select("""
            SELECT a.reason FROM sys_review_record a JOIN fin_recon_entry e
              ON e.tenant_id=a.tenant_id AND e.id=a.entity_id
            WHERE a.tenant_id=8 AND a.action_code='RECON_SOURCE' AND e.batch_id=#{batch}
            """)
    String sourceTrace(@Param("batch") long batch);

    @Update("""
            UPDATE fin_settlement_revision r
            JOIN fin_settlement s ON s.tenant_id=r.tenant_id AND s.id=r.settlement_id
            SET r.amount_snapshot=JSON_REMOVE(r.amount_snapshot,'$.returnRate')
            WHERE r.tenant_id=8 AND s.order_id=#{id} AND r.revision_no=s.current_revision_no
            """)
    int removeRateSnapshot(@Param("id") long id);

    @Update("UPDATE fin_payment_item SET account_type=3 WHERE tenant_id=8 AND payment_id=#{id}")
    int misclassifyRent(@Param("id") long id);


    @Update("UPDATE fin_payment_item SET amount_cent=9900 WHERE tenant_id=8 AND payment_id=#{id}")
    int reduceLine(@Param("id") long id);


    @Update("""
            UPDATE fin_recon_followup SET evidence_key='LEGACY'
            WHERE tenant_id=8 AND batch_id=#{batch} AND evidence_key='G1:833:1'
            """)
    int simulateLegacyTrace(@Param("batch") long batch);

}
