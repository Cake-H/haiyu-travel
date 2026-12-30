package cn.iocoder.yudao.module.haiyu.service.mini.rental;

import org.apache.ibatis.annotations.Insert;
import org.apache.ibatis.annotations.Param;
import org.apache.ibatis.annotations.Select;
import org.apache.ibatis.annotations.Update;

interface OutboxFixture {

    @Insert("""
            INSERT INTO sys_channel_receipt(tenant_id, job_key, service_type, account_id, version_ref, action_code, state)
            VALUES(8, 'NOTICE:receipt-fixture', 'NOTICE', 88, 'local:v1', 'MESSAGE', 'ACCEPTED')
            """)
    int prepare();

    @Select("SELECT status FROM open_event_outbox WHERE tenant_id = 8 AND id = #{id}")
    int state(@Param("id") long id);

    @Update("UPDATE open_event_outbox SET available_at = UTC_TIMESTAMP(3) WHERE tenant_id = 8 AND id = #{id}")
    int due(@Param("id") long id);

    @Update("UPDATE open_event_outbox SET lease_until = UTC_TIMESTAMP(3) WHERE tenant_id = 8 AND id = #{id}")
    int expire(@Param("id") long id);

}
