-- 在已导入芋道系统表的目标库执行。本迁移初始化门店档案和权限。
-- 如果已有海域旧库，先将 org_store.org_id 映射到同租户的 system_dept.id。
SET NAMES utf8mb4;

CREATE TABLE IF NOT EXISTS org_store (
    `id` BIGINT UNSIGNED NOT NULL AUTO_INCREMENT COMMENT '主键 ID',
    `tenant_id` BIGINT UNSIGNED NOT NULL COMMENT '租户 ID',
    `org_id` BIGINT UNSIGNED NOT NULL COMMENT '芋道部门 ID',
    `store_code` VARCHAR(32) CHARACTER SET ascii COLLATE ascii_bin NOT NULL COMMENT '门店编码',
    `store_name` VARCHAR(120) NOT NULL COMMENT '门店名称',
    `city_code` CHAR(6) CHARACTER SET ascii COLLATE ascii_bin NOT NULL COMMENT '行政区划编码',
    `time_zone` VARCHAR(64) CHARACTER SET ascii COLLATE ascii_bin NOT NULL DEFAULT 'Asia/Shanghai' COMMENT 'IANA 门店时区',
    `address` VARCHAR(255) NOT NULL COMMENT '门店地址',
    `telephone` VARCHAR(32) CHARACTER SET ascii COLLATE ascii_bin NULL COMMENT '对外服务电话',
    `latitude` DECIMAL(8,6) NOT NULL COMMENT '门店纬度',
    `longitude` DECIMAL(9,6) NOT NULL COMMENT '门店经度',
    `is_delivery_supported` TINYINT UNSIGNED NOT NULL DEFAULT 0 COMMENT '是否提供上门服务',
    `pickup_guide` VARCHAR(500) NULL COMMENT '到店取车指引',
    `merged_store_id` BIGINT UNSIGNED NULL COMMENT '被合并后的接收门店 ID',
    `status` TINYINT UNSIGNED NOT NULL DEFAULT 1 COMMENT '营业状态，1启用 2停用 3已合并',
    `is_deleted` TINYINT UNSIGNED NOT NULL DEFAULT 0 COMMENT '是否逻辑删除',
    `gmt_create` DATETIME(3) NOT NULL DEFAULT CURRENT_TIMESTAMP(3) COMMENT '创建时间 UTC',
    `gmt_modified` DATETIME(3) NOT NULL DEFAULT CURRENT_TIMESTAMP(3) ON UPDATE CURRENT_TIMESTAMP(3) COMMENT '修改时间 UTC',
    PRIMARY KEY (`id`),
    UNIQUE KEY uk_tenant_store_code (tenant_id, store_code(32)),
    KEY idx_tenant_city_status (tenant_id, city_code, is_deleted, status),
    KEY idx_tenant_org_id (tenant_id, org_id, is_deleted),
    CONSTRAINT ck_org_store_flags CHECK (`is_deleted` IN (0, 1) AND `is_delivery_supported` IN (0, 1)),
    CONSTRAINT ck_org_store_coordinates CHECK (latitude BETWEEN -90 AND 90 AND longitude BETWEEN -180 AND 180),
    CONSTRAINT ck_org_store_merge CHECK (status <> 3 OR NOT ISNULL(merged_store_id))
) ENGINE = InnoDB DEFAULT CHARACTER SET = utf8mb4 COLLATE = utf8mb4_0900_ai_ci
  COMMENT = '门店、营业地点及送取服务配置';

ALTER TABLE org_store ALTER COLUMN tenant_id DROP DEFAULT;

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
SELECT '门店管理', 'haiyu:store:query', 2, 10, @haiyu_menu_id, 'stores', 'ep:shop',
       'haiyu/store/index', 'HaiyuStore', b'1'
WHERE NOT EXISTS (
    SELECT 1 FROM system_menu
    WHERE parent_id = @haiyu_menu_id AND type = 2 AND permission = 'haiyu:store:query' AND deleted = b'0'
);

SET @haiyu_store_menu_id = (
    SELECT MIN(id) FROM system_menu
    WHERE parent_id = @haiyu_menu_id AND type = 2 AND permission = 'haiyu:store:query' AND deleted = b'0'
);

INSERT INTO system_menu (name, permission, type, sort, parent_id)
SELECT ops.menu_name, ops.permission_code, 3, ops.sort_no, @haiyu_store_menu_id
FROM (
    SELECT '新增门店' AS menu_name, 'haiyu:store:create' AS permission_code, 1 AS sort_no
    UNION ALL
    SELECT '编辑门店', 'haiyu:store:update', 2
) ops
WHERE NOT EXISTS (
    SELECT 1 FROM system_menu existing_menu
    WHERE existing_menu.parent_id = @haiyu_store_menu_id
      AND existing_menu.permission = ops.permission_code
      AND existing_menu.deleted = b'0'
);

COMMIT;
SET @haiyu_store_menu_id = NULL;
SET @haiyu_menu_id = NULL;
