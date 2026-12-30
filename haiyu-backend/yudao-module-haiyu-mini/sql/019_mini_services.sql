-- 依赖 haiyu_travel_init.sql 和 018_mini.sql。可重复执行，无演示数据。
CREATE TABLE IF NOT EXISTS rent_mini_selection (
    id BIGINT UNSIGNED NOT NULL AUTO_INCREMENT COMMENT '主键',
    tenant_id BIGINT UNSIGNED NOT NULL COMMENT '租户',
    quote_id BIGINT UNSIGNED NOT NULL COMMENT '原始报价',
    staff_id BIGINT UNSIGNED NULL COMMENT '代客开单员工',
    options_snapshot JSON NOT NULL COMMENT '增值服务、计费方式及成交单价',
    contact_cipher VARBINARY(1024) NULL COMMENT '加密联系人',
    gmt_create DATETIME(3) NOT NULL DEFAULT CURRENT_TIMESTAMP(3) COMMENT '创建时间',
    gmt_modified DATETIME(3) NOT NULL DEFAULT CURRENT_TIMESTAMP(3) ON UPDATE CURRENT_TIMESTAMP(3) COMMENT '修改时间',
    is_deleted TINYINT UNSIGNED NOT NULL DEFAULT 0 COMMENT '逻辑删除',
    PRIMARY KEY (id),
    UNIQUE KEY uk_tenant_quote (tenant_id,quote_id)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COMMENT='移动预订的联系人及增值服务';

CREATE TABLE IF NOT EXISTS sys_mini_request (
    id BIGINT UNSIGNED NOT NULL AUTO_INCREMENT COMMENT '主键',
    tenant_id BIGINT UNSIGNED NOT NULL COMMENT '租户',
    request_no VARCHAR(40) CHARACTER SET ascii NOT NULL COMMENT '外部幂等号',
    customer_id BIGINT UNSIGNED NOT NULL COMMENT '客户',
    service_type VARCHAR(32) CHARACTER SET ascii NOT NULL COMMENT '服务类型',
    entity_id BIGINT UNSIGNED NOT NULL COMMENT '业务单据',
    provider_account_id BIGINT UNSIGNED NULL COMMENT '授权渠道账户',
    payload_cipher MEDIUMBLOB NOT NULL COMMENT '加密请求快照',
    result_cipher MEDIUMBLOB NULL COMMENT '加密结果',
    status TINYINT UNSIGNED NOT NULL DEFAULT 1 COMMENT '1等待受理 2处理中 3待本人确认 4成功 5失败',
    gmt_create DATETIME(3) NOT NULL DEFAULT CURRENT_TIMESTAMP(3) COMMENT '创建时间',
    gmt_modified DATETIME(3) NOT NULL DEFAULT CURRENT_TIMESTAMP(3) ON UPDATE CURRENT_TIMESTAMP(3) COMMENT '修改时间',
    is_deleted TINYINT UNSIGNED NOT NULL DEFAULT 0 COMMENT '逻辑删除',
    PRIMARY KEY (id),
    UNIQUE KEY uk_tenant_request (tenant_id,request_no),
    KEY idx_tenant_business (tenant_id,customer_id,service_type,entity_id,status),
    KEY idx_tenant_pending (tenant_id,status,gmt_modified)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COMMENT='无资质时保留待受理请求，由授权适配器处理';
