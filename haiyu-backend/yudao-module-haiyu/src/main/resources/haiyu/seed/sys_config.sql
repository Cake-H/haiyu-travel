INSERT INTO sys_config (tenant_id, store_id, config_key, config_value)
VALUES
    (:tenantId, 0, 'order.payment_hold_minutes', JSON_OBJECT('value', 30)),
    (:tenantId, 0, 'order.archive_after_years', JSON_OBJECT('value', 2)),
    (:tenantId, 0, 'open.idempotency_ttl_hours', JSON_OBJECT('value', 24)),
    (:tenantId, 0, 'open.access_token_ttl_hours', JSON_OBJECT('value', 2)),
    (:tenantId, 0, 'open.webhook_retry', JSON_OBJECT('max_attempts', 8, 'delay_minutes', JSON_ARRAY(1, 5, 30))),
    (:tenantId, 0, 'audit.minimum_retention_months', JSON_OBJECT('value', 6))
ON DUPLICATE KEY UPDATE id = id
