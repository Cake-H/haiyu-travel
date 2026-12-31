-- 仅在核验结构与备份后手工部署。未产生重试记录的历史订单按原到期时间处理。
CREATE TABLE IF NOT EXISTS rent_expiry_retry (
    id BIGINT UNSIGNED NOT NULL AUTO_INCREMENT,
    tenant_id BIGINT UNSIGNED NOT NULL,
    order_id BIGINT UNSIGNED NOT NULL,
    attempt_count TINYINT UNSIGNED NOT NULL DEFAULT 0,
    lease_token CHAR(36) CHARACTER SET ascii COLLATE ascii_bin NULL,
    next_retry_at DATETIME(3) NULL COMMENT 'UTC，领取期间为租约截止，NULL 表示结束或待人工核对',
    is_deleted TINYINT UNSIGNED NOT NULL DEFAULT 0,
    gmt_create DATETIME(3) NOT NULL DEFAULT CURRENT_TIMESTAMP(3),
    gmt_modified DATETIME(3) NOT NULL DEFAULT CURRENT_TIMESTAMP(3) ON UPDATE CURRENT_TIMESTAMP(3),
    PRIMARY KEY (id),
    UNIQUE KEY uk_tenant_order (tenant_id, order_id),
    KEY idx_tenant_retry (tenant_id, is_deleted, next_retry_at, order_id)
) ENGINE=InnoDB COMMENT='未付款预订过期重试，最终处理依据订单及状态流水';
