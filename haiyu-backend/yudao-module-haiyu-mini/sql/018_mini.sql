-- 在海域业务库 016 之后执行。复用原生 member_user / system_users 和 015 的会员关联。
-- 不自动授权。只有企业审核并绑定的员工可使用移动端。回退先停用模块，保留业务数据。
SET NAMES utf8mb4;
CREATE TABLE IF NOT EXISTS org_mini_staff (
    id BIGINT UNSIGNED NOT NULL AUTO_INCREMENT COMMENT '主键',
    tenant_id BIGINT UNSIGNED NOT NULL COMMENT '本企业租户',
    member_user_id BIGINT NOT NULL COMMENT '已验证会员',
    staff_id BIGINT NOT NULL COMMENT '芋道在职员工',
    is_enabled TINYINT UNSIGNED NOT NULL DEFAULT 0 COMMENT '是否启用',
    is_dispatcher TINYINT UNSIGNED NOT NULL DEFAULT 0 COMMENT '是否可调度授权门店的全部任务',
    gmt_create DATETIME(3) NOT NULL DEFAULT CURRENT_TIMESTAMP(3) COMMENT '创建 UTC',
    gmt_modified DATETIME(3) NOT NULL DEFAULT CURRENT_TIMESTAMP(3) ON UPDATE CURRENT_TIMESTAMP(3) COMMENT '更新 UTC',
    PRIMARY KEY (id),
    UNIQUE KEY uk_tenant_member (tenant_id, member_user_id),
    UNIQUE KEY uk_tenant_staff (tenant_id, staff_id),
    CONSTRAINT ck_mini_flags CHECK (is_enabled IN (0,1) AND is_dispatcher IN (0,1))
) ENGINE=InnoDB COMMENT='移动作业账号关联，部门范围和功能权限实时取自芋道';

CREATE TABLE IF NOT EXISTS rent_mini_reservation (
    id BIGINT UNSIGNED NOT NULL AUTO_INCREMENT COMMENT '主键',
    tenant_id BIGINT UNSIGNED NOT NULL COMMENT '租户',
    quote_id BIGINT UNSIGNED NOT NULL COMMENT '租赁报价',
    customer_id BIGINT UNSIGNED NOT NULL COMMENT '报价客户',
    delivery_cipher VARBINARY(2048) NULL COMMENT 'AES-GCM 配送地址和选点，空为到店',
    delivery_cent BIGINT UNSIGNED NOT NULL DEFAULT 0 COMMENT '核定上门费，分',
    agreement_version VARCHAR(48) NULL COMMENT '下单确认的预订条款版本',
    accepted_at DATETIME(3) NULL COMMENT '客户确认 UTC',
    gmt_create DATETIME(3) NOT NULL DEFAULT CURRENT_TIMESTAMP(3) COMMENT '创建 UTC',
    gmt_modified DATETIME(3) NOT NULL DEFAULT CURRENT_TIMESTAMP(3) ON UPDATE CURRENT_TIMESTAMP(3) COMMENT '更新 UTC',
    PRIMARY KEY (id),
    UNIQUE KEY uk_tenant_quote (tenant_id, quote_id),
    KEY idx_tenant_customer (tenant_id, customer_id, gmt_create)
) ENGINE=InnoDB COMMENT='移动预订补充信息，联系人使用已验证会员本人';
