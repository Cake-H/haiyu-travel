-- 为指定目标租户开通支付只读台账权限并初始化未启用的海域支付应用（零硬编码租户名/菜单主键）。
-- 用法：在会话中预先 SET @haiyu_target_tenant_id = <租户ID>; 未设置时安全空操作，避免误污染任意租户。
START TRANSACTION;

SET @haiyu_pay_tenant = @haiyu_target_tenant_id;
SELECT package_id INTO @haiyu_pay_package
FROM system_tenant
WHERE id = @haiyu_pay_tenant AND deleted = b'0'
LIMIT 1
FOR UPDATE;

SELECT menu_ids INTO @haiyu_pay_existing
FROM system_tenant_package
WHERE id = @haiyu_pay_package AND deleted = b'0'
LIMIT 1
FOR UPDATE;

SELECT id INTO @haiyu_pay_role
FROM system_role
WHERE tenant_id = @haiyu_pay_tenant AND code = 'tenant_admin' AND deleted = b'0'
LIMIT 1
FOR UPDATE;

CREATE TEMPORARY TABLE IF NOT EXISTS haiyu_pay_menu (id BIGINT PRIMARY KEY);
TRUNCATE TABLE haiyu_pay_menu;
INSERT INTO haiyu_pay_menu
WITH RECURSIVE permitted AS (
    SELECT id, parent_id FROM system_menu
    WHERE status = 0 AND deleted = b'0'
      AND permission IN ('pay:app:query', 'pay:order:query', 'pay:refund:query', 'pay:notify:query')
    UNION DISTINCT
    SELECT parent.id, parent.parent_id
    FROM system_menu parent JOIN permitted child ON parent.id = child.parent_id
    WHERE parent.status = 0 AND parent.deleted = b'0'
)
SELECT DISTINCT id FROM permitted;

CREATE TEMPORARY TABLE IF NOT EXISTS haiyu_pay_combined (id BIGINT PRIMARY KEY);
TRUNCATE TABLE haiyu_pay_combined;
INSERT IGNORE INTO haiyu_pay_combined
SELECT id FROM JSON_TABLE(COALESCE(@haiyu_pay_existing, '[]'), '$[*]' COLUMNS(id BIGINT PATH '$')) permissions
WHERE @haiyu_pay_tenant IS NOT NULL AND @haiyu_pay_package IS NOT NULL;
INSERT IGNORE INTO haiyu_pay_combined
SELECT id FROM haiyu_pay_menu
WHERE @haiyu_pay_tenant IS NOT NULL AND @haiyu_pay_package IS NOT NULL;

UPDATE system_tenant_package
SET menu_ids = (SELECT JSON_ARRAYAGG(id) FROM haiyu_pay_combined)
WHERE id = @haiyu_pay_package
  AND @haiyu_pay_tenant IS NOT NULL
  AND EXISTS (SELECT 1 FROM haiyu_pay_combined);

INSERT INTO system_role_menu (role_id, menu_id, tenant_id)
SELECT @haiyu_pay_role, allowed.id, @haiyu_pay_tenant
FROM haiyu_pay_menu allowed
WHERE @haiyu_pay_tenant IS NOT NULL AND @haiyu_pay_role IS NOT NULL
  AND NOT EXISTS (
    SELECT 1 FROM system_role_menu existing
    WHERE existing.tenant_id = @haiyu_pay_tenant AND existing.role_id = @haiyu_pay_role
      AND existing.menu_id = allowed.id AND existing.deleted = b'0'
);

INSERT INTO pay_app (tenant_id, app_key, name, status, remark, order_notify_url, refund_notify_url)
SELECT @haiyu_pay_tenant, 'haiyu-rental', '海域出行小程序', 1, '待完成微信商户接入', '', ''
WHERE @haiyu_pay_tenant IS NOT NULL
  AND NOT EXISTS (
    SELECT 1 FROM pay_app WHERE tenant_id = @haiyu_pay_tenant AND app_key = 'haiyu-rental' AND deleted = b'0'
);

COMMIT;
DROP TEMPORARY TABLE IF EXISTS haiyu_pay_menu, haiyu_pay_combined;
SET @haiyu_pay_existing = NULL, @haiyu_pay_tenant = NULL, @haiyu_pay_package = NULL, @haiyu_pay_role = NULL;
