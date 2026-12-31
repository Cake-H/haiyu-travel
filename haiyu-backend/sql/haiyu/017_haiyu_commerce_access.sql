-- 为指定目标租户开通一期租赁商城及海域核心菜单（消除硬编码租户名、用户名与 12 个菜单主键）。
-- 用法：在会话中预先 SET @haiyu_target_tenant_id = <租户ID>; 未设置时安全空操作。
START TRANSACTION;

SET @company = @haiyu_target_tenant_id;
SET @package = (SELECT package_id FROM system_tenant WHERE id = @company AND deleted = 0 LIMIT 1);
SET @admin = (
    SELECT id FROM system_role
    WHERE tenant_id = @company AND code = 'tenant_admin' AND deleted = 0 AND status = 0
    LIMIT 1
);
SET @existing = (
    SELECT menu_ids FROM system_tenant_package
    WHERE id = @package AND status = 0 AND deleted = 0
    LIMIT 1
    FOR UPDATE
);

CREATE TEMPORARY TABLE IF NOT EXISTS commerce_grant (id BIGINT PRIMARY KEY);
TRUNCATE TABLE commerce_grant;

INSERT INTO commerce_grant
WITH RECURSIVE eligible AS (
    SELECT id, parent_id FROM system_menu
    WHERE parent_id = 0 AND path IN ('/mall', '/member', '/bpm') AND deleted = 0 AND status = 0
    UNION ALL
    SELECT m.id, m.parent_id
    FROM eligible p
    JOIN system_menu m ON m.parent_id = p.id
    WHERE m.deleted = 0 AND m.status = 0
      -- 按语义路由/权限排除拼团、砍价、秒杀、页面装修、快递、分销提现与钱包调账
      AND COALESCE(m.path, '') NOT IN ('seckill', 'bargain', 'combination', 'diy', 'express', 'brokerage', 'wallet', 'demo')
      AND COALESCE(m.permission, '') NOT IN ('bpm:model:import', 'bpm:model:clean', 'trade:after-sale:refund')
)
SELECT DISTINCT id FROM eligible
WHERE @company IS NOT NULL AND @package IS NOT NULL;

INSERT IGNORE INTO commerce_grant
SELECT id FROM system_menu
WHERE @company IS NOT NULL AND @package IS NOT NULL
  AND deleted = 0 AND status = 0
  AND (
    path = '/haiyu'
    OR permission IN (
      'haiyu:store:query', 'haiyu:operations:query', 'haiyu:operations:order',
      'haiyu:operations:fleet', 'haiyu:operations:stock'
    )
  );

CREATE TEMPORARY TABLE IF NOT EXISTS commerce_combined (id BIGINT PRIMARY KEY);
TRUNCATE TABLE commerce_combined;
INSERT IGNORE INTO commerce_combined
SELECT id FROM JSON_TABLE(COALESCE(@existing, '[]'), '$[*]' COLUMNS(id BIGINT PATH '$')) j
WHERE @company IS NOT NULL AND @package IS NOT NULL;
INSERT IGNORE INTO commerce_combined
SELECT id FROM commerce_grant
WHERE @company IS NOT NULL AND @package IS NOT NULL;

UPDATE system_tenant_package
SET menu_ids = (SELECT JSON_ARRAYAGG(id) FROM commerce_combined)
WHERE id = @package
  AND @company IS NOT NULL
  AND EXISTS (SELECT 1 FROM commerce_combined);

INSERT INTO system_role_menu (role_id, menu_id, tenant_id)
SELECT @admin, g.id, @company
FROM commerce_grant g
WHERE @company IS NOT NULL AND @admin IS NOT NULL
  AND NOT EXISTS (
    SELECT 1 FROM system_role_menu rm
    WHERE rm.role_id = @admin AND rm.tenant_id = @company AND rm.menu_id = g.id AND rm.deleted = 0
);

COMMIT;
DROP TEMPORARY TABLE IF EXISTS commerce_grant, commerce_combined;
SET @company = NULL, @package = NULL, @admin = NULL, @existing = NULL;
