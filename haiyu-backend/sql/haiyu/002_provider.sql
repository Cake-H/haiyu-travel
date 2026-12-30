-- 海域第三方接入账号与租户菜单
CREATE TABLE IF NOT EXISTS sys_provider_account (
    `id` BIGINT UNSIGNED NOT NULL AUTO_INCREMENT COMMENT '主键 ID',
    `tenant_id` BIGINT UNSIGNED NOT NULL COMMENT '芋道租户 ID',
    `service_type` VARCHAR(32) CHARACTER SET ascii COLLATE ascii_bin NOT NULL COMMENT '服务能力编码',
    `provider_code` VARCHAR(32) CHARACTER SET ascii COLLATE ascii_bin NOT NULL COMMENT '供应商编码',
    `account_code` VARCHAR(64) CHARACTER SET ascii COLLATE ascii_bin NOT NULL COMMENT '租户内部账号编码',
    `external_account_ref` VARCHAR(128) CHARACTER SET ascii COLLATE ascii_bin NULL COMMENT '商户或服务账号标识',
    `secret_ref` VARCHAR(255) CHARACTER SET ascii COLLATE ascii_bin NULL COMMENT '密钥管理服务引用',
    `public_config` JSON NULL COMMENT '公开的适配器参数及证书版本引用',
    `is_enabled` TINYINT UNSIGNED NOT NULL DEFAULT 1 COMMENT '是否启用',
    `is_deleted` TINYINT UNSIGNED NOT NULL DEFAULT 0 COMMENT '是否逻辑删除',
    `gmt_create` DATETIME(3) NOT NULL DEFAULT CURRENT_TIMESTAMP(3) COMMENT '创建时间 UTC',
    `gmt_modified` DATETIME(3) NOT NULL DEFAULT CURRENT_TIMESTAMP(3) ON UPDATE CURRENT_TIMESTAMP(3) COMMENT '修改时间 UTC',
    PRIMARY KEY (`id`),
    UNIQUE KEY uk_tenant_service_account (tenant_id, service_type(32), account_code(64)),
    CONSTRAINT ck_sys_provider_account_flags CHECK (`is_deleted` IN (0, 1) AND `is_enabled` IN (0, 1))
) ENGINE = InnoDB DEFAULT CHARACTER SET = utf8mb4 COLLATE = utf8mb4_0900_ai_ci
  COMMENT = '微信支付、OCR、电子签、短信、GPS 等接入账号';

START TRANSACTION;

INSERT INTO system_menu (name, permission, type, sort, parent_id, path, icon, visible, always_show)
SELECT '企业运营', '', 1, 80, 0, '/haiyu', 'ep:office-building', b'1', b'1'
WHERE NOT EXISTS (
    SELECT 1 FROM system_menu WHERE parent_id = 0 AND type = 1 AND path = '/haiyu' AND deleted = b'0'
);

SET @haiyu_menu_id = (
    SELECT MIN(id) FROM system_menu WHERE parent_id = 0 AND type = 1 AND path = '/haiyu' AND deleted = b'0'
);

INSERT INTO system_menu (name, permission, type, sort, parent_id, path, icon, component, component_name, visible)
SELECT '第三方接入', 'haiyu:provider:query', 2, 20, @haiyu_menu_id, 'providers', 'ep:connection',
       'haiyu/provider/index', 'HaiyuProvider', b'1'
WHERE NOT EXISTS (
    SELECT 1 FROM system_menu
    WHERE parent_id = @haiyu_menu_id AND type = 2 AND permission = 'haiyu:provider:query' AND deleted = b'0'
);

SET @haiyu_provider_menu_id = (
    SELECT MIN(id) FROM system_menu
    WHERE parent_id = @haiyu_menu_id AND type = 2 AND permission = 'haiyu:provider:query' AND deleted = b'0'
);

INSERT INTO system_menu (name, permission, type, sort, parent_id)
SELECT ops.menu_name, ops.permission_code, 3, ops.sort_no, @haiyu_provider_menu_id
FROM (
    SELECT '绑定账号' AS menu_name, 'haiyu:provider:create' AS permission_code, 1 AS sort_no
    UNION ALL
    SELECT '启停账号', 'haiyu:provider:update', 2
) ops
WHERE NOT EXISTS (
    SELECT 1 FROM system_menu existing_menu
    WHERE existing_menu.parent_id = @haiyu_provider_menu_id
      AND existing_menu.permission = ops.permission_code
      AND existing_menu.deleted = b'0'
);

COMMIT;
SET @haiyu_provider_menu_id = NULL;
SET @haiyu_menu_id = NULL;
