CREATE TABLE IF NOT EXISTS sys_provider_grant (
    id BIGINT UNSIGNED NOT NULL AUTO_INCREMENT COMMENT '主键 ID',
    tenant_id BIGINT UNSIGNED NOT NULL COMMENT '获授权租户 ID',
    provider_code VARCHAR(32) CHARACTER SET ascii COLLATE ascii_bin NOT NULL COMMENT '供应商编码',
    is_enabled TINYINT UNSIGNED NOT NULL DEFAULT 0 COMMENT '是否授权',
    daily_limit INT UNSIGNED NOT NULL COMMENT 'UTC 每日连接验证上限',
    usage_date DATE NULL COMMENT '当前计数 UTC 日期',
    used_today INT UNSIGNED NOT NULL DEFAULT 0 COMMENT '计数日期已发起的验证次数',
    operator_id BIGINT UNSIGNED NOT NULL COMMENT '授权操作人 ID',
    gmt_create DATETIME(3) NOT NULL DEFAULT CURRENT_TIMESTAMP(3) COMMENT '创建时间 UTC',
    gmt_modified DATETIME(3) NOT NULL DEFAULT CURRENT_TIMESTAMP(3) ON UPDATE CURRENT_TIMESTAMP(3) COMMENT '修改时间 UTC',
    PRIMARY KEY (id),
    UNIQUE KEY uk_tenant_provider (tenant_id,provider_code),
    CONSTRAINT ck_sys_provider_grant CHECK (is_enabled IN (0,1) AND daily_limit BETWEEN 1 AND 10000)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_0900_ai_ci COMMENT='平台供应商授权及连接验证配额';
