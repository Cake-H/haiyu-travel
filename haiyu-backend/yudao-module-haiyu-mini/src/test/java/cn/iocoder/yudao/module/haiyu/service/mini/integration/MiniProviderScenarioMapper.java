package cn.iocoder.yudao.module.haiyu.service.mini.integration;

import org.apache.ibatis.annotations.Insert;
import org.apache.ibatis.annotations.Param;
import org.apache.ibatis.annotations.Select;
import org.apache.ibatis.annotations.Update;

/** 仅使用隔离库的合成数据。具名场景通过测试用 MyBatis-Plus 会话执行。 */
interface MiniProviderScenarioMapper {

    @Insert("""
            INSERT INTO sys_provider_grant(tenant_id,provider_code,is_enabled,daily_limit,operator_id)
            VALUES(601,'WECHAT',1,100,88),(602,'WECHAT',1,100,88),(601,'TENCENT',1,100,88)
            """)
    int seedGrants();

    @Insert("""
            INSERT INTO member_user(id,tenant_id) VALUES(601,601),(602,602)
            """)
    int seedMembers();

    @Select("""
            SELECT LOCATE('first-test-value',ciphertext)>0 FROM sys_provider_credential_version
            WHERE tenant_id=601 AND account_id=#{accountId}
            """)
    Boolean containsPlaintext(@Param("accountId") long accountId);

    @Select("""
            SELECT config FROM pay_channel WHERE tenant_id=601
            """)
    String paymentConfig();

    @Select("""
            SELECT id FROM pay_app WHERE tenant_id=601
            """)
    Long applicationId();

    @Update("""
            UPDATE sys_provider_grant SET daily_limit=used_today WHERE tenant_id=601 AND provider_code='WECHAT'
            """)
    int exhaustQuota();

    @Update("""
            UPDATE sys_provider_grant SET is_enabled=0 WHERE tenant_id=601 AND provider_code='WECHAT'
            """)
    int revokeGrant();
}
