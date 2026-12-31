-- Batch 3 数据库治理与新增管理后台菜单迁移（100% 幂等，零硬编码菜单主键与租户名）
-- 1. 为 018/020/021 缺失逻辑删除列的 7 张业务表幂等补齐 is_deleted 列
-- 2. 同步修正存量租户状态字典中订单状态 5（待还车验收）与车辆状态 5（调拨中）
-- 3. 注册第 3 批新增 Web 管理台菜单及权限码，并隐藏无关上游演示顶级目录

SET NAMES utf8mb4;

-- =========================================================================
-- 一、幂等补齐 7 张缺失表的 is_deleted 列
-- =========================================================================
DROP PROCEDURE IF EXISTS sp_haiyu_add_is_deleted;
DELIMITER $$
CREATE PROCEDURE sp_haiyu_add_is_deleted(IN p_table VARCHAR(64))
BEGIN
    IF EXISTS (
        SELECT 1 FROM information_schema.TABLES
        WHERE TABLE_SCHEMA = DATABASE() AND TABLE_NAME = p_table
    ) AND NOT EXISTS (
        SELECT 1 FROM information_schema.COLUMNS
        WHERE TABLE_SCHEMA = DATABASE() AND TABLE_NAME = p_table AND COLUMN_NAME = 'is_deleted'
    ) THEN
        SET @ddl = CONCAT(
            'ALTER TABLE `', p_table,
            '` ADD COLUMN `is_deleted` TINYINT UNSIGNED NOT NULL DEFAULT 0 COMMENT ''是否逻辑删除'''
        );
        PREPARE stmt FROM @ddl;
        EXECUTE stmt;
        DEALLOCATE PREPARE stmt;
    END IF;
END$$
DELIMITER ;

CALL sp_haiyu_add_is_deleted('org_mini_staff');
CALL sp_haiyu_add_is_deleted('rent_mini_reservation');
CALL sp_haiyu_add_is_deleted('sys_mini_wechat_binding');
CALL sp_haiyu_add_is_deleted('sys_provider_audit');
CALL sp_haiyu_add_is_deleted('sys_provider_dispatch');
CALL sp_haiyu_add_is_deleted('sys_channel_receipt');
CALL sp_haiyu_add_is_deleted('sys_review_record');
DROP PROCEDURE IF EXISTS sp_haiyu_add_is_deleted;

-- 放宽第三方凭据密文列容量以支持 4096 位 RSA 私钥/证书链（与前后端 16KB 校验对齐）
DROP PROCEDURE IF EXISTS sp_haiyu_widen_credential_cipher;
DELIMITER $$
CREATE PROCEDURE sp_haiyu_widen_credential_cipher()
BEGIN
    IF EXISTS (
        SELECT 1 FROM information_schema.COLUMNS
        WHERE TABLE_SCHEMA = DATABASE()
          AND TABLE_NAME = 'sys_provider_credential_version'
          AND COLUMN_NAME = 'ciphertext'
          AND DATA_TYPE = 'varbinary'
          AND CHARACTER_MAXIMUM_LENGTH < 32768
    ) THEN
        ALTER TABLE `sys_provider_credential_version`
            MODIFY COLUMN `ciphertext` MEDIUMBLOB NOT NULL COMMENT '含认证标签的凭据密文';
    END IF;
END$$
DELIMITER ;
CALL sp_haiyu_widen_credential_cipher();
DROP PROCEDURE IF EXISTS sp_haiyu_widen_credential_cipher;

-- =========================================================================
-- 二、对齐状态 5 字典口径（待还车验收 / 调拨中）
-- =========================================================================
UPDATE sys_status_dictionary
SET status_key = 'return_review', display_name = '待还车验收'
WHERE domain_code = 'rent_order' AND status_code = 5 AND is_deleted = 0;

UPDATE sys_status_dictionary
SET status_key = 'transferring', display_name = '调拨中'
WHERE domain_code = 'fleet_vehicle' AND status_code = 5 AND is_deleted = 0;

-- =========================================================================
-- 三、注册第 3 批新增 Web 管理后台菜单与权限码（按 path='/haiyu' 语义挂载）
-- =========================================================================
SET @haiyu_root = (SELECT id FROM system_menu WHERE parent_id = 0 AND path = '/haiyu' AND deleted = 0 LIMIT 1);

INSERT INTO system_menu (name, permission, type, sort, parent_id, path, icon, component, component_name, visible)
SELECT '押金扣款与争议', 'haiyu:finance:deposit-query', 2, 35, @haiyu_root, 'finance/deposit', 'ep:wallet',
       'haiyu/finance/deposit/index', 'HaiyuFinanceDeposit', 1
WHERE @haiyu_root IS NOT NULL
  AND NOT EXISTS (SELECT 1 FROM system_menu WHERE component = 'haiyu/finance/deposit/index' AND deleted = 0);

INSERT INTO system_menu (name, permission, type, sort, parent_id, path, icon, component, component_name, visible)
SELECT '财务日对账', 'haiyu:report:payment', 2, 36, @haiyu_root, 'finance/reconciliation', 'ep:document-checked',
       'haiyu/finance/reconciliation/index', 'HaiyuFinanceReconciliation', 1
WHERE @haiyu_root IS NOT NULL
  AND NOT EXISTS (SELECT 1 FROM system_menu WHERE component = 'haiyu/finance/reconciliation/index' AND deleted = 0);

INSERT INTO system_menu (name, permission, type, sort, parent_id, path, icon, component, component_name, visible)
SELECT '客户风控黑名单', 'haiyu:customer:blacklist-query', 2, 37, @haiyu_root, 'customer/blacklist', 'ep:warning',
       'haiyu/customer/blacklist/index', 'HaiyuCustomerBlacklist', 1
WHERE @haiyu_root IS NOT NULL
  AND NOT EXISTS (SELECT 1 FROM system_menu WHERE component = 'haiyu/customer/blacklist/index' AND deleted = 0);

SET @blacklist_menu = (SELECT id FROM system_menu WHERE component = 'haiyu/customer/blacklist/index' AND deleted = 0 LIMIT 1);
INSERT INTO system_menu (name, permission, type, sort, parent_id)
SELECT '客户黑名单登记与解除', 'haiyu:customer:blacklist-update', 3, 1, @blacklist_menu
WHERE @blacklist_menu IS NOT NULL
  AND NOT EXISTS (SELECT 1 FROM system_menu WHERE permission = 'haiyu:customer:blacklist-update' AND deleted = 0);

INSERT INTO system_menu (name, permission, type, sort, parent_id, path, icon, component, component_name, visible)
SELECT '车辆证照与GPS', 'haiyu:operations:fleet', 2, 38, @haiyu_root, 'fleet', 'ep:van',
       'haiyu/fleet/index', 'HaiyuFleetAsset', 1
WHERE @haiyu_root IS NOT NULL
  AND NOT EXISTS (SELECT 1 FROM system_menu WHERE component = 'haiyu/fleet/index' AND deleted = 0);

-- =========================================================================
-- 四、非破坏性隐藏一期无关的上游模块顶级菜单（保留数据，二期可按需重开）
-- =========================================================================
UPDATE system_menu
SET visible = 0
WHERE parent_id = 0
  AND deleted = 0
  AND path IN ('/crm', '/erp', '/mes', '/wms', '/hrm', '/fms', '/pms', '/oa', '/im', '/iot', '/ai');
