-- 仅开通已存在的「海域企业运营」专属套餐。企业账号查看本租户支付台账。
-- 首次创建未启用的海域出行小程序支付应用，后续执行保留已有配置。
START TRANSACTION;

CREATE TEMPORARY TABLE haiyu_pay_assert (id TINYINT PRIMARY KEY);
INSERT INTO haiyu_pay_assert VALUES (1);

SELECT id, package_id INTO @haiyu_pay_tenant, @haiyu_pay_package
FROM system_tenant WHERE name='海域出行' AND deleted=b'0' FOR UPDATE;
SELECT menu_ids INTO @haiyu_pay_existing
FROM system_tenant_package
WHERE id=@haiyu_pay_package AND name='海域企业运营' AND deleted=b'0' FOR UPDATE;
SELECT id INTO @haiyu_pay_role
FROM system_role
WHERE tenant_id=@haiyu_pay_tenant AND code='tenant_admin' AND deleted=b'0' FOR UPDATE;
INSERT INTO haiyu_pay_assert SELECT 1
WHERE @haiyu_pay_role IS NULL OR @haiyu_pay_existing IS NULL
   OR (SELECT COUNT(*) FROM system_tenant WHERE package_id=@haiyu_pay_package AND deleted=b'0')<>1;

CREATE TEMPORARY TABLE haiyu_pay_menu (id BIGINT PRIMARY KEY);
INSERT INTO haiyu_pay_menu
WITH RECURSIVE permitted AS (
    SELECT id,parent_id FROM system_menu
    WHERE status=0 AND deleted=b'0'
      AND permission IN ('pay:app:query','pay:order:query','pay:refund:query','pay:notify:query')
    UNION DISTINCT
    SELECT parent.id,parent.parent_id
    FROM system_menu parent JOIN permitted child ON parent.id=child.parent_id
    WHERE parent.status=0 AND parent.deleted=b'0'
)
SELECT DISTINCT id FROM permitted;
INSERT INTO haiyu_pay_assert SELECT 1 WHERE (SELECT COUNT(*) FROM haiyu_pay_menu)<>9;

CREATE TEMPORARY TABLE haiyu_pay_combined (id BIGINT PRIMARY KEY);
INSERT INTO haiyu_pay_combined
SELECT id FROM JSON_TABLE(@haiyu_pay_existing,'$[*]' COLUMNS(id BIGINT PATH '$')) permissions;
INSERT IGNORE INTO haiyu_pay_combined SELECT id FROM haiyu_pay_menu;

UPDATE system_tenant_package
SET menu_ids=(SELECT JSON_ARRAYAGG(id) FROM haiyu_pay_combined)
WHERE id=@haiyu_pay_package;
INSERT INTO system_role_menu (role_id,menu_id,tenant_id)
SELECT @haiyu_pay_role,allowed.id,@haiyu_pay_tenant
FROM haiyu_pay_menu allowed
WHERE NOT EXISTS (
    SELECT 1 FROM system_role_menu existing
    WHERE existing.tenant_id=@haiyu_pay_tenant AND existing.role_id=@haiyu_pay_role
      AND existing.menu_id=allowed.id AND existing.deleted=b'0'
);

INSERT INTO pay_app (tenant_id,app_key,name,status,remark,order_notify_url,refund_notify_url)
SELECT @haiyu_pay_tenant,'haiyu-rental','海域出行小程序',1,'待完成微信商户接入','',''
WHERE NOT EXISTS (
    SELECT 1 FROM pay_app WHERE tenant_id=@haiyu_pay_tenant AND app_key='haiyu-rental' AND deleted=b'0'
);

COMMIT;
DROP TEMPORARY TABLE haiyu_pay_assert, haiyu_pay_menu, haiyu_pay_combined;
SET @haiyu_pay_existing=NULL, @haiyu_pay_tenant=NULL, @haiyu_pay_package=NULL, @haiyu_pay_role=NULL;
