package cn.iocoder.yudao.module.haiyu.service.mini.rental;

import org.apache.ibatis.annotations.Insert;
import org.apache.ibatis.annotations.Param;
import org.apache.ibatis.annotations.Select;

/** 仅供独立订单测试库使用。每个场景拥有独立的订单、押金和变更编号。 */
interface OrderBoundaryFixture {

    @Insert("""
            INSERT INTO rent_rental_order(id,tenant_id,order_no,customer_id,store_id,return_store_id,model_id,
                vehicle_id,origin_type,pickup_type,return_type,rent_start_at,rent_end_at,pay_expire_at,
                payable_cent,deposit_cent,current_revision_no,status)
            VALUES(#{id},8,CONCAT('ORDER-',#{id}),11,1,1,1,1,1,1,1,UTC_TIMESTAMP()+INTERVAL 1 DAY,
                UTC_TIMESTAMP()+INTERVAL 2 DAY,UTC_TIMESTAMP()+INTERVAL 30 MINUTE,10000,30000,2,#{status})
            """)
    int order(@Param("id") long id, @Param("status") int status);

    @Insert("""
            INSERT INTO fin_deposit(id,tenant_id,deposit_no,order_id,store_id,deposit_type,deposit_mode,amount_cent,status)
            VALUES(#{id},8,CONCAT('D-',#{id}),#{id},1,1,1,20000,#{status})
            """)
    int deposit(@Param("id") long id, @Param("status") int status);

    @Insert("""
            INSERT INTO cust_credit_eval(tenant_id,customer_id,eval_no,order_id,provider_account_id,free_limit_cent,
                result_status,decision_snapshot,valid_until)
            VALUES(8,11,CONCAT('CR-',#{id}),#{id},3,20000,2,JSON_OBJECT(),UTC_TIMESTAMP()+INTERVAL 5 DAY)
            """)
    int credit(@Param("id") long id);

    @Insert("""
            INSERT INTO rent_order_change(id,tenant_id,change_no,order_id,from_revision_no,change_type,
                change_snapshot,reason,status)
            VALUES(#{id},8,CONCAT('C-',#{id}),#{id},2,6,JSON_OBJECT(),'取消申请',#{status})
            """)
    int change(@Param("id") long id, @Param("status") int status);

    @Insert("""
            INSERT INTO rent_contract(tenant_id,order_id,contract_no,template_id,order_revision_no,provider_account_id,
                provider_ref,sign_status,signed_file_id,signed_at,terms_snapshot)
            VALUES(8,#{id},CONCAT('K-',#{id}),1,#{revision},3,CONCAT('REF-',#{id}),3,1,UTC_TIMESTAMP(),JSON_OBJECT())
            """)
    int contract(@Param("id") long id, @Param("revision") int revision);

    @Insert("""
            INSERT INTO fin_refund(id,tenant_id,refund_no,payment_id,order_id,store_id,provider_account_id,
                change_id,refund_cent,reason,status)
            VALUES(#{id},8,CONCAT('R-',#{id}),#{id},#{id},1,3,#{id},20000,'退押',#{status})
            """)
    int refund(@Param("id") long id, @Param("status") int status);

    @Insert("""
            INSERT INTO fin_payment_item(id,tenant_id,payment_id,line_no,account_type,deposit_id,amount_cent)
            VALUES(#{id},8,#{id},1,3,#{id},20000)
            """)
    int paymentItem(@Param("id") long id);

    @Select("SELECT deposit_cent FROM rent_rental_order WHERE tenant_id=8 AND id=#{id}")
    long amount(@Param("id") long id);

    @Select("SELECT sign_status FROM rent_contract WHERE tenant_id=8 AND order_id=#{id}")
    int signed(@Param("id") long id);

    @Select("SELECT status FROM rent_order_change WHERE tenant_id=8 AND id=#{id}")
    int changeStatus(@Param("id") long id);

    @Select("SELECT status FROM fin_refund WHERE tenant_id=8 AND id=#{id}")
    int refundStatus(@Param("id") long id);

    @Select("SELECT COUNT(*) FROM fin_deposit_action WHERE tenant_id=8 AND deposit_id=#{id}")
    int actions(@Param("id") long id);
}
