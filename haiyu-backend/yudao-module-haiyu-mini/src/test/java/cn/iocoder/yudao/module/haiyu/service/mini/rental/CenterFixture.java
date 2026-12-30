package cn.iocoder.yudao.module.haiyu.service.mini.rental;

import org.apache.ibatis.annotations.Insert;
import org.apache.ibatis.annotations.Param;
import org.apache.ibatis.annotations.Select;

interface CenterFixture {

    @Insert("""
            INSERT INTO sys_message_template(id, tenant_id, store_id, template_code, version_no, channel_type, template_payload)
            VALUES(91, 8, 1, 'NOTICE', 1, 3, JSON_OBJECT('title','消息','content','验收'))
            """)
    int template();

    @Insert("""
            INSERT INTO sys_message(tenant_id, message_no, template_id, customer_id, entity_type, entity_id,
                                    channel_type, status, sent_at)
            SELECT 8, 'customer-test', 91, id, 'ORDER', 1, 3, 3, UTC_TIMESTAMP(3)
            FROM cust_customer WHERE tenant_id = 8 AND member_user_id = #{member} AND is_deleted = 0
            """)
    int customer(@Param("member") long member);

    @Insert("""
            INSERT INTO sys_message(tenant_id, message_no, template_id, staff_id, entity_type, entity_id,
                                    channel_type, status, sent_at)
            VALUES(8, 'staff-test', 91, 55, 'ORDER', 1, 3, 3, UTC_TIMESTAMP(3))
            """)
    int employee();

    @Insert("""
            INSERT INTO sys_config(tenant_id, store_id, config_key, config_value)
            VALUES(8, 1, 'customer.published_faq', JSON_ARRAY('airport')),
                  (8, 0, 'customer.published_faq', JSON_ARRAY('tenant'))
            """)
    int faq();

    @Select("""
            SELECT status FROM cust_phone WHERE tenant_id = 8 AND customer_id = #{customer}
              AND mobile_digest = #{digest} AND is_deleted = 0
            """)
    int phoneStatus(@Param("customer") long customer, @Param("digest") byte[] digest);

}
