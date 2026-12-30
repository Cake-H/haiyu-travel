-- 仅在本地海域出行开通。其他企业通过「租户套餐」和「角色管理」开通。
START TRANSACTION;
SET @company = (SELECT id FROM system_tenant WHERE name='海域出行' AND deleted=0 FOR UPDATE);
SET @package = (SELECT package_id FROM system_tenant WHERE id=@company);
SET @admin = (SELECT r.id FROM system_role r JOIN system_user_role ur ON ur.role_id=r.id AND ur.tenant_id=r.tenant_id
    JOIN system_users u ON u.id=ur.user_id AND u.tenant_id=ur.tenant_id
    WHERE r.tenant_id=@company AND r.code='tenant_admin' AND u.username='haiyuadmin'
      AND r.deleted=0 AND ur.deleted=0 AND u.deleted=0 AND r.status=0 AND u.status=0);
SET @existing = (SELECT menu_ids FROM system_tenant_package WHERE id=@package AND status=0 AND deleted=0 FOR UPDATE);
CREATE TEMPORARY TABLE commerce_assertion (ok INT NOT NULL PRIMARY KEY);
INSERT INTO commerce_assertion VALUES (1);
INSERT INTO commerce_assertion SELECT 1 WHERE @company IS NULL OR @admin IS NULL OR @package IS NULL
    OR @existing IS NULL OR @package=0 OR (SELECT COUNT(*) FROM system_tenant WHERE deleted=0 AND package_id=@package)<>1
    OR EXISTS(SELECT 1 FROM system_user_role WHERE tenant_id=@company AND role_id=@admin AND deleted=0 GROUP BY role_id HAVING COUNT(*)<>1);
CREATE TEMPORARY TABLE commerce_grant (id BIGINT PRIMARY KEY);
INSERT INTO commerce_grant
WITH RECURSIVE eligible AS (
    SELECT id,parent_id FROM system_menu WHERE parent_id=0 AND path IN ('/mall','/member','/bpm') AND deleted=0 AND status=0
    UNION ALL
    SELECT m.id,m.parent_id FROM eligible p JOIN system_menu m ON m.parent_id=p.id
    WHERE m.deleted=0 AND m.status=0
      -- 不开通演示、脚本、钱包调账、佣金提现、拼团、砍价、秒杀、页面装修及快递。
      AND m.id NOT IN (3,759,764,451,848,432,372,390,397,517,841,352)
      AND m.permission NOT IN ('bpm:model:import','bpm:model:clean','trade:after-sale:refund')
)
SELECT id FROM eligible;
INSERT IGNORE INTO commerce_grant SELECT id FROM system_menu WHERE deleted=0 AND status=0 AND
    (path='/haiyu' OR permission IN ('haiyu:store:query','haiyu:operations:query','haiyu:operations:order','haiyu:operations:fleet','haiyu:operations:stock'));
INSERT INTO commerce_assertion SELECT 1 WHERE (SELECT COUNT(*) FROM commerce_grant g JOIN system_menu m ON m.id=g.id
    WHERE m.permission IN ('rental:booking:create','member:user:query','product:spu:query','trade:order:query','promotion:kefu-message:send',
        'statistics:trade:query','bpm:task:query','promotion:coupon-template:query'))<>8;
CREATE TEMPORARY TABLE commerce_combined (id BIGINT PRIMARY KEY);
INSERT IGNORE INTO commerce_combined SELECT id FROM JSON_TABLE(@existing,'$[*]' COLUMNS(id BIGINT PATH '$')) j;
INSERT IGNORE INTO commerce_combined SELECT id FROM commerce_grant;
UPDATE system_tenant_package SET menu_ids=(SELECT JSON_ARRAYAGG(id) FROM commerce_combined) WHERE id=@package;
INSERT INTO system_role_menu(role_id,menu_id,tenant_id)
SELECT @admin,g.id,@company FROM commerce_grant g WHERE NOT EXISTS(
    SELECT 1 FROM system_role_menu rm WHERE rm.role_id=@admin AND rm.tenant_id=@company AND rm.menu_id=g.id AND rm.deleted=0);
COMMIT;
DROP TEMPORARY TABLE commerce_assertion,commerce_grant,commerce_combined;
SET @company=NULL,@package=NULL,@admin=NULL,@existing=NULL;
