-- 海域出行一站式综合服务平台业务数据库 V1.2
-- MySQL 8.0.16+ 本地开发库初始化。以 UTF-8 执行，客户端遇到错误即停止。
-- 目标库固定为 haiyu_dev。已导入芋道 MySQL、Quartz 和 sql/haiyu/001_store.sql 时，可直接执行本脚本补齐业务表。
-- 首次搭建时，在同一 haiyu_dev 库按以上顺序导入前三个脚本，随后执行本脚本。
-- 此后按顺序执行 haiyu-backend/sql/haiyu/002 至 016。企业专用授权仅在开通对应租户时执行。
-- 已执行至 013 的开发库直接增量执行 014 至 016。017 仅用于海域出行独占套餐的首次授权。
-- member_*、product_*、promotion_*、trade_*、bpm_* 等由 014 初始化。015 仅退役空的重复主表。
-- 同一版本可重跑。已有版本的表结构和数据映射通过版本迁移处理。
-- 表前缀按数据归属划分。org_ 门店与组织扩展，cust_ 客户，fleet_ 车队，rent_ 租赁与履约，
-- fin_ 账务，svc_ 服务扩展，mkt_ 营销，bi_ 经营数据，sys_ 海域共享能力，open_ API 与集成事件。
-- 芋道 system_* 与 infra_* 由上游 SQL 初始化。后台、顾客端和门店端通过各自 API 共用海域业务数据。
-- 芋道负责租户、部门、员工、角色和菜单。org_store.org_id 对应 system_dept.id。
-- 员工引用对应 system_users.id。通过芋道服务校验框架实体及租户、门店范围，避免跨模块关联查询。
-- 业务写入必须由已鉴权的服务显式提供 tenant_id。默认租户号仅用于初始化种子，可在执行前指定
-- @haiyu_seed_tenant_id 为部署环境已存在的芋道租户编号。
-- 应用连接按 UTC 设置会话时区并启用严格模式，DATETIME(3) 存 UTC。
-- 营业、价格、库存和报表的 DATE 是所属门店本地自然日。
-- 租赁域内部引用用 BIGINT UNSIGNED，原生模块引用与对应主键的有符号类型一致。应用校验同租户引用、多门店授权和跨表事务。
-- 内部 id 自增且全局唯一，接口使用规则化业务单号。MySQL 主键索引固定显示为 PRIMARY。
-- 金额单位为分。金额方向和结算差额单独表达。文件保存私有对象引用，下载链接由服务签发。
-- 租赁扩展表中的证件、手机号、轨迹等敏感字段写入应用层加密结果，密钥在密钥管理服务中托管。
-- 用于等值查重的手机号指纹是租户密钥 HMAC-SHA256。外部不透明标识的 SHA-256 指纹按原始字节计算。
-- 交易应用使用最小权限。资金、状态、审计等追加流水仅授予 SELECT 和 INSERT，归档保留及到期清理由独立运维账号处理。
-- 本脚本采用会话级设置。备份、复制、密钥管理、账号授权和接口鉴权由部署环境配置。

SET @haiyu_saved_sql_mode = @@SESSION.sql_mode;
SET @haiyu_saved_time_zone = @@SESSION.time_zone;
SET @haiyu_saved_auto_increment_increment = @@SESSION.auto_increment_increment;
SET @haiyu_saved_auto_increment_offset = @@SESSION.auto_increment_offset;
SET @haiyu_saved_character_set_client = @@SESSION.character_set_client;
SET @haiyu_saved_character_set_connection = @@SESSION.character_set_connection;
SET @haiyu_saved_character_set_results = @@SESSION.character_set_results;
SET @haiyu_saved_collation_connection = @@SESSION.collation_connection;

SET NAMES utf8mb4 COLLATE utf8mb4_0900_ai_ci;
SET SESSION time_zone = '+00:00';
SET SESSION sql_mode = 'ONLY_FULL_GROUP_BY,STRICT_ALL_TABLES,NO_ZERO_IN_DATE,NO_ZERO_DATE,ERROR_FOR_DIVISION_BY_ZERO,NO_ENGINE_SUBSTITUTION';
SET SESSION auto_increment_increment = 1;
SET SESSION auto_increment_offset = 1;

CREATE DATABASE IF NOT EXISTS haiyu_dev
    DEFAULT CHARACTER SET utf8mb4
    DEFAULT COLLATE utf8mb4_0900_ai_ci;

USE haiyu_dev;

-- 会员、等级、积分和标签由 member_* 管理。券模板与实例使用 promotion_coupon_template、promotion_coupon。
-- M1 门店配置、门店数据授权与业务审计
CREATE TABLE IF NOT EXISTS org_store (
    `id` BIGINT UNSIGNED NOT NULL AUTO_INCREMENT COMMENT '主键 ID',
    `tenant_id` BIGINT UNSIGNED NOT NULL COMMENT '芋道租户 ID',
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

CREATE TABLE IF NOT EXISTS org_service_hour (
    `id` BIGINT UNSIGNED NOT NULL AUTO_INCREMENT COMMENT '主键 ID',
    `tenant_id` BIGINT UNSIGNED NOT NULL COMMENT '芋道租户 ID',
    `store_id` BIGINT UNSIGNED NOT NULL COMMENT '门店 ID',
    `service_type` TINYINT UNSIGNED NOT NULL COMMENT '时段类型，1营业 2取车 3还车 4配送',
    `weekday_no` TINYINT UNSIGNED NOT NULL COMMENT '周一至周日对应 1 至 7',
    `start_minute` SMALLINT UNSIGNED NOT NULL COMMENT '本地时间起始分钟',
    `end_minute` SMALLINT UNSIGNED NOT NULL COMMENT '本地时间结束分钟，允许 1440',
    `is_deleted` TINYINT UNSIGNED NOT NULL DEFAULT 0 COMMENT '是否逻辑删除',
    `gmt_create` DATETIME(3) NOT NULL DEFAULT CURRENT_TIMESTAMP(3) COMMENT '创建时间 UTC',
    `gmt_modified` DATETIME(3) NOT NULL DEFAULT CURRENT_TIMESTAMP(3) ON UPDATE CURRENT_TIMESTAMP(3) COMMENT '修改时间 UTC',
    PRIMARY KEY (`id`),
    UNIQUE KEY uk_tenant_store_service_slot (tenant_id, store_id, service_type, weekday_no, start_minute),
    CONSTRAINT ck_org_service_hour_flags CHECK (`is_deleted` IN (0, 1)),
    CONSTRAINT ck_org_service_hour_minute CHECK (weekday_no BETWEEN 1 AND 7 AND start_minute < end_minute AND end_minute <= 1440)
) ENGINE = InnoDB DEFAULT CHARACTER SET = utf8mb4 COLLATE = utf8mb4_0900_ai_ci
  COMMENT = '标准营业和可服务时段，跨午夜拆成两段';

CREATE TABLE IF NOT EXISTS org_delivery_rule (
    `id` BIGINT UNSIGNED NOT NULL AUTO_INCREMENT COMMENT '主键 ID',
    `tenant_id` BIGINT UNSIGNED NOT NULL COMMENT '芋道租户 ID',
    `store_id` BIGINT UNSIGNED NOT NULL COMMENT '门店 ID',
    `rule_code` VARCHAR(32) CHARACTER SET ascii COLLATE ascii_bin NOT NULL COMMENT '规则编码',
    `service_type` TINYINT UNSIGNED NOT NULL COMMENT '1送车 2取车 3送取通用',
    `min_distance_meter` INT UNSIGNED NOT NULL DEFAULT 0 COMMENT '里程下限，含',
    `max_distance_meter` INT UNSIGNED NULL COMMENT '里程上限，不含',
    `fee_cent` BIGINT UNSIGNED NOT NULL DEFAULT 0 COMMENT '该档配送费',
    `free_order_amount_cent` BIGINT UNSIGNED NULL COMMENT '免配送费的订单金额门槛',
    `area_geometry` JSON NULL COMMENT '服务区域多边形和坐标系',
    `priority` SMALLINT UNSIGNED NOT NULL DEFAULT 0 COMMENT '规则匹配优先级',
    `is_enabled` TINYINT UNSIGNED NOT NULL DEFAULT 1 COMMENT '是否启用',
    `is_deleted` TINYINT UNSIGNED NOT NULL DEFAULT 0 COMMENT '是否逻辑删除',
    `gmt_create` DATETIME(3) NOT NULL DEFAULT CURRENT_TIMESTAMP(3) COMMENT '创建时间 UTC',
    `gmt_modified` DATETIME(3) NOT NULL DEFAULT CURRENT_TIMESTAMP(3) ON UPDATE CURRENT_TIMESTAMP(3) COMMENT '修改时间 UTC',
    PRIMARY KEY (`id`),
    UNIQUE KEY uk_tenant_store_rule_code (tenant_id, store_id, rule_code(32)),
    KEY idx_tenant_store_service_type (tenant_id, store_id, is_deleted, is_enabled, service_type, priority),
    CONSTRAINT ck_org_delivery_rule_flags CHECK (`is_deleted` IN (0, 1) AND `is_enabled` IN (0, 1)),
    CONSTRAINT ck_org_delivery_rule_distance CHECK (max_distance_meter > min_distance_meter)
) ENGINE = InnoDB DEFAULT CHARACTER SET = utf8mb4 COLLATE = utf8mb4_0900_ai_ci
  COMMENT = '门店配送区域、距离分档及费用';

CREATE TABLE IF NOT EXISTS org_data_grant (
    `id` BIGINT UNSIGNED NOT NULL AUTO_INCREMENT COMMENT '主键 ID',
    `tenant_id` BIGINT UNSIGNED NOT NULL COMMENT '芋道租户 ID',
    `staff_role_id` BIGINT UNSIGNED NOT NULL COMMENT '芋道员工角色授权 ID，关联 system_user_role.id',
    `target_type` TINYINT UNSIGNED NOT NULL COMMENT '1门店 2芋道部门及其下属门店',
    `target_id` BIGINT UNSIGNED NOT NULL COMMENT '目标 ID',
    `valid_until` DATETIME(3) NULL COMMENT '授权有效期 UTC',
    `is_deleted` TINYINT UNSIGNED NOT NULL DEFAULT 0 COMMENT '是否逻辑删除',
    `gmt_create` DATETIME(3) NOT NULL DEFAULT CURRENT_TIMESTAMP(3) COMMENT '创建时间 UTC',
    `gmt_modified` DATETIME(3) NOT NULL DEFAULT CURRENT_TIMESTAMP(3) ON UPDATE CURRENT_TIMESTAMP(3) COMMENT '修改时间 UTC',
    PRIMARY KEY (`id`),
    UNIQUE KEY uk_tenant_staff_role_target (tenant_id, staff_role_id, target_type, target_id),
    KEY idx_tenant_target_staff_role (tenant_id, target_type, target_id, is_deleted, staff_role_id),
    CONSTRAINT ck_org_data_grant_flags CHECK (`is_deleted` IN (0, 1))
) ENGINE = InnoDB DEFAULT CHARACTER SET = utf8mb4 COLLATE = utf8mb4_0900_ai_ci
  COMMENT = '按角色授予员工访问组织或门店的范围';

CREATE TABLE IF NOT EXISTS org_staff_shift (
    `id` BIGINT UNSIGNED NOT NULL AUTO_INCREMENT COMMENT '主键 ID',
    `tenant_id` BIGINT UNSIGNED NOT NULL COMMENT '芋道租户 ID',
    `store_id` BIGINT UNSIGNED NOT NULL COMMENT '门店 ID',
    `staff_id` BIGINT UNSIGNED NOT NULL COMMENT '员工 ID',
    `start_at` DATETIME(3) NOT NULL COMMENT '值班开始 UTC',
    `end_at` DATETIME(3) NOT NULL COMMENT '值班结束 UTC',
    `handoff_note` VARCHAR(1000) NULL COMMENT '交接备注',
    `is_deleted` TINYINT UNSIGNED NOT NULL DEFAULT 0 COMMENT '是否逻辑删除',
    `gmt_create` DATETIME(3) NOT NULL DEFAULT CURRENT_TIMESTAMP(3) COMMENT '创建时间 UTC',
    `gmt_modified` DATETIME(3) NOT NULL DEFAULT CURRENT_TIMESTAMP(3) ON UPDATE CURRENT_TIMESTAMP(3) COMMENT '修改时间 UTC',
    PRIMARY KEY (`id`),
    UNIQUE KEY uk_tenant_staff_start_at (tenant_id, staff_id, start_at),
    KEY idx_tenant_store_start_at (tenant_id, store_id, is_deleted, start_at, end_at, staff_id),
    CONSTRAINT ck_org_staff_shift_flags CHECK (`is_deleted` IN (0, 1)),
    CONSTRAINT ck_org_staff_shift_period CHECK (start_at < end_at)
) ENGINE = InnoDB DEFAULT CHARACTER SET = utf8mb4 COLLATE = utf8mb4_0900_ai_ci
  COMMENT = '门店员工排班与交接，二期';

CREATE TABLE IF NOT EXISTS org_audit_log (
    `id` BIGINT UNSIGNED NOT NULL AUTO_INCREMENT COMMENT '主键 ID',
    `tenant_id` BIGINT UNSIGNED NOT NULL COMMENT '芋道租户 ID',
    `store_id` BIGINT UNSIGNED NULL COMMENT '数据归属门店 ID',
    `actor_type` TINYINT UNSIGNED NOT NULL COMMENT '1员工 2客户 3渠道应用 4系统',
    `actor_id` BIGINT UNSIGNED NULL COMMENT '操作人或应用 ID',
    `action_code` VARCHAR(64) CHARACTER SET ascii COLLATE ascii_bin NOT NULL COMMENT '动作编码',
    `entity_type` VARCHAR(32) CHARACTER SET ascii COLLATE ascii_bin NOT NULL COMMENT '审计对象类型',
    `entity_id` BIGINT UNSIGNED NULL COMMENT '业务对象 ID',
    `trace_id` CHAR(32) CHARACTER SET ascii COLLATE ascii_bin NOT NULL COMMENT '调用链 ID',
    `ip_address` VARBINARY(16) NULL COMMENT 'IPv4 或 IPv6 二进制地址',
    `is_success` TINYINT UNSIGNED NOT NULL COMMENT '操作是否成功',
    `before_snapshot` JSON NULL COMMENT '脱敏后的变更前快照',
    `after_snapshot` JSON NULL COMMENT '脱敏后的变更后快照',
    `reason` VARCHAR(500) NULL COMMENT '操作原因或结果',
    `is_deleted` TINYINT UNSIGNED NOT NULL DEFAULT 0 COMMENT '是否逻辑删除',
    `gmt_create` DATETIME(3) NOT NULL DEFAULT CURRENT_TIMESTAMP(3) COMMENT '创建时间 UTC',
    `gmt_modified` DATETIME(3) NOT NULL DEFAULT CURRENT_TIMESTAMP(3) COMMENT '修改时间 UTC',
    PRIMARY KEY (`id`),
    KEY idx_tenant_actor_create (tenant_id, actor_type, actor_id, gmt_create, id),
    KEY idx_tenant_entity_create (tenant_id, entity_type(32), entity_id, gmt_create, id),
    KEY idx_tenant_store_create (tenant_id, store_id, gmt_create, id),
    KEY idx_tenant_trace_id (tenant_id, trace_id),
    KEY idx_gmt_create (gmt_create, id),
    CONSTRAINT ck_org_audit_log_flags CHECK (`is_deleted` = 0 AND `is_success` IN (0, 1))
) ENGINE = InnoDB DEFAULT CHARACTER SET = utf8mb4 COLLATE = utf8mb4_0900_ai_ci
  COMMENT = '操作审计与敏感数据访问记录，仅追加';

-- M2 客户与身份
CREATE TABLE IF NOT EXISTS cust_customer (
    `id` BIGINT UNSIGNED NOT NULL AUTO_INCREMENT COMMENT '主键 ID',
    `tenant_id` BIGINT UNSIGNED NOT NULL COMMENT '芋道租户 ID',
    `home_store_id` BIGINT UNSIGNED NOT NULL COMMENT '归属门店 ID',
    `customer_no` VARCHAR(32) CHARACTER SET ascii COLLATE ascii_bin NOT NULL COMMENT '客户编号',
    `display_name` VARCHAR(80) NULL COMMENT '客户显示名',
    `customer_type` TINYINT UNSIGNED NOT NULL DEFAULT 1 COMMENT '客户类型，1个人 2企业联系人',
    `merged_customer_id` BIGINT UNSIGNED NULL COMMENT '合并目标客户 ID',
    `birthday_cipher` VARBINARY(96) NULL COMMENT '客户自愿提供的生日密文',
    `status` TINYINT UNSIGNED NOT NULL DEFAULT 1 COMMENT '档案状态，1正常 2停用 3已合并 4已注销',
    `is_deleted` TINYINT UNSIGNED NOT NULL DEFAULT 0 COMMENT '是否逻辑删除',
    `gmt_create` DATETIME(3) NOT NULL DEFAULT CURRENT_TIMESTAMP(3) COMMENT '创建时间 UTC',
    `gmt_modified` DATETIME(3) NOT NULL DEFAULT CURRENT_TIMESTAMP(3) ON UPDATE CURRENT_TIMESTAMP(3) COMMENT '修改时间 UTC',
    `member_user_id` BIGINT NULL COMMENT '原生会员 member_user.id',
    UNIQUE KEY uk_tenant_member_user_id (tenant_id, member_user_id),
    PRIMARY KEY (`id`),
    UNIQUE KEY uk_tenant_customer_no (tenant_id, customer_no(32)),
    KEY idx_tenant_store_status (tenant_id, home_store_id, is_deleted, status, id),
    CONSTRAINT ck_cust_customer_flags CHECK (`is_deleted` IN (0, 1)),
    CONSTRAINT ck_cust_customer_merge CHECK (status <> 3 OR NOT ISNULL(merged_customer_id))
) ENGINE = InnoDB DEFAULT CHARACTER SET = utf8mb4 COLLATE = utf8mb4_0900_ai_ci
  COMMENT = '客户统一档案，手机号与微信主体在身份表中绑定';

CREATE TABLE IF NOT EXISTS cust_phone (
    `id` BIGINT UNSIGNED NOT NULL AUTO_INCREMENT COMMENT '主键 ID',
    `tenant_id` BIGINT UNSIGNED NOT NULL COMMENT '芋道租户 ID',
    `customer_id` BIGINT UNSIGNED NOT NULL COMMENT '客户 ID',
    `mobile_digest` BINARY(32) NOT NULL COMMENT 'E.164 标准化号码的租户 HMAC-SHA256',
    `mobile_cipher` VARBINARY(512) NOT NULL COMMENT '手机号密文',
    `mobile_suffix` CHAR(4) CHARACTER SET ascii COLLATE ascii_bin NOT NULL COMMENT '手机号显示尾号',
    `verified_at` DATETIME(3) NOT NULL COMMENT '号码验证时间 UTC',
    `status` TINYINT UNSIGNED NOT NULL DEFAULT 1 COMMENT '绑定状态，1有效 2解绑',
    `is_deleted` TINYINT UNSIGNED NOT NULL DEFAULT 0 COMMENT '是否逻辑删除',
    `gmt_create` DATETIME(3) NOT NULL DEFAULT CURRENT_TIMESTAMP(3) COMMENT '创建时间 UTC',
    `gmt_modified` DATETIME(3) NOT NULL DEFAULT CURRENT_TIMESTAMP(3) ON UPDATE CURRENT_TIMESTAMP(3) COMMENT '修改时间 UTC',
    PRIMARY KEY (`id`),
    UNIQUE KEY uk_tenant_mobile_digest (tenant_id, mobile_digest),
    KEY idx_tenant_customer_status (tenant_id, customer_id, is_deleted, status, id),
    CONSTRAINT ck_cust_phone_flags CHECK (`is_deleted` IN (0, 1))
) ENGINE = InnoDB DEFAULT CHARACTER SET = utf8mb4 COLLATE = utf8mb4_0900_ai_ci
  COMMENT = '客户手机号唯一归属，支持换绑及多号码并入同一客户';

CREATE TABLE IF NOT EXISTS cust_social_identity (
    `id` BIGINT UNSIGNED NOT NULL AUTO_INCREMENT COMMENT '主键 ID',
    `tenant_id` BIGINT UNSIGNED NOT NULL COMMENT '芋道租户 ID',
    `customer_id` BIGINT UNSIGNED NOT NULL COMMENT '客户 ID',
    `provider_code` VARCHAR(24) CHARACTER SET ascii COLLATE ascii_bin NOT NULL COMMENT '身份平台编码',
    `app_id` VARCHAR(64) CHARACTER SET ascii COLLATE ascii_bin NOT NULL COMMENT '微信应用或公众号标识',
    `subject_digest` BINARY(32) NOT NULL COMMENT 'OpenID 或其他登录主体标识的 SHA-256',
    `subject_cipher` VARBINARY(512) NOT NULL COMMENT '平台登录主体密文',
    `union_digest` BINARY(32) NULL COMMENT '同一开放平台 UnionID 的租户 HMAC',
    `is_deleted` TINYINT UNSIGNED NOT NULL DEFAULT 0 COMMENT '是否逻辑删除',
    `gmt_create` DATETIME(3) NOT NULL DEFAULT CURRENT_TIMESTAMP(3) COMMENT '创建时间 UTC',
    `gmt_modified` DATETIME(3) NOT NULL DEFAULT CURRENT_TIMESTAMP(3) ON UPDATE CURRENT_TIMESTAMP(3) COMMENT '修改时间 UTC',
    PRIMARY KEY (`id`),
    UNIQUE KEY uk_tenant_app_subject (tenant_id, provider_code(24), app_id(64), subject_digest),
    KEY idx_tenant_customer_id (tenant_id, customer_id, is_deleted),
    KEY idx_tenant_union_digest (tenant_id, union_digest, is_deleted),
    CONSTRAINT ck_cust_social_identity_flags CHECK (`is_deleted` IN (0, 1))
) ENGINE = InnoDB DEFAULT CHARACTER SET = utf8mb4 COLLATE = utf8mb4_0900_ai_ci
  COMMENT = '微信小程序、公众号与 H5 外部登录身份';

CREATE TABLE IF NOT EXISTS cust_identity_auth (
    `id` BIGINT UNSIGNED NOT NULL AUTO_INCREMENT COMMENT '主键 ID',
    `tenant_id` BIGINT UNSIGNED NOT NULL COMMENT '芋道租户 ID',
    `customer_id` BIGINT UNSIGNED NOT NULL COMMENT '客户 ID',
    `legal_name_cipher` VARBINARY(512) NOT NULL COMMENT '真实姓名密文',
    `id_no_cipher` VARBINARY(512) NOT NULL COMMENT '身份证号密文',
    `id_no_suffix` CHAR(4) CHARACTER SET ascii COLLATE ascii_bin NOT NULL COMMENT '证件显示尾号',
    `front_file_id` BIGINT UNSIGNED NULL COMMENT '证件正面私有文件 ID',
    `back_file_id` BIGINT UNSIGNED NULL COMMENT '证件背面私有文件 ID',
    `provider_account_id` BIGINT UNSIGNED NULL COMMENT '认证服务账号 ID',
    `provider_ref` VARCHAR(128) CHARACTER SET ascii COLLATE ascii_bin NULL COMMENT '三方核验编号',
    `verify_status` TINYINT UNSIGNED NOT NULL DEFAULT 1 COMMENT '核验状态，1待核验 2通过 3拒绝 4失效',
    `reviewer_staff_id` BIGINT UNSIGNED NULL COMMENT '人工复核人',
    `review_note` VARCHAR(300) NULL COMMENT '脱敏核验结果或人工复核原因',
    `verified_at` DATETIME(3) NULL COMMENT '核验完成时间 UTC',
    `valid_until` DATE NULL COMMENT '证件有效截止日，长期有效可为空',
    `is_deleted` TINYINT UNSIGNED NOT NULL DEFAULT 0 COMMENT '是否逻辑删除',
    `gmt_create` DATETIME(3) NOT NULL DEFAULT CURRENT_TIMESTAMP(3) COMMENT '创建时间 UTC',
    `gmt_modified` DATETIME(3) NOT NULL DEFAULT CURRENT_TIMESTAMP(3) ON UPDATE CURRENT_TIMESTAMP(3) COMMENT '修改时间 UTC',
    PRIMARY KEY (`id`),
    KEY idx_tenant_customer_verify_create (tenant_id, customer_id, is_deleted, verify_status, gmt_create DESC, id DESC),
    CONSTRAINT ck_cust_identity_auth_flags CHECK (`is_deleted` IN (0, 1))
) ENGINE = InnoDB DEFAULT CHARACTER SET = utf8mb4 COLLATE = utf8mb4_0900_ai_ci
  COMMENT = '实名认证、OCR 与人工复核记录';

CREATE TABLE IF NOT EXISTS cust_driver_license (
    `id` BIGINT UNSIGNED NOT NULL AUTO_INCREMENT COMMENT '主键 ID',
    `tenant_id` BIGINT UNSIGNED NOT NULL COMMENT '芋道租户 ID',
    `customer_id` BIGINT UNSIGNED NOT NULL COMMENT '客户 ID',
    `license_no_cipher` VARBINARY(512) NOT NULL COMMENT '驾驶证号密文',
    `holder_name_cipher` VARBINARY(512) NOT NULL COMMENT '证件姓名密文',
    `license_class` VARCHAR(12) CHARACTER SET ascii COLLATE ascii_bin NOT NULL COMMENT '准驾车型编码',
    `start_date` DATE NOT NULL COMMENT '有效起始日',
    `expire_date` DATE NOT NULL COMMENT '有效截止日',
    `front_file_id` BIGINT UNSIGNED NULL COMMENT '驾驶证正页私有文件 ID',
    `appendix_file_id` BIGINT UNSIGNED NULL COMMENT '驾驶证副页私有文件 ID',
    `provider_account_id` BIGINT UNSIGNED NULL COMMENT '核验服务账号 ID',
    `provider_ref` VARCHAR(128) CHARACTER SET ascii COLLATE ascii_bin NULL COMMENT '三方核验编号',
    `verify_status` TINYINT UNSIGNED NOT NULL DEFAULT 1 COMMENT '核验状态，1待核验 2通过 3拒绝 4失效',
    `verified_at` DATETIME(3) NULL COMMENT '核验完成时间 UTC',
    `reviewer_staff_id` BIGINT UNSIGNED NULL COMMENT '人工复核人',
    `review_note` VARCHAR(300) NULL COMMENT '脱敏核验结果或人工复核原因',
    `is_deleted` TINYINT UNSIGNED NOT NULL DEFAULT 0 COMMENT '是否逻辑删除',
    `gmt_create` DATETIME(3) NOT NULL DEFAULT CURRENT_TIMESTAMP(3) COMMENT '创建时间 UTC',
    `gmt_modified` DATETIME(3) NOT NULL DEFAULT CURRENT_TIMESTAMP(3) ON UPDATE CURRENT_TIMESTAMP(3) COMMENT '修改时间 UTC',
    PRIMARY KEY (`id`),
    KEY idx_tenant_customer_verify_expire (tenant_id, customer_id, is_deleted, verify_status, expire_date DESC, id DESC, license_class(12)),
    KEY idx_tenant_verify_expire (tenant_id, is_deleted, verify_status, expire_date, id),
    CONSTRAINT ck_cust_driver_license_flags CHECK (`is_deleted` IN (0, 1)),
    CONSTRAINT ck_cust_driver_license_period CHECK (start_date <= expire_date)
) ENGINE = InnoDB DEFAULT CHARACTER SET = utf8mb4 COLLATE = utf8mb4_0900_ai_ci
  COMMENT = '驾驶证核验与证件有效期记录';

CREATE TABLE IF NOT EXISTS cust_credit_eval (
    `id` BIGINT UNSIGNED NOT NULL AUTO_INCREMENT COMMENT '主键 ID',
    `tenant_id` BIGINT UNSIGNED NOT NULL COMMENT '芋道租户 ID',
    `customer_id` BIGINT UNSIGNED NOT NULL COMMENT '客户 ID',
    `order_id` BIGINT UNSIGNED NULL COMMENT '关联订单 ID，试算阶段可为空',
    `provider_account_id` BIGINT UNSIGNED NULL COMMENT '信用服务账号 ID',
    `eval_no` VARCHAR(40) CHARACTER SET ascii COLLATE ascii_bin NOT NULL COMMENT '平台评估请求编号',
    `provider_ref` VARCHAR(128) CHARACTER SET ascii COLLATE ascii_bin NULL COMMENT '外部服务订单号',
    `credit_score` SMALLINT UNSIGNED NULL COMMENT '信用评分',
    `free_limit_cent` BIGINT UNSIGNED NOT NULL DEFAULT 0 COMMENT '免押额度',
    `result_status` TINYINT UNSIGNED NOT NULL COMMENT '评估结果，1待评估 2通过 3未通过 4异常',
    `decision_snapshot` JSON NOT NULL COMMENT '阈值、规则版本与履约评估结论',
    `valid_until` DATETIME(3) NULL COMMENT '评估结论过期时间 UTC',
    `is_deleted` TINYINT UNSIGNED NOT NULL DEFAULT 0 COMMENT '是否逻辑删除',
    `gmt_create` DATETIME(3) NOT NULL DEFAULT CURRENT_TIMESTAMP(3) COMMENT '创建时间 UTC',
    `gmt_modified` DATETIME(3) NOT NULL DEFAULT CURRENT_TIMESTAMP(3) ON UPDATE CURRENT_TIMESTAMP(3) COMMENT '修改时间 UTC',
    PRIMARY KEY (`id`),
    UNIQUE KEY uk_tenant_eval_no (tenant_id, eval_no(40)),
    KEY idx_tenant_order_create (tenant_id, order_id, is_deleted, gmt_create DESC, id DESC),
    KEY idx_tenant_customer_create (tenant_id, customer_id, is_deleted, gmt_create DESC, id DESC),
    CONSTRAINT ck_cust_credit_eval_flags CHECK (`is_deleted` IN (0, 1))
) ENGINE = InnoDB DEFAULT CHARACTER SET = utf8mb4 COLLATE = utf8mb4_0900_ai_ci
  COMMENT = '订单或下单前信用免押评估快照';

CREATE TABLE IF NOT EXISTS cust_blacklist (
    `id` BIGINT UNSIGNED NOT NULL AUTO_INCREMENT COMMENT '主键 ID',
    `tenant_id` BIGINT UNSIGNED NOT NULL COMMENT '芋道租户 ID',
    `customer_id` BIGINT UNSIGNED NOT NULL COMMENT '客户 ID',
    `reason_code` VARCHAR(32) CHARACTER SET ascii COLLATE ascii_bin NOT NULL COMMENT '限制原因编码',
    `source_type` VARCHAR(32) CHARACTER SET ascii COLLATE ascii_bin NOT NULL COMMENT '订单、违章、人工等来源类型',
    `source_id` BIGINT UNSIGNED NULL COMMENT '来源记录 ID',
    `effective_at` DATETIME(3) NOT NULL COMMENT '限制开始 UTC',
    `expire_at` DATETIME(3) NULL COMMENT '限制结束 UTC',
    `lifted_at` DATETIME(3) NULL COMMENT '限制解除时间 UTC',
    `staff_id` BIGINT UNSIGNED NULL COMMENT '登记员工 ID',
    `reason` VARCHAR(500) NULL COMMENT '内部风控理由',
    `is_active` TINYINT UNSIGNED NOT NULL DEFAULT 1 COMMENT '限制是否有效',
    `is_deleted` TINYINT UNSIGNED NOT NULL DEFAULT 0 COMMENT '是否逻辑删除',
    `gmt_create` DATETIME(3) NOT NULL DEFAULT CURRENT_TIMESTAMP(3) COMMENT '创建时间 UTC',
    `gmt_modified` DATETIME(3) NOT NULL DEFAULT CURRENT_TIMESTAMP(3) ON UPDATE CURRENT_TIMESTAMP(3) COMMENT '修改时间 UTC',
    PRIMARY KEY (`id`),
    KEY idx_tenant_customer_active (tenant_id, customer_id, is_deleted, is_active, effective_at, expire_at, id),
    CONSTRAINT ck_cust_blacklist_flags CHECK (`is_deleted` IN (0, 1) AND `is_active` IN (0, 1)),
    CONSTRAINT ck_cust_blacklist_period CHECK (expire_at > effective_at)
) ENGINE = InnoDB DEFAULT CHARACTER SET = utf8mb4 COLLATE = utf8mb4_0900_ai_ci
  COMMENT = '客户风控限制及解除记录';

CREATE TABLE IF NOT EXISTS cust_privacy_request (
    `id` BIGINT UNSIGNED NOT NULL AUTO_INCREMENT COMMENT '主键 ID',
    `tenant_id` BIGINT UNSIGNED NOT NULL COMMENT '芋道租户 ID',
    `customer_id` BIGINT UNSIGNED NOT NULL COMMENT '客户 ID',
    `request_type` TINYINT UNSIGNED NOT NULL COMMENT '1授权同意 2撤回授权 3注销 4删除',
    `agreement_version_id` BIGINT UNSIGNED NULL COMMENT '对应的隐私政策版本 ID',
    `policy_version` VARCHAR(40) CHARACTER SET ascii COLLATE ascii_bin NULL COMMENT '适用隐私政策版本',
    `purpose_code` VARCHAR(40) CHARACTER SET ascii COLLATE ascii_bin NULL COMMENT '信息处理用途编码',
    `status` TINYINT UNSIGNED NOT NULL DEFAULT 1 COMMENT '请求状态，1待处理 2完成 3拒绝',
    `evidence_file_id` BIGINT UNSIGNED NULL COMMENT '请求凭证或处理证明',
    `closed_at` DATETIME(3) NULL COMMENT '处理完成 UTC',
    `is_deleted` TINYINT UNSIGNED NOT NULL DEFAULT 0 COMMENT '是否逻辑删除',
    `gmt_create` DATETIME(3) NOT NULL DEFAULT CURRENT_TIMESTAMP(3) COMMENT '创建时间 UTC',
    `gmt_modified` DATETIME(3) NOT NULL DEFAULT CURRENT_TIMESTAMP(3) ON UPDATE CURRENT_TIMESTAMP(3) COMMENT '修改时间 UTC',
    PRIMARY KEY (`id`),
    KEY idx_tenant_customer_create (tenant_id, customer_id, is_deleted, gmt_create, id),
    KEY idx_tenant_agreement_version (tenant_id, agreement_version_id, is_deleted, id),
    KEY idx_tenant_status_create (tenant_id, is_deleted, status, gmt_create, id),
    CONSTRAINT ck_cust_privacy_request_flags CHECK (`is_deleted` IN (0, 1))
) ENGINE = InnoDB DEFAULT CHARACTER SET = utf8mb4 COLLATE = utf8mb4_0900_ai_ci
  COMMENT = '客户同意记录、注销及个人信息删除请求';

CREATE TABLE IF NOT EXISTS cust_enterprise_agreement (
    `id` BIGINT UNSIGNED NOT NULL AUTO_INCREMENT COMMENT '主键 ID',
    `tenant_id` BIGINT UNSIGNED NOT NULL COMMENT '芋道租户 ID',
    `customer_id` BIGINT UNSIGNED NOT NULL COMMENT '企业租车主体客户 ID',
    `agreement_no` VARCHAR(40) CHARACTER SET ascii COLLATE ascii_bin NOT NULL COMMENT '协议编号',
    `legal_entity_name` VARCHAR(160) NOT NULL COMMENT '企业主体名称',
    `credit_limit_cent` BIGINT UNSIGNED NOT NULL COMMENT '授信金额',
    `payment_term_days` SMALLINT UNSIGNED NOT NULL COMMENT '账期天数',
    `effective_at` DATETIME(3) NOT NULL COMMENT '协议生效时间 UTC',
    `expire_at` DATETIME(3) NOT NULL COMMENT '协议到期时间 UTC',
    `file_id` BIGINT UNSIGNED NULL COMMENT '协议文件 ID',
    `status` TINYINT UNSIGNED NOT NULL DEFAULT 1 COMMENT '协议状态，1待生效 2生效 3终止',
    `is_deleted` TINYINT UNSIGNED NOT NULL DEFAULT 0 COMMENT '是否逻辑删除',
    `gmt_create` DATETIME(3) NOT NULL DEFAULT CURRENT_TIMESTAMP(3) COMMENT '创建时间 UTC',
    `gmt_modified` DATETIME(3) NOT NULL DEFAULT CURRENT_TIMESTAMP(3) ON UPDATE CURRENT_TIMESTAMP(3) COMMENT '修改时间 UTC',
    PRIMARY KEY (`id`),
    UNIQUE KEY uk_tenant_agreement_no (tenant_id, agreement_no(40)),
    KEY idx_tenant_customer_effective_at (tenant_id, customer_id, is_deleted, effective_at, id),
    CONSTRAINT ck_cust_enterprise_agreement_flags CHECK (`is_deleted` IN (0, 1)),
    CONSTRAINT ck_cust_enterprise_agreement_period CHECK (effective_at < expire_at)
) ENGINE = InnoDB DEFAULT CHARACTER SET = utf8mb4 COLLATE = utf8mb4_0900_ai_ci
  COMMENT = '企业租赁授信及月结协议，二期';

CREATE TABLE IF NOT EXISTS cust_enterprise_bill (
    `id` BIGINT UNSIGNED NOT NULL AUTO_INCREMENT COMMENT '主键 ID',
    `tenant_id` BIGINT UNSIGNED NOT NULL COMMENT '芋道租户 ID',
    `agreement_id` BIGINT UNSIGNED NOT NULL COMMENT '月结协议 ID',
    `bill_no` VARCHAR(40) CHARACTER SET ascii COLLATE ascii_bin NOT NULL COMMENT '账单编号',
    `period_start_date` DATE NOT NULL COMMENT '账期起始日，含',
    `period_end_date` DATE NOT NULL COMMENT '账期结束日，不含',
    `amount_cent` BIGINT UNSIGNED NOT NULL COMMENT '账单金额',
    `due_at` DATETIME(3) NOT NULL COMMENT '应付款截止 UTC',
    `file_id` BIGINT UNSIGNED NULL COMMENT '月结账单文件 ID',
    `status` TINYINT UNSIGNED NOT NULL DEFAULT 1 COMMENT '账单状态，1待确认 2待收款 3已结清 4作废',
    `is_deleted` TINYINT UNSIGNED NOT NULL DEFAULT 0 COMMENT '是否逻辑删除',
    `gmt_create` DATETIME(3) NOT NULL DEFAULT CURRENT_TIMESTAMP(3) COMMENT '创建时间 UTC',
    `gmt_modified` DATETIME(3) NOT NULL DEFAULT CURRENT_TIMESTAMP(3) ON UPDATE CURRENT_TIMESTAMP(3) COMMENT '修改时间 UTC',
    PRIMARY KEY (`id`),
    UNIQUE KEY uk_tenant_bill_no (tenant_id, bill_no(40)),
    UNIQUE KEY uk_tenant_agreement_period (tenant_id, agreement_id, period_start_date, period_end_date),
    CONSTRAINT ck_cust_enterprise_bill_flags CHECK (`is_deleted` IN (0, 1)),
    CONSTRAINT ck_cust_enterprise_bill_period CHECK (period_start_date < period_end_date)
) ENGINE = InnoDB DEFAULT CHARACTER SET = utf8mb4 COLLATE = utf8mb4_0900_ai_ci
  COMMENT = '企业客户月结账单及对账结果，二期';

-- M3 车辆与物联
CREATE TABLE IF NOT EXISTS fleet_model_group (
    `id` BIGINT UNSIGNED NOT NULL AUTO_INCREMENT COMMENT '主键 ID',
    `tenant_id` BIGINT UNSIGNED NOT NULL COMMENT '芋道租户 ID',
    `group_code` VARCHAR(32) CHARACTER SET ascii COLLATE ascii_bin NOT NULL COMMENT '分组编码',
    `group_name` VARCHAR(80) NOT NULL COMMENT '分组名称',
    `sort_no` SMALLINT UNSIGNED NOT NULL DEFAULT 0 COMMENT '展示排序',
    `is_enabled` TINYINT UNSIGNED NOT NULL DEFAULT 1 COMMENT '是否启用',
    `is_deleted` TINYINT UNSIGNED NOT NULL DEFAULT 0 COMMENT '是否逻辑删除',
    `gmt_create` DATETIME(3) NOT NULL DEFAULT CURRENT_TIMESTAMP(3) COMMENT '创建时间 UTC',
    `gmt_modified` DATETIME(3) NOT NULL DEFAULT CURRENT_TIMESTAMP(3) ON UPDATE CURRENT_TIMESTAMP(3) COMMENT '修改时间 UTC',
    PRIMARY KEY (`id`),
    UNIQUE KEY uk_tenant_group_code (tenant_id, group_code(32)),
    CONSTRAINT ck_fleet_model_group_flags CHECK (`is_deleted` IN (0, 1) AND `is_enabled` IN (0, 1))
) ENGINE = InnoDB DEFAULT CHARACTER SET = utf8mb4 COLLATE = utf8mb4_0900_ai_ci
  COMMENT = '车型分组及端侧展示顺序';

CREATE TABLE IF NOT EXISTS fleet_car_model (
    `id` BIGINT UNSIGNED NOT NULL AUTO_INCREMENT COMMENT '主键 ID',
    `tenant_id` BIGINT UNSIGNED NOT NULL COMMENT '芋道租户 ID',
    `group_id` BIGINT UNSIGNED NULL COMMENT '车型分组 ID',
    `model_code` VARCHAR(40) CHARACTER SET ascii COLLATE ascii_bin NOT NULL COMMENT '车型编码',
    `brand_name` VARCHAR(80) NOT NULL COMMENT '品牌',
    `series_name` VARCHAR(80) NOT NULL COMMENT '车系',
    `model_name` VARCHAR(120) NOT NULL COMMENT '车型名称',
    `seat_count` TINYINT UNSIGNED NOT NULL COMMENT '座位数',
    `gearbox_type` TINYINT UNSIGNED NOT NULL COMMENT '1手动 2自动',
    `energy_type` TINYINT UNSIGNED NOT NULL COMMENT '1燃油 2纯电 3混合动力',
    `license_class` VARCHAR(12) CHARACTER SET ascii COLLATE ascii_bin NOT NULL COMMENT '最低准驾资质类别编码',
    `cover_file_id` BIGINT UNSIGNED NULL COMMENT '列表封面文件 ID',
    `specification` JSON NULL COMMENT '车型与保障服务展示参数',
    `source_account_id` BIGINT UNSIGNED NULL COMMENT '外部车型源账号 ID',
    `source_ref_digest` BINARY(32) NULL COMMENT '车型源标识指纹',
    `last_synced_at` DATETIME(3) NULL COMMENT '末次同步 UTC',
    `sort_no` SMALLINT UNSIGNED NOT NULL DEFAULT 0 COMMENT '展示排序',
    `status` TINYINT UNSIGNED NOT NULL DEFAULT 1 COMMENT '展示状态，1下架 2上架',
    `is_deleted` TINYINT UNSIGNED NOT NULL DEFAULT 0 COMMENT '是否逻辑删除',
    `gmt_create` DATETIME(3) NOT NULL DEFAULT CURRENT_TIMESTAMP(3) COMMENT '创建时间 UTC',
    `gmt_modified` DATETIME(3) NOT NULL DEFAULT CURRENT_TIMESTAMP(3) ON UPDATE CURRENT_TIMESTAMP(3) COMMENT '修改时间 UTC',
    `spu_id` BIGINT NULL COMMENT '原生车型商品 product_spu.id',
    UNIQUE KEY uk_tenant_spu_id (tenant_id, spu_id),
    PRIMARY KEY (`id`),
    UNIQUE KEY uk_tenant_model_code (tenant_id, model_code(40)),
    UNIQUE KEY uk_tenant_source_model (tenant_id, source_account_id, source_ref_digest),
    KEY idx_tenant_group_status (tenant_id, group_id, is_deleted, status, sort_no, id),
    CONSTRAINT ck_fleet_car_model_flags CHECK (`is_deleted` IN (0, 1)),
    CONSTRAINT ck_fleet_car_model_seat CHECK (seat_count > 0)
) ENGINE = InnoDB DEFAULT CHARACTER SET = utf8mb4 COLLATE = utf8mb4_0900_ai_ci
  COMMENT = '车型库、展示参数及外部车型同步';

CREATE TABLE IF NOT EXISTS fleet_model_media (
    `id` BIGINT UNSIGNED NOT NULL AUTO_INCREMENT COMMENT '主键 ID',
    `tenant_id` BIGINT UNSIGNED NOT NULL COMMENT '芋道租户 ID',
    `model_id` BIGINT UNSIGNED NOT NULL COMMENT '车型 ID',
    `file_id` BIGINT UNSIGNED NOT NULL COMMENT '素材文件 ID',
    `media_type` TINYINT UNSIGNED NOT NULL COMMENT '1实景图 2全景图 3视频',
    `sort_no` SMALLINT UNSIGNED NOT NULL DEFAULT 0 COMMENT '展示排序',
    `hotspot_config` JSON NULL COMMENT '全景热点配置',
    `is_deleted` TINYINT UNSIGNED NOT NULL DEFAULT 0 COMMENT '是否逻辑删除',
    `gmt_create` DATETIME(3) NOT NULL DEFAULT CURRENT_TIMESTAMP(3) COMMENT '创建时间 UTC',
    `gmt_modified` DATETIME(3) NOT NULL DEFAULT CURRENT_TIMESTAMP(3) ON UPDATE CURRENT_TIMESTAMP(3) COMMENT '修改时间 UTC',
    PRIMARY KEY (`id`),
    UNIQUE KEY uk_tenant_model_file (tenant_id, model_id, file_id),
    KEY idx_tenant_model_media_sort (tenant_id, model_id, is_deleted, media_type, sort_no, id),
    CONSTRAINT ck_fleet_model_media_flags CHECK (`is_deleted` IN (0, 1))
) ENGINE = InnoDB DEFAULT CHARACTER SET = utf8mb4 COLLATE = utf8mb4_0900_ai_ci
  COMMENT = '车型图片、360 全景和热点素材';

CREATE TABLE IF NOT EXISTS fleet_vehicle (
    `id` BIGINT UNSIGNED NOT NULL AUTO_INCREMENT COMMENT '主键 ID',
    `tenant_id` BIGINT UNSIGNED NOT NULL COMMENT '芋道租户 ID',
    `store_id` BIGINT UNSIGNED NOT NULL COMMENT '当前归属门店 ID',
    `model_id` BIGINT UNSIGNED NOT NULL COMMENT '车型 ID',
    `vehicle_code` VARCHAR(40) CHARACTER SET ascii COLLATE ascii_bin NOT NULL COMMENT '车辆码编码',
    `plate_no` VARCHAR(12) NOT NULL COMMENT '标准化车牌号',
    `vin` CHAR(17) CHARACTER SET ascii COLLATE ascii_bin NOT NULL COMMENT '车架号',
    `status` TINYINT UNSIGNED NOT NULL DEFAULT 1 COMMENT '车辆状态，1可用 2租赁中 3整备 4维修 5停用 6报废',
    `mileage_km` DECIMAL(12,3) UNSIGNED NOT NULL DEFAULT 0 COMMENT '车辆累计里程，千米',
    `purchase_date` DATE NULL COMMENT '购置日期',
    `purchase_cost_cent` BIGINT UNSIGNED NULL COMMENT '车辆购置成本',
    `is_rentable` TINYINT UNSIGNED NOT NULL DEFAULT 0 COMMENT '是否具备上线出租条件',
    `is_deleted` TINYINT UNSIGNED NOT NULL DEFAULT 0 COMMENT '是否逻辑删除',
    `gmt_create` DATETIME(3) NOT NULL DEFAULT CURRENT_TIMESTAMP(3) COMMENT '创建时间 UTC',
    `gmt_modified` DATETIME(3) NOT NULL DEFAULT CURRENT_TIMESTAMP(3) ON UPDATE CURRENT_TIMESTAMP(3) COMMENT '修改时间 UTC',
    PRIMARY KEY (`id`),
    UNIQUE KEY uk_tenant_vehicle_code (tenant_id, vehicle_code(40)),
    UNIQUE KEY uk_tenant_plate_no (tenant_id, plate_no(12)),
    UNIQUE KEY uk_tenant_vin (tenant_id, vin),
    KEY idx_tenant_store_model_rentable (tenant_id, store_id, is_deleted, model_id, is_rentable, status, id),
    KEY idx_tenant_store_status (tenant_id, store_id, is_deleted, status, id, model_id),
    KEY idx_tenant_model_id (tenant_id, model_id, is_deleted, id),
    CONSTRAINT ck_fleet_vehicle_flags CHECK (`is_deleted` IN (0, 1) AND `is_rentable` IN (0, 1)),
    CONSTRAINT ck_fleet_vehicle_status CHECK (status BETWEEN 1 AND 6)
) ENGINE = InnoDB DEFAULT CHARACTER SET = utf8mb4 COLLATE = utf8mb4_0900_ai_ci
  COMMENT = '车辆资产主表及当前运行状态';

CREATE TABLE IF NOT EXISTS fleet_vehicle_doc (
    `id` BIGINT UNSIGNED NOT NULL AUTO_INCREMENT COMMENT '主键 ID',
    `tenant_id` BIGINT UNSIGNED NOT NULL COMMENT '芋道租户 ID',
    `vehicle_id` BIGINT UNSIGNED NOT NULL COMMENT '车辆 ID',
    `doc_type` TINYINT UNSIGNED NOT NULL COMMENT '1行驶证 2保险 3年检 4营运证',
    `doc_no` VARCHAR(80) NULL COMMENT '证照编号',
    `file_id` BIGINT UNSIGNED NULL COMMENT '证照文件 ID',
    `issued_date` DATE NULL COMMENT '签发日期',
    `expire_date` DATE NULL COMMENT '到期日期',
    `status` TINYINT UNSIGNED NOT NULL DEFAULT 1 COMMENT '证照状态，1有效 2失效',
    `is_deleted` TINYINT UNSIGNED NOT NULL DEFAULT 0 COMMENT '是否逻辑删除',
    `gmt_create` DATETIME(3) NOT NULL DEFAULT CURRENT_TIMESTAMP(3) COMMENT '创建时间 UTC',
    `gmt_modified` DATETIME(3) NOT NULL DEFAULT CURRENT_TIMESTAMP(3) ON UPDATE CURRENT_TIMESTAMP(3) COMMENT '修改时间 UTC',
    PRIMARY KEY (`id`),
    KEY idx_tenant_vehicle_doc_type (tenant_id, vehicle_id, is_deleted, doc_type, status, expire_date, id),
    KEY idx_tenant_status_expire_date (tenant_id, is_deleted, status, expire_date, id, vehicle_id, doc_type),
    CONSTRAINT ck_fleet_vehicle_doc_flags CHECK (`is_deleted` IN (0, 1)),
    CONSTRAINT ck_fleet_vehicle_doc_period CHECK (issued_date <= expire_date)
) ENGINE = InnoDB DEFAULT CHARACTER SET = utf8mb4 COLLATE = utf8mb4_0900_ai_ci
  COMMENT = '车辆证照与保险保单';

CREATE TABLE IF NOT EXISTS fleet_device (
    `id` BIGINT UNSIGNED NOT NULL AUTO_INCREMENT COMMENT '主键 ID',
    `tenant_id` BIGINT UNSIGNED NOT NULL COMMENT '芋道租户 ID',
    `provider_account_id` BIGINT UNSIGNED NOT NULL COMMENT '物联供应商接入账号 ID',
    `vehicle_id` BIGINT UNSIGNED NULL COMMENT '当前绑定车辆 ID',
    `serial_no` VARCHAR(96) CHARACTER SET ascii COLLATE ascii_bin NOT NULL COMMENT 'GPS 或 T-BOX 序列号',
    `is_online` TINYINT UNSIGNED NOT NULL DEFAULT 0 COMMENT '设备是否在线',
    `last_heartbeat_at` DATETIME(3) NULL COMMENT '末次心跳 UTC',
    `is_deleted` TINYINT UNSIGNED NOT NULL DEFAULT 0 COMMENT '是否逻辑删除',
    `gmt_create` DATETIME(3) NOT NULL DEFAULT CURRENT_TIMESTAMP(3) COMMENT '创建时间 UTC',
    `gmt_modified` DATETIME(3) NOT NULL DEFAULT CURRENT_TIMESTAMP(3) ON UPDATE CURRENT_TIMESTAMP(3) COMMENT '修改时间 UTC',
    PRIMARY KEY (`id`),
    UNIQUE KEY uk_tenant_provider_serial (tenant_id, provider_account_id, serial_no(96)),
    UNIQUE KEY uk_tenant_vehicle_id (tenant_id, vehicle_id),
    KEY idx_tenant_online_heartbeat (tenant_id, is_deleted, is_online, last_heartbeat_at, id),
    CONSTRAINT ck_fleet_device_flags CHECK (`is_deleted` IN (0, 1) AND `is_online` IN (0, 1))
) ENGINE = InnoDB DEFAULT CHARACTER SET = utf8mb4 COLLATE = utf8mb4_0900_ai_ci
  COMMENT = 'GPS 设备与当前绑定关系，解绑置空';

CREATE TABLE IF NOT EXISTS fleet_device_binding_log (
    `id` BIGINT UNSIGNED NOT NULL AUTO_INCREMENT COMMENT '主键 ID',
    `tenant_id` BIGINT UNSIGNED NOT NULL COMMENT '芋道租户 ID',
    `device_id` BIGINT UNSIGNED NOT NULL COMMENT '设备 ID',
    `vehicle_id` BIGINT UNSIGNED NOT NULL COMMENT '关联车辆 ID',
    `staff_id` BIGINT UNSIGNED NOT NULL COMMENT '操作员工 ID',
    `action_type` TINYINT UNSIGNED NOT NULL COMMENT '1绑定 2解绑',
    `is_deleted` TINYINT UNSIGNED NOT NULL DEFAULT 0 COMMENT '是否逻辑删除',
    `gmt_create` DATETIME(3) NOT NULL DEFAULT CURRENT_TIMESTAMP(3) COMMENT '创建时间 UTC',
    `gmt_modified` DATETIME(3) NOT NULL DEFAULT CURRENT_TIMESTAMP(3) COMMENT '修改时间 UTC',
    PRIMARY KEY (`id`),
    KEY idx_tenant_device_create (tenant_id, device_id, gmt_create, id),
    KEY idx_tenant_vehicle_create (tenant_id, vehicle_id, gmt_create, id),
    CONSTRAINT ck_fleet_device_binding_log_flags CHECK (`is_deleted` = 0)
) ENGINE = InnoDB DEFAULT CHARACTER SET = utf8mb4 COLLATE = utf8mb4_0900_ai_ci
  COMMENT = '设备绑定、解绑历史，仅追加';

CREATE TABLE IF NOT EXISTS fleet_vehicle_location (
    `id` BIGINT UNSIGNED NOT NULL AUTO_INCREMENT COMMENT '主键 ID',
    `tenant_id` BIGINT UNSIGNED NOT NULL COMMENT '芋道租户 ID',
    `vehicle_id` BIGINT UNSIGNED NOT NULL COMMENT '车辆 ID',
    `device_id` BIGINT UNSIGNED NOT NULL COMMENT '当前设备 ID',
    `store_id` BIGINT UNSIGNED NOT NULL COMMENT '展示归属门店 ID',
    `located_at` DATETIME(3) NOT NULL COMMENT '最新定位时间 UTC',
    `display_latitude` DECIMAL(8,6) NOT NULL COMMENT '授权业务所需的截断纬度',
    `display_longitude` DECIMAL(9,6) NOT NULL COMMENT '授权业务所需的截断经度',
    `location_status` TINYINT UNSIGNED NOT NULL DEFAULT 1 COMMENT '定位状态，1正常 2过期 3异常',
    `is_deleted` TINYINT UNSIGNED NOT NULL DEFAULT 0 COMMENT '是否逻辑删除',
    `gmt_create` DATETIME(3) NOT NULL DEFAULT CURRENT_TIMESTAMP(3) COMMENT '创建时间 UTC',
    `gmt_modified` DATETIME(3) NOT NULL DEFAULT CURRENT_TIMESTAMP(3) ON UPDATE CURRENT_TIMESTAMP(3) COMMENT '修改时间 UTC',
    PRIMARY KEY (`id`),
    UNIQUE KEY uk_tenant_vehicle_id (tenant_id, vehicle_id),
    KEY idx_tenant_store_located_at (tenant_id, store_id, is_deleted, located_at, id),
    CONSTRAINT ck_fleet_vehicle_location_flags CHECK (`is_deleted` IN (0, 1)),
    CONSTRAINT ck_fleet_vehicle_location_coordinates CHECK (display_latitude BETWEEN -90 AND 90 AND display_longitude BETWEEN -180 AND 180)
) ENGINE = InnoDB DEFAULT CHARACTER SET = utf8mb4 COLLATE = utf8mb4_0900_ai_ci
  COMMENT = '按车辆维护最新脱敏地图点位';

CREATE TABLE IF NOT EXISTS fleet_track_point (
    `id` BIGINT UNSIGNED NOT NULL AUTO_INCREMENT COMMENT '主键 ID',
    `tenant_id` BIGINT UNSIGNED NOT NULL COMMENT '芋道租户 ID',
    `vehicle_id` BIGINT UNSIGNED NOT NULL COMMENT '采集时归属车辆 ID',
    `device_id` BIGINT UNSIGNED NOT NULL COMMENT '设备 ID',
    `store_id` BIGINT UNSIGNED NOT NULL COMMENT '采集时归属门店 ID',
    `located_at` DATETIME(3) NOT NULL COMMENT '定位采集时间 UTC',
    `sample_no` INT UNSIGNED NOT NULL DEFAULT 0 COMMENT '同一设备同一毫秒的样本序号',
    `payload_cipher` VARBINARY(2048) NOT NULL COMMENT '坐标、速度和方向的加密载荷',
    `is_deleted` TINYINT UNSIGNED NOT NULL DEFAULT 0 COMMENT '是否逻辑删除',
    `gmt_create` DATETIME(3) NOT NULL DEFAULT CURRENT_TIMESTAMP(3) COMMENT '创建时间 UTC',
    `gmt_modified` DATETIME(3) NOT NULL DEFAULT CURRENT_TIMESTAMP(3) ON UPDATE CURRENT_TIMESTAMP(3) COMMENT '修改时间 UTC',
    PRIMARY KEY (`id`),
    UNIQUE KEY uk_tenant_device_located_sample (tenant_id, device_id, located_at, sample_no),
    KEY idx_tenant_vehicle_located_at (tenant_id, vehicle_id, is_deleted, located_at, id),
    KEY idx_located_at (located_at, id),
    CONSTRAINT ck_fleet_track_point_flags CHECK (`is_deleted` IN (0, 1))
) ENGINE = InnoDB DEFAULT CHARACTER SET = utf8mb4 COLLATE = utf8mb4_0900_ai_ci
  COMMENT = '历史 GPS 轨迹，坐标原文加密存储';

CREATE TABLE IF NOT EXISTS fleet_vehicle_status_log (
    `id` BIGINT UNSIGNED NOT NULL AUTO_INCREMENT COMMENT '主键 ID',
    `tenant_id` BIGINT UNSIGNED NOT NULL COMMENT '芋道租户 ID',
    `vehicle_id` BIGINT UNSIGNED NOT NULL COMMENT '车辆 ID',
    `store_id` BIGINT UNSIGNED NOT NULL COMMENT '变更时归属门店 ID',
    `staff_id` BIGINT UNSIGNED NULL COMMENT '员工 ID，自动流转时为空',
    `from_status` TINYINT UNSIGNED NOT NULL COMMENT '变更前车辆状态，0 为创建',
    `to_status` TINYINT UNSIGNED NOT NULL COMMENT '变更后车辆状态',
    `reason` VARCHAR(500) NOT NULL COMMENT '状态变更理由',
    `source_type` VARCHAR(32) CHARACTER SET ascii COLLATE ascii_bin NOT NULL COMMENT '订单、调拨、维修等来源类型',
    `source_id` BIGINT UNSIGNED NULL COMMENT '来源记录 ID',
    `is_deleted` TINYINT UNSIGNED NOT NULL DEFAULT 0 COMMENT '是否逻辑删除',
    `gmt_create` DATETIME(3) NOT NULL DEFAULT CURRENT_TIMESTAMP(3) COMMENT '创建时间 UTC',
    `gmt_modified` DATETIME(3) NOT NULL DEFAULT CURRENT_TIMESTAMP(3) COMMENT '修改时间 UTC',
    PRIMARY KEY (`id`),
    KEY idx_tenant_vehicle_create (tenant_id, vehicle_id, gmt_create, id),
    CONSTRAINT ck_fleet_vehicle_status_log_flags CHECK (`is_deleted` = 0)
) ENGINE = InnoDB DEFAULT CHARACTER SET = utf8mb4 COLLATE = utf8mb4_0900_ai_ci
  COMMENT = '车辆状态变更流水，仅追加';

CREATE TABLE IF NOT EXISTS fleet_inspection (
    `id` BIGINT UNSIGNED NOT NULL AUTO_INCREMENT COMMENT '主键 ID',
    `tenant_id` BIGINT UNSIGNED NOT NULL COMMENT '芋道租户 ID',
    `vehicle_id` BIGINT UNSIGNED NOT NULL COMMENT '车辆 ID',
    `store_id` BIGINT UNSIGNED NOT NULL COMMENT '作业门店 ID',
    `order_id` BIGINT UNSIGNED NULL COMMENT '触发整备的订单 ID',
    `staff_id` BIGINT UNSIGNED NULL COMMENT '负责人 ID',
    `plan_at` DATETIME(3) NOT NULL COMMENT '计划完成时间 UTC',
    `finished_at` DATETIME(3) NULL COMMENT '完成时间 UTC',
    `checklist` JSON NULL COMMENT '清洁、补油电、车况和耗材记录',
    `status` TINYINT UNSIGNED NOT NULL DEFAULT 1 COMMENT '整备状态，1待整备 2进行中 3完成 4取消',
    `mobile_request_digest` BINARY(32) NULL COMMENT '门店端离线作业请求标识的 SHA-256',
    `is_deleted` TINYINT UNSIGNED NOT NULL DEFAULT 0 COMMENT '是否逻辑删除',
    `gmt_create` DATETIME(3) NOT NULL DEFAULT CURRENT_TIMESTAMP(3) COMMENT '创建时间 UTC',
    `gmt_modified` DATETIME(3) NOT NULL DEFAULT CURRENT_TIMESTAMP(3) ON UPDATE CURRENT_TIMESTAMP(3) COMMENT '修改时间 UTC',
    PRIMARY KEY (`id`),
    UNIQUE KEY uk_tenant_mobile_request (tenant_id, mobile_request_digest),
    KEY idx_tenant_store_status_plan_at (tenant_id, store_id, is_deleted, status, plan_at, id, vehicle_id),
    KEY idx_tenant_vehicle_create (tenant_id, vehicle_id, is_deleted, gmt_create DESC, id DESC),
    CONSTRAINT ck_fleet_inspection_flags CHECK (`is_deleted` IN (0, 1))
) ENGINE = InnoDB DEFAULT CHARACTER SET = utf8mb4 COLLATE = utf8mb4_0900_ai_ci
  COMMENT = '整备任务及检查结果';

CREATE TABLE IF NOT EXISTS fleet_fault_order (
    `id` BIGINT UNSIGNED NOT NULL AUTO_INCREMENT COMMENT '主键 ID',
    `tenant_id` BIGINT UNSIGNED NOT NULL COMMENT '芋道租户 ID',
    `vehicle_id` BIGINT UNSIGNED NOT NULL COMMENT '车辆 ID',
    `store_id` BIGINT UNSIGNED NOT NULL COMMENT '故障归属门店 ID',
    `staff_id` BIGINT UNSIGNED NOT NULL COMMENT '上报员工 ID',
    `assignee_staff_id` BIGINT UNSIGNED NULL COMMENT '处理人 ID',
    `fault_code` VARCHAR(32) CHARACTER SET ascii COLLATE ascii_bin NOT NULL COMMENT '故障类别',
    `severity` TINYINT UNSIGNED NOT NULL COMMENT '故障等级',
    `description` VARCHAR(1000) NOT NULL COMMENT '故障及处理说明',
    `is_service_suspended` TINYINT UNSIGNED NOT NULL DEFAULT 1 COMMENT '是否停运',
    `suspended_at` DATETIME(3) NULL COMMENT '停运开始 UTC',
    `resumed_at` DATETIME(3) NULL COMMENT '恢复运营 UTC',
    `cost_cent` BIGINT UNSIGNED NOT NULL DEFAULT 0 COMMENT '维修成本',
    `status` TINYINT UNSIGNED NOT NULL DEFAULT 1 COMMENT '故障状态，1待处理 2维修中 3已恢复 4关闭',
    `mobile_request_digest` BINARY(32) NULL COMMENT '门店端离线作业请求标识的 SHA-256',
    `is_deleted` TINYINT UNSIGNED NOT NULL DEFAULT 0 COMMENT '是否逻辑删除',
    `gmt_create` DATETIME(3) NOT NULL DEFAULT CURRENT_TIMESTAMP(3) COMMENT '创建时间 UTC',
    `gmt_modified` DATETIME(3) NOT NULL DEFAULT CURRENT_TIMESTAMP(3) ON UPDATE CURRENT_TIMESTAMP(3) COMMENT '修改时间 UTC',
    PRIMARY KEY (`id`),
    UNIQUE KEY uk_tenant_mobile_request (tenant_id, mobile_request_digest),
    KEY idx_tenant_store_status_create (tenant_id, store_id, is_deleted, status, gmt_create, id),
    KEY idx_tenant_vehicle_create (tenant_id, vehicle_id, is_deleted, gmt_create, id),
    CONSTRAINT ck_fleet_fault_order_flags CHECK (`is_deleted` IN (0, 1) AND `is_service_suspended` IN (0, 1)),
    CONSTRAINT ck_fleet_fault_order_period CHECK (suspended_at <= resumed_at)
) ENGINE = InnoDB DEFAULT CHARACTER SET = utf8mb4 COLLATE = utf8mb4_0900_ai_ci
  COMMENT = '故障登记、维修跟踪及停运区间';

CREATE TABLE IF NOT EXISTS fleet_transfer (
    `id` BIGINT UNSIGNED NOT NULL AUTO_INCREMENT COMMENT '主键 ID',
    `tenant_id` BIGINT UNSIGNED NOT NULL COMMENT '芋道租户 ID',
    `transfer_no` VARCHAR(40) CHARACTER SET ascii COLLATE ascii_bin NOT NULL COMMENT '调拨单号',
    `vehicle_id` BIGINT UNSIGNED NOT NULL COMMENT '车辆 ID',
    `from_store_id` BIGINT UNSIGNED NOT NULL COMMENT '调出门店 ID',
    `to_store_id` BIGINT UNSIGNED NOT NULL COMMENT '调入门店 ID',
    `applicant_staff_id` BIGINT UNSIGNED NOT NULL COMMENT '申请人 ID',
    `approver_staff_id` BIGINT UNSIGNED NULL COMMENT '审批人 ID',
    `receiver_staff_id` BIGINT UNSIGNED NULL COMMENT '入库确认人 ID',
    `plan_start_at` DATETIME(3) NOT NULL COMMENT '计划调出 UTC',
    `plan_end_at` DATETIME(3) NOT NULL COMMENT '计划调入 UTC',
    `departed_at` DATETIME(3) NULL COMMENT '实际调出 UTC',
    `received_at` DATETIME(3) NULL COMMENT '实际调入 UTC',
    `reason` VARCHAR(500) NOT NULL COMMENT '调拨原因',
    `status` TINYINT UNSIGNED NOT NULL DEFAULT 1 COMMENT '1待审批 2已批准 3在途 4已入库 5拒绝或取消',
    `is_deleted` TINYINT UNSIGNED NOT NULL DEFAULT 0 COMMENT '是否逻辑删除',
    `gmt_create` DATETIME(3) NOT NULL DEFAULT CURRENT_TIMESTAMP(3) COMMENT '创建时间 UTC',
    `gmt_modified` DATETIME(3) NOT NULL DEFAULT CURRENT_TIMESTAMP(3) ON UPDATE CURRENT_TIMESTAMP(3) COMMENT '修改时间 UTC',
    PRIMARY KEY (`id`),
    UNIQUE KEY uk_tenant_transfer_no (tenant_id, transfer_no(40)),
    KEY idx_tenant_from_store_status (tenant_id, from_store_id, is_deleted, status, plan_start_at, id),
    KEY idx_tenant_to_store_status (tenant_id, to_store_id, is_deleted, status, plan_end_at, id),
    KEY idx_tenant_vehicle_id (tenant_id, vehicle_id, is_deleted, gmt_create, id),
    CONSTRAINT ck_fleet_transfer_flags CHECK (`is_deleted` IN (0, 1)),
    CONSTRAINT ck_fleet_transfer_stores CHECK (from_store_id <> to_store_id),
    CONSTRAINT ck_fleet_transfer_period CHECK (plan_start_at < plan_end_at AND departed_at <= received_at)
) ENGINE = InnoDB DEFAULT CHARACTER SET = utf8mb4 COLLATE = utf8mb4_0900_ai_ci
  COMMENT = '门店间车辆调拨，库存占位由库存引擎维护';

CREATE TABLE IF NOT EXISTS fleet_vehicle_key (
    `id` BIGINT UNSIGNED NOT NULL AUTO_INCREMENT COMMENT '主键 ID',
    `tenant_id` BIGINT UNSIGNED NOT NULL COMMENT '芋道租户 ID',
    `vehicle_id` BIGINT UNSIGNED NOT NULL COMMENT '车辆 ID',
    `key_code` VARCHAR(40) CHARACTER SET ascii COLLATE ascii_bin NOT NULL COMMENT '钥匙二维码编号',
    `status` TINYINT UNSIGNED NOT NULL DEFAULT 1 COMMENT '钥匙状态，1在库 2领用 3挂失',
    `is_deleted` TINYINT UNSIGNED NOT NULL DEFAULT 0 COMMENT '是否逻辑删除',
    `gmt_create` DATETIME(3) NOT NULL DEFAULT CURRENT_TIMESTAMP(3) COMMENT '创建时间 UTC',
    `gmt_modified` DATETIME(3) NOT NULL DEFAULT CURRENT_TIMESTAMP(3) ON UPDATE CURRENT_TIMESTAMP(3) COMMENT '修改时间 UTC',
    PRIMARY KEY (`id`),
    UNIQUE KEY uk_tenant_key_code (tenant_id, key_code(40)),
    KEY idx_tenant_vehicle_key (tenant_id, vehicle_id, is_deleted, status),
    CONSTRAINT ck_fleet_vehicle_key_flags CHECK (`is_deleted` IN (0, 1))
) ENGINE = InnoDB DEFAULT CHARACTER SET = utf8mb4 COLLATE = utf8mb4_0900_ai_ci
  COMMENT = '车辆实体钥匙台账';

CREATE TABLE IF NOT EXISTS fleet_key_usage (
    `id` BIGINT UNSIGNED NOT NULL AUTO_INCREMENT COMMENT '主键 ID',
    `tenant_id` BIGINT UNSIGNED NOT NULL COMMENT '芋道租户 ID',
    `key_id` BIGINT UNSIGNED NOT NULL COMMENT '钥匙 ID',
    `store_id` BIGINT UNSIGNED NOT NULL COMMENT '门店 ID',
    `staff_id` BIGINT UNSIGNED NOT NULL COMMENT '领用人 ID',
    `returned_by_staff_id` BIGINT UNSIGNED NULL COMMENT '归还验收人 ID',
    `issued_at` DATETIME(3) NOT NULL COMMENT '领用时间 UTC',
    `returned_at` DATETIME(3) NULL COMMENT '归还时间 UTC',
    `deposit_cent` BIGINT UNSIGNED NOT NULL DEFAULT 0 COMMENT '钥匙押付金额',
    `status` TINYINT UNSIGNED NOT NULL DEFAULT 1 COMMENT '1领用中 2归还 3挂失结案',
    `active_key_id` BIGINT UNSIGNED GENERATED ALWAYS AS (CASE WHEN status = 1 THEN key_id END) STORED COMMENT '领用中唯一槽位',
    `is_deleted` TINYINT UNSIGNED NOT NULL DEFAULT 0 COMMENT '是否逻辑删除',
    `gmt_create` DATETIME(3) NOT NULL DEFAULT CURRENT_TIMESTAMP(3) COMMENT '创建时间 UTC',
    `gmt_modified` DATETIME(3) NOT NULL DEFAULT CURRENT_TIMESTAMP(3) ON UPDATE CURRENT_TIMESTAMP(3) COMMENT '修改时间 UTC',
    PRIMARY KEY (`id`),
    UNIQUE KEY uk_tenant_active_key (tenant_id, active_key_id),
    KEY idx_tenant_key_issued_at (tenant_id, key_id, issued_at DESC, id DESC),
    CONSTRAINT ck_fleet_key_usage_flags CHECK (`is_deleted` IN (0, 1)),
    CONSTRAINT ck_fleet_key_usage_period CHECK (issued_at <= returned_at)
) ENGINE = InnoDB DEFAULT CHARACTER SET = utf8mb4 COLLATE = utf8mb4_0900_ai_ci
  COMMENT = '钥匙领用、押付与归还记录';

CREATE TABLE IF NOT EXISTS fleet_geofence (
    `id` BIGINT UNSIGNED NOT NULL AUTO_INCREMENT COMMENT '主键 ID',
    `tenant_id` BIGINT UNSIGNED NOT NULL COMMENT '芋道租户 ID',
    `store_id` BIGINT UNSIGNED NULL COMMENT '门店 ID',
    `fence_code` VARCHAR(32) CHARACTER SET ascii COLLATE ascii_bin NOT NULL COMMENT '围栏编码',
    `fence_name` VARCHAR(80) NOT NULL COMMENT '围栏名称',
    `area_geometry` JSON NOT NULL COMMENT '围栏区域和坐标系',
    `rule_config` JSON NOT NULL COMMENT '围栏启停、进入和离开规则',
    `is_enabled` TINYINT UNSIGNED NOT NULL DEFAULT 1 COMMENT '是否启用',
    `is_deleted` TINYINT UNSIGNED NOT NULL DEFAULT 0 COMMENT '是否逻辑删除',
    `gmt_create` DATETIME(3) NOT NULL DEFAULT CURRENT_TIMESTAMP(3) COMMENT '创建时间 UTC',
    `gmt_modified` DATETIME(3) NOT NULL DEFAULT CURRENT_TIMESTAMP(3) ON UPDATE CURRENT_TIMESTAMP(3) COMMENT '修改时间 UTC',
    PRIMARY KEY (`id`),
    UNIQUE KEY uk_tenant_fence_code (tenant_id, fence_code(32)),
    KEY idx_tenant_store_enabled (tenant_id, store_id, is_deleted, is_enabled),
    CONSTRAINT ck_fleet_geofence_flags CHECK (`is_deleted` IN (0, 1) AND `is_enabled` IN (0, 1))
) ENGINE = InnoDB DEFAULT CHARACTER SET = utf8mb4 COLLATE = utf8mb4_0900_ai_ci
  COMMENT = '电子围栏区域与告警规则，二期';

CREATE TABLE IF NOT EXISTS fleet_alert (
    `id` BIGINT UNSIGNED NOT NULL AUTO_INCREMENT COMMENT '主键 ID',
    `tenant_id` BIGINT UNSIGNED NOT NULL COMMENT '芋道租户 ID',
    `store_id` BIGINT UNSIGNED NOT NULL COMMENT '告警归属门店 ID',
    `vehicle_id` BIGINT UNSIGNED NOT NULL COMMENT '车辆 ID',
    `device_id` BIGINT UNSIGNED NULL COMMENT '告警设备 ID',
    `fence_id` BIGINT UNSIGNED NULL COMMENT '电子围栏 ID',
    `alert_type` TINYINT UNSIGNED NOT NULL COMMENT '1离线 2恢复在线 3出围栏 4异常启动 5断电',
    `alerted_at` DATETIME(3) NOT NULL COMMENT '告警时间 UTC',
    `handled_at` DATETIME(3) NULL COMMENT '处理时间 UTC',
    `assignee_staff_id` BIGINT UNSIGNED NULL COMMENT '处理员工 ID',
    `status` TINYINT UNSIGNED NOT NULL DEFAULT 1 COMMENT '1待处理 2已确认 3已关闭',
    `is_deleted` TINYINT UNSIGNED NOT NULL DEFAULT 0 COMMENT '是否逻辑删除',
    `gmt_create` DATETIME(3) NOT NULL DEFAULT CURRENT_TIMESTAMP(3) COMMENT '创建时间 UTC',
    `gmt_modified` DATETIME(3) NOT NULL DEFAULT CURRENT_TIMESTAMP(3) ON UPDATE CURRENT_TIMESTAMP(3) COMMENT '修改时间 UTC',
    PRIMARY KEY (`id`),
    KEY idx_tenant_store_status_alerted (tenant_id, store_id, is_deleted, status, alerted_at DESC, id DESC, vehicle_id, alert_type),
    KEY idx_tenant_vehicle_alerted (tenant_id, vehicle_id, is_deleted, alerted_at DESC, id DESC),
    CONSTRAINT ck_fleet_alert_flags CHECK (`is_deleted` IN (0, 1))
) ENGINE = InnoDB DEFAULT CHARACTER SET = utf8mb4 COLLATE = utf8mb4_0900_ai_ci
  COMMENT = '车队在线、异常移动与电子围栏告警';

-- M4 库存、计价、订单与履约
-- 库存按取车门店时区换算为占用日。应用按 vehicle_id、stock_date 固定顺序锁定全量日库存行。
-- 若有缺日或任一日不满足状态条件，则回滚整单。改期、换车、续租、调拨与维修使用同一事务入口。
-- 过期消息只释放仍属于该订单且仍待支付的锁。支付回调与释放竞争时先锁订单，再锁库存并重读状态。
CREATE TABLE IF NOT EXISTS rent_stock_block (
    `id` BIGINT UNSIGNED NOT NULL AUTO_INCREMENT COMMENT '主键 ID',
    `tenant_id` BIGINT UNSIGNED NOT NULL COMMENT '芋道租户 ID',
    `vehicle_id` BIGINT UNSIGNED NOT NULL COMMENT '车辆 ID',
    `store_id` BIGINT UNSIGNED NOT NULL COMMENT '占位归属门店 ID',
    `block_type` TINYINT UNSIGNED NOT NULL COMMENT '1整备 2维修 3调拨 4停用',
    `source_id` BIGINT UNSIGNED NOT NULL COMMENT '来源业务单据 ID',
    `start_date` DATE NOT NULL COMMENT '占位开始日，含',
    `end_date` DATE NOT NULL COMMENT '占位结束日，不含',
    `released_at` DATETIME(3) NULL COMMENT '占位解除时间 UTC',
    `reason` VARCHAR(500) NULL COMMENT '占位原因',
    `is_deleted` TINYINT UNSIGNED NOT NULL DEFAULT 0 COMMENT '是否逻辑删除',
    `gmt_create` DATETIME(3) NOT NULL DEFAULT CURRENT_TIMESTAMP(3) COMMENT '创建时间 UTC',
    `gmt_modified` DATETIME(3) NOT NULL DEFAULT CURRENT_TIMESTAMP(3) ON UPDATE CURRENT_TIMESTAMP(3) COMMENT '修改时间 UTC',
    PRIMARY KEY (`id`),
    UNIQUE KEY uk_tenant_block_source (tenant_id, vehicle_id, block_type, source_id),
    KEY idx_tenant_vehicle_period (tenant_id, vehicle_id, is_deleted, start_date, end_date, id),
    CONSTRAINT ck_rent_stock_block_flags CHECK (`is_deleted` IN (0, 1)),
    CONSTRAINT ck_rent_stock_block_period CHECK (start_date < end_date)
) ENGINE = InnoDB DEFAULT CHARACTER SET = utf8mb4 COLLATE = utf8mb4_0900_ai_ci
  COMMENT = '整备、维修及在途调拨等非订单库存占位';

CREATE TABLE IF NOT EXISTS rent_stock_calendar (
    `id` BIGINT UNSIGNED NOT NULL AUTO_INCREMENT COMMENT '主键 ID',
    `tenant_id` BIGINT UNSIGNED NOT NULL COMMENT '芋道租户 ID',
    `vehicle_id` BIGINT UNSIGNED NOT NULL COMMENT '车辆 ID',
    `store_id` BIGINT UNSIGNED NOT NULL COMMENT '该自然日的可取车归属门店 ID',
    `model_id` BIGINT UNSIGNED NOT NULL COMMENT '该日车型 ID 供检索，归属和车型随资产变更同步',
    `stock_date` DATE NOT NULL COMMENT '门店本地库存日期',
    `stock_status` TINYINT UNSIGNED NOT NULL DEFAULT 1 COMMENT '库存状态，1可租 2待支付锁定 3已订或出租 4不可租',
    `order_id` BIGINT UNSIGNED NULL COMMENT '持有该库存的订单 ID',
    `block_id` BIGINT UNSIGNED NULL COMMENT '非订单占位单 ID',
    `locked_until` DATETIME(3) NULL COMMENT '待支付锁定到期时间 UTC',
    `is_deleted` TINYINT UNSIGNED NOT NULL DEFAULT 0 COMMENT '是否逻辑删除',
    `gmt_create` DATETIME(3) NOT NULL DEFAULT CURRENT_TIMESTAMP(3) COMMENT '创建时间 UTC',
    `gmt_modified` DATETIME(3) NOT NULL DEFAULT CURRENT_TIMESTAMP(3) ON UPDATE CURRENT_TIMESTAMP(3) COMMENT '修改时间 UTC',
    PRIMARY KEY (`id`),
    UNIQUE KEY uk_tenant_vehicle_stock_date (tenant_id, vehicle_id, stock_date),
    KEY idx_tenant_store_model_stock_date (tenant_id, store_id, model_id, is_deleted, stock_status, stock_date, vehicle_id),
    KEY idx_tenant_store_stock_date (tenant_id, store_id, is_deleted, stock_status, stock_date, vehicle_id, model_id),
    KEY idx_tenant_order_stock_date (tenant_id, order_id, is_deleted, stock_date, vehicle_id, stock_status, locked_until),
    KEY idx_tenant_block_stock_date (tenant_id, block_id, is_deleted, stock_date, vehicle_id),
    CONSTRAINT ck_rent_stock_calendar_flags CHECK (`is_deleted` IN (0, 1)),
    CONSTRAINT ck_rent_stock_calendar_allocation CHECK ((stock_status = 1 AND ISNULL(order_id) AND ISNULL(block_id) AND ISNULL(locked_until)) OR (stock_status = 2 AND NOT ISNULL(order_id) AND ISNULL(block_id) AND NOT ISNULL(locked_until)) OR (stock_status = 3 AND NOT ISNULL(order_id) AND ISNULL(block_id) AND ISNULL(locked_until)) OR (stock_status = 4 AND ISNULL(order_id) AND NOT ISNULL(block_id) AND ISNULL(locked_until)))
) ENGINE = InnoDB DEFAULT CHARACTER SET = utf8mb4 COLLATE = utf8mb4_0900_ai_ci
  COMMENT = '每辆车每天一个权威库存单元';

CREATE TABLE IF NOT EXISTS rent_price_plan (
    `id` BIGINT UNSIGNED NOT NULL AUTO_INCREMENT COMMENT '主键 ID',
    `tenant_id` BIGINT UNSIGNED NOT NULL COMMENT '芋道租户 ID',
    `store_id` BIGINT UNSIGNED NOT NULL COMMENT '门店 ID',
    `model_id` BIGINT UNSIGNED NOT NULL COMMENT '车型 ID',
    `plan_code` VARCHAR(32) CHARACTER SET ascii COLLATE ascii_bin NOT NULL COMMENT '价格方案编码',
    `revision_no` INT UNSIGNED NOT NULL COMMENT '方案版本号',
    `base_daily_cent` BIGINT UNSIGNED NOT NULL COMMENT '基础日租金',
    `service_fee_cent` BIGINT UNSIGNED NOT NULL DEFAULT 0 COMMENT '基础服务费',
    `rental_deposit_cent` BIGINT UNSIGNED NOT NULL DEFAULT 0 COMMENT '租车押金',
    `violation_deposit_cent` BIGINT UNSIGNED NOT NULL DEFAULT 0 COMMENT '违章押金',
    `currency_code` CHAR(3) CHARACTER SET ascii COLLATE ascii_bin NOT NULL DEFAULT 'CNY' COMMENT 'ISO 4217 币种',
    `effective_at` DATETIME(3) NOT NULL COMMENT '生效 UTC',
    `expire_at` DATETIME(3) NULL COMMENT '失效 UTC',
    `rules_snapshot` JSON NOT NULL COMMENT '套餐、时长折扣、超时费、提前预订及退改规则',
    `status` TINYINT UNSIGNED NOT NULL DEFAULT 1 COMMENT '1草稿 2已发布 3停用',
    `is_deleted` TINYINT UNSIGNED NOT NULL DEFAULT 0 COMMENT '是否逻辑删除',
    `gmt_create` DATETIME(3) NOT NULL DEFAULT CURRENT_TIMESTAMP(3) COMMENT '创建时间 UTC',
    `gmt_modified` DATETIME(3) NOT NULL DEFAULT CURRENT_TIMESTAMP(3) ON UPDATE CURRENT_TIMESTAMP(3) COMMENT '修改时间 UTC',
    PRIMARY KEY (`id`),
    UNIQUE KEY uk_tenant_plan_revision (tenant_id, plan_code(32), revision_no),
    KEY idx_tenant_store_model_effective (tenant_id, store_id, model_id, is_deleted, status, effective_at DESC, id DESC),
    CONSTRAINT ck_rent_price_plan_flags CHECK (`is_deleted` IN (0, 1)),
    CONSTRAINT ck_rent_price_plan_period CHECK (expire_at > effective_at)
) ENGINE = InnoDB DEFAULT CHARACTER SET = utf8mb4 COLLATE = utf8mb4_0900_ai_ci
  COMMENT = '按门店和车型配置的价格方案及版本快照';

CREATE TABLE IF NOT EXISTS rent_price_calendar (
    `id` BIGINT UNSIGNED NOT NULL AUTO_INCREMENT COMMENT '主键 ID',
    `tenant_id` BIGINT UNSIGNED NOT NULL COMMENT '芋道租户 ID',
    `store_id` BIGINT UNSIGNED NOT NULL COMMENT '门店 ID',
    `model_id` BIGINT UNSIGNED NOT NULL COMMENT '车型 ID',
    `plan_id` BIGINT UNSIGNED NOT NULL COMMENT '具体版本的价格方案 ID',
    `price_date` DATE NOT NULL COMMENT '门店本地计价日',
    `daily_price_cent` BIGINT UNSIGNED NOT NULL COMMENT '生效日租价',
    `holiday_factor` DECIMAL(9,5) UNSIGNED NOT NULL DEFAULT 1.00000 COMMENT '节假日价系数，价格日历日价已反映最终规则',
    `is_deleted` TINYINT UNSIGNED NOT NULL DEFAULT 0 COMMENT '是否逻辑删除',
    `gmt_create` DATETIME(3) NOT NULL DEFAULT CURRENT_TIMESTAMP(3) COMMENT '创建时间 UTC',
    `gmt_modified` DATETIME(3) NOT NULL DEFAULT CURRENT_TIMESTAMP(3) ON UPDATE CURRENT_TIMESTAMP(3) COMMENT '修改时间 UTC',
    PRIMARY KEY (`id`),
    UNIQUE KEY uk_tenant_store_model_price_date (tenant_id, store_id, model_id, price_date),
    KEY idx_tenant_store_model_price_date (tenant_id, store_id, model_id, is_deleted, price_date, daily_price_cent, plan_id),
    KEY idx_tenant_plan_id (tenant_id, plan_id, is_deleted, price_date),
    CONSTRAINT ck_rent_price_calendar_flags CHECK (`is_deleted` IN (0, 1))
) ENGINE = InnoDB DEFAULT CHARACTER SET = utf8mb4 COLLATE = utf8mb4_0900_ai_ci
  COMMENT = '按门店、车型与日期确定适用售价';

CREATE TABLE IF NOT EXISTS rent_service_option (
    `id` BIGINT UNSIGNED NOT NULL AUTO_INCREMENT COMMENT '主键 ID',
    `tenant_id` BIGINT UNSIGNED NOT NULL COMMENT '芋道租户 ID',
    `store_id` BIGINT UNSIGNED NOT NULL COMMENT '门店 ID，0 为租户通用',
    `option_code` VARCHAR(32) CHARACTER SET ascii COLLATE ascii_bin NOT NULL COMMENT '增值服务编码',
    `option_name` VARCHAR(100) NOT NULL COMMENT '服务名称',
    `fee_type` TINYINT UNSIGNED NOT NULL COMMENT '1按单 2按日',
    `unit_price_cent` BIGINT UNSIGNED NOT NULL COMMENT '服务单价',
    `description` VARCHAR(500) NULL COMMENT '服务范围、保障与免赔条款',
    `is_enabled` TINYINT UNSIGNED NOT NULL DEFAULT 1 COMMENT '是否可选',
    `is_deleted` TINYINT UNSIGNED NOT NULL DEFAULT 0 COMMENT '是否逻辑删除',
    `gmt_create` DATETIME(3) NOT NULL DEFAULT CURRENT_TIMESTAMP(3) COMMENT '创建时间 UTC',
    `gmt_modified` DATETIME(3) NOT NULL DEFAULT CURRENT_TIMESTAMP(3) ON UPDATE CURRENT_TIMESTAMP(3) COMMENT '修改时间 UTC',
    PRIMARY KEY (`id`),
    UNIQUE KEY uk_tenant_store_option_code (tenant_id, store_id, option_code(32)),
    CONSTRAINT ck_rent_service_option_flags CHECK (`is_deleted` IN (0, 1) AND `is_enabled` IN (0, 1))
) ENGINE = InnoDB DEFAULT CHARACTER SET = utf8mb4 COLLATE = utf8mb4_0900_ai_ci
  COMMENT = '可选保障及增值服务计价项';

CREATE TABLE IF NOT EXISTS rent_quote (
    `id` BIGINT UNSIGNED NOT NULL AUTO_INCREMENT COMMENT '主键 ID',
    `tenant_id` BIGINT UNSIGNED NOT NULL COMMENT '芋道租户 ID',
    `quote_no` VARCHAR(40) CHARACTER SET ascii COLLATE ascii_bin NOT NULL COMMENT '报价编号',
    `request_digest` BINARY(32) NOT NULL COMMENT '标准化报价输入指纹，含选项和生效规则版本',
    `store_id` BIGINT UNSIGNED NOT NULL COMMENT '取车门店 ID',
    `return_store_id` BIGINT UNSIGNED NOT NULL COMMENT '还车门店 ID',
    `model_id` BIGINT UNSIGNED NOT NULL COMMENT '车型 ID',
    `customer_id` BIGINT UNSIGNED NULL COMMENT '登录客户 ID',
    `start_at` DATETIME(3) NOT NULL COMMENT '租期起点 UTC',
    `end_at` DATETIME(3) NOT NULL COMMENT '租期终点 UTC',
    `valid_until` DATETIME(3) NOT NULL COMMENT '报价过期 UTC',
    `payable_cent` BIGINT UNSIGNED NOT NULL COMMENT '应付租赁款，不含押金',
    `deposit_cent` BIGINT UNSIGNED NOT NULL COMMENT '押金金额合计',
    `currency_code` CHAR(3) CHARACTER SET ascii COLLATE ascii_bin NOT NULL DEFAULT 'CNY' COMMENT 'ISO 4217 币种',
    `quote_snapshot` JSON NOT NULL COMMENT '逐日价格、规则版本、费用分摊及路线试算',
    `is_deleted` TINYINT UNSIGNED NOT NULL DEFAULT 0 COMMENT '是否逻辑删除',
    `gmt_create` DATETIME(3) NOT NULL DEFAULT CURRENT_TIMESTAMP(3) COMMENT '创建时间 UTC',
    `gmt_modified` DATETIME(3) NOT NULL DEFAULT CURRENT_TIMESTAMP(3) ON UPDATE CURRENT_TIMESTAMP(3) COMMENT '修改时间 UTC',
    PRIMARY KEY (`id`),
    UNIQUE KEY uk_tenant_quote_no (tenant_id, quote_no(40)),
    KEY idx_tenant_request_valid_until (tenant_id, request_digest, is_deleted, valid_until DESC, id DESC),
    KEY idx_valid_until (valid_until, id),
    CONSTRAINT ck_rent_quote_flags CHECK (`is_deleted` IN (0, 1)),
    CONSTRAINT ck_rent_quote_period CHECK (start_at < end_at)
) ENGINE = InnoDB DEFAULT CHARACTER SET = utf8mb4 COLLATE = utf8mb4_0900_ai_ci
  COMMENT = '费用试算、可复算输入与报价过期';

CREATE TABLE IF NOT EXISTS rent_rental_order (
    `id` BIGINT UNSIGNED NOT NULL AUTO_INCREMENT COMMENT '主键 ID',
    `tenant_id` BIGINT UNSIGNED NOT NULL COMMENT '芋道租户 ID',
    `order_no` VARCHAR(40) CHARACTER SET ascii COLLATE ascii_bin NOT NULL COMMENT '对外规则化订单号',
    `customer_id` BIGINT UNSIGNED NOT NULL COMMENT '租车客户 ID',
    `store_id` BIGINT UNSIGNED NOT NULL COMMENT '业务归属及取车门店 ID',
    `return_store_id` BIGINT UNSIGNED NOT NULL COMMENT '还车门店 ID，首期由应用限制为同店',
    `model_id` BIGINT UNSIGNED NOT NULL COMMENT '车型 ID',
    `vehicle_id` BIGINT UNSIGNED NOT NULL COMMENT '当前分配车辆 ID',
    `channel_id` BIGINT UNSIGNED NULL COMMENT '归因渠道 ID',
    `app_id` BIGINT UNSIGNED NULL COMMENT '发单渠道应用 ID',
    `channel_order_no` VARCHAR(96) CHARACTER SET ascii COLLATE ascii_bin NULL COMMENT '渠道侧订单编号',
    `origin_type` TINYINT UNSIGNED NOT NULL COMMENT '1小程序 2门店 3渠道 4H5',
    `pickup_type` TINYINT UNSIGNED NOT NULL COMMENT '1到店自取 2送车上门',
    `return_type` TINYINT UNSIGNED NOT NULL COMMENT '1到店归还 2上门取回',
    `rent_start_at` DATETIME(3) NOT NULL COMMENT '预约起租 UTC',
    `rent_end_at` DATETIME(3) NOT NULL COMMENT '预约归还 UTC',
    `actual_pickup_at` DATETIME(3) NULL COMMENT '实际取车 UTC',
    `actual_return_at` DATETIME(3) NULL COMMENT '实际还车 UTC',
    `pay_expire_at` DATETIME(3) NOT NULL COMMENT '未支付截止时间 UTC',
    `completed_at` DATETIME(3) NULL COMMENT '结清完成时间 UTC',
    `status` TINYINT UNSIGNED NOT NULL DEFAULT 1 COMMENT '1待支付 2待签约 3待取车 4租赁中 5待还车 6待结算 7已完成 8已取消',
    `is_exception` TINYINT UNSIGNED NOT NULL DEFAULT 0 COMMENT '是否存在未结案异常',
    `current_revision_no` INT UNSIGNED NOT NULL DEFAULT 1 COMMENT '当前已生效费用或履约修订版本',
    `row_version` INT UNSIGNED NOT NULL DEFAULT 0 COMMENT '状态迁移乐观锁版本',
    `payable_cent` BIGINT UNSIGNED NOT NULL COMMENT '当前应付租赁款，不含押金',
    `deposit_cent` BIGINT UNSIGNED NOT NULL COMMENT '当前应交押金',
    `currency_code` CHAR(3) CHARACTER SET ascii COLLATE ascii_bin NOT NULL DEFAULT 'CNY' COMMENT 'ISO 4217 币种',
    `is_deleted` TINYINT UNSIGNED NOT NULL DEFAULT 0 COMMENT '是否逻辑删除',
    `gmt_create` DATETIME(3) NOT NULL DEFAULT CURRENT_TIMESTAMP(3) COMMENT '创建时间 UTC',
    `gmt_modified` DATETIME(3) NOT NULL DEFAULT CURRENT_TIMESTAMP(3) ON UPDATE CURRENT_TIMESTAMP(3) COMMENT '修改时间 UTC',
    `quote_id` BIGINT UNSIGNED NULL COMMENT '锁价报价 rent_quote.id，重复提交返回原订单',
    UNIQUE KEY uk_tenant_quote_id (tenant_id, quote_id),
    PRIMARY KEY (`id`),
    UNIQUE KEY uk_tenant_order_no (tenant_id, order_no(40)),
    UNIQUE KEY uk_tenant_app_channel_order (tenant_id, app_id, channel_order_no(96)),
    KEY idx_tenant_store_status_create (tenant_id, store_id, is_deleted, status, gmt_create DESC, id DESC, order_no(40), payable_cent, vehicle_id, customer_id),
    KEY idx_tenant_customer_status_create (tenant_id, customer_id, is_deleted, status, gmt_create DESC, id DESC, order_no(40), payable_cent, store_id),
    KEY idx_tenant_customer_create (tenant_id, customer_id, is_deleted, gmt_create DESC, id DESC, status, order_no(40), payable_cent, store_id),
    KEY idx_tenant_store_create (tenant_id, store_id, is_deleted, gmt_create DESC, id DESC, status, order_no(40), payable_cent, vehicle_id, customer_id),
    KEY idx_tenant_store_exception_create (tenant_id, store_id, is_deleted, is_exception DESC, gmt_create DESC, id DESC, status),
    KEY idx_tenant_vehicle_rent_start (tenant_id, vehicle_id, is_deleted, rent_start_at, id, rent_end_at),
    KEY idx_tenant_status_expire (tenant_id, is_deleted, status, pay_expire_at, id),
    KEY idx_tenant_status_completed (tenant_id, is_deleted, status, completed_at, id),
    KEY idx_tenant_channel_create (tenant_id, channel_id, is_deleted, gmt_create DESC, id DESC, status, payable_cent),
    CONSTRAINT ck_rent_rental_order_flags CHECK (`is_deleted` IN (0, 1) AND `is_exception` IN (0, 1)),
    CONSTRAINT ck_rent_rental_order_period CHECK (rent_start_at < rent_end_at AND actual_pickup_at <= actual_return_at),
    CONSTRAINT ck_rent_rental_order_channel_type CHECK (origin_type BETWEEN 1 AND 4 AND pickup_type IN (1, 2) AND return_type IN (1, 2)),
    CONSTRAINT ck_rent_rental_order_status CHECK (status BETWEEN 1 AND 8),
    CONSTRAINT ck_rent_rental_order_completion CHECK (status <> 7 OR NOT ISNULL(completed_at)),
    CONSTRAINT ck_rent_rental_order_channel CHECK (ISNULL(channel_order_no) OR NOT ISNULL(app_id))
) ENGINE = InnoDB DEFAULT CHARACTER SET = utf8mb4 COLLATE = utf8mb4_0900_ai_ci
  COMMENT = '租赁订单，三端及渠道共用';

CREATE TABLE IF NOT EXISTS rent_order_revision (
    `id` BIGINT UNSIGNED NOT NULL AUTO_INCREMENT COMMENT '主键 ID',
    `tenant_id` BIGINT UNSIGNED NOT NULL COMMENT '芋道租户 ID',
    `order_id` BIGINT UNSIGNED NOT NULL COMMENT '订单 ID',
    `revision_no` INT UNSIGNED NOT NULL COMMENT '订单修订号',
    `quote_id` BIGINT UNSIGNED NULL COMMENT '依据的报价 ID',
    `staff_id` BIGINT UNSIGNED NULL COMMENT '经办员工 ID',
    `contact_cipher` VARBINARY(512) NOT NULL COMMENT '联系人姓名及手机号密文',
    `contact_mobile_digest` BINARY(32) NOT NULL COMMENT '标准化联系电话的租户 HMAC',
    `pickup_location_cipher` VARBINARY(1024) NULL COMMENT '上门取车地址和坐标密文',
    `return_location_cipher` VARBINARY(1024) NULL COMMENT '上门还车地址和坐标密文',
    `agreement_version_id` BIGINT UNSIGNED NULL COMMENT '对应的租赁服务协议版本 ID',
    `terms_version` VARCHAR(40) CHARACTER SET ascii COLLATE ascii_bin NOT NULL COMMENT '已同意的服务协议版本',
    `agreed_at` DATETIME(3) NOT NULL COMMENT '客户确认协议 UTC',
    `amount_snapshot` JSON NOT NULL COMMENT '订单金额、逐日价格、优惠分摊和押金构成',
    `rule_snapshot` JSON NOT NULL COMMENT '计价、退改与上门服务规则',
    `fulfillment_snapshot` JSON NOT NULL COMMENT '不含敏感明文的车型、门店、时间和取还方式快照',
    `is_deleted` TINYINT UNSIGNED NOT NULL DEFAULT 0 COMMENT '是否逻辑删除',
    `gmt_create` DATETIME(3) NOT NULL DEFAULT CURRENT_TIMESTAMP(3) COMMENT '创建时间 UTC',
    `gmt_modified` DATETIME(3) NOT NULL DEFAULT CURRENT_TIMESTAMP(3) COMMENT '修改时间 UTC',
    PRIMARY KEY (`id`),
    UNIQUE KEY uk_tenant_order_revision (tenant_id, order_id, revision_no),
    KEY idx_tenant_agreement_version (tenant_id, agreement_version_id, id),
    KEY idx_tenant_mobile_order (tenant_id, contact_mobile_digest, is_deleted, order_id, revision_no),
    CONSTRAINT ck_rent_order_revision_flags CHECK (`is_deleted` = 0)
) ENGINE = InnoDB DEFAULT CHARACTER SET = utf8mb4 COLLATE = utf8mb4_0900_ai_ci
  COMMENT = '报价、订单地址及费用版本快照，仅追加';

CREATE TABLE IF NOT EXISTS rent_order_item (
    `id` BIGINT UNSIGNED NOT NULL AUTO_INCREMENT COMMENT '主键 ID',
    `tenant_id` BIGINT UNSIGNED NOT NULL COMMENT '芋道租户 ID',
    `order_id` BIGINT UNSIGNED NOT NULL COMMENT '订单 ID',
    `revision_no` INT UNSIGNED NOT NULL COMMENT '费用快照版本号',
    `line_no` SMALLINT UNSIGNED NOT NULL COMMENT '版本内行号',
    `fee_type` TINYINT UNSIGNED NOT NULL COMMENT '1租金 2基础费 3上门费 4增值服务 5违约金 6超时 7车损等补收 8让利 9押金',
    `direction` TINYINT UNSIGNED NOT NULL COMMENT '1加收 2减免',
    `service_date` DATE NULL COMMENT '门店本地计费日',
    `service_option_id` BIGINT UNSIGNED NULL COMMENT '增值服务 ID',
    `coupon_id` BIGINT UNSIGNED NULL COMMENT '原生 promotion_coupon.id',
    `allocated_to_line_no` SMALLINT UNSIGNED NULL COMMENT '被优惠分摊的原费用行号',
    `amount_cent` BIGINT UNSIGNED NOT NULL COMMENT '费用绝对金额，方向单列',
    `quantity` INT UNSIGNED NOT NULL DEFAULT 1 COMMENT '计费数量',
    `remark` VARCHAR(250) NULL COMMENT '费用项说明',
    `is_deleted` TINYINT UNSIGNED NOT NULL DEFAULT 0 COMMENT '是否逻辑删除',
    `gmt_create` DATETIME(3) NOT NULL DEFAULT CURRENT_TIMESTAMP(3) COMMENT '创建时间 UTC',
    `gmt_modified` DATETIME(3) NOT NULL DEFAULT CURRENT_TIMESTAMP(3) COMMENT '修改时间 UTC',
    PRIMARY KEY (`id`),
    UNIQUE KEY uk_tenant_order_revision_line (tenant_id, order_id, revision_no, line_no),
    CONSTRAINT ck_rent_order_item_flags CHECK (`is_deleted` = 0),
    CONSTRAINT ck_rent_order_item_direction CHECK (direction BETWEEN 1 AND 2),
    CONSTRAINT ck_rent_order_item_allocation CHECK (ISNULL(allocated_to_line_no) OR direction = 2)
) ENGINE = InnoDB DEFAULT CHARACTER SET = utf8mb4 COLLATE = utf8mb4_0900_ai_ci
  COMMENT = '订单逐日费用项、优惠分摊和差额明细，仅追加';

CREATE TABLE IF NOT EXISTS rent_order_change (
    `id` BIGINT UNSIGNED NOT NULL AUTO_INCREMENT COMMENT '主键 ID',
    `tenant_id` BIGINT UNSIGNED NOT NULL COMMENT '芋道租户 ID',
    `change_no` VARCHAR(40) CHARACTER SET ascii COLLATE ascii_bin NOT NULL COMMENT '变更单号',
    `order_id` BIGINT UNSIGNED NOT NULL COMMENT '订单 ID',
    `from_revision_no` INT UNSIGNED NOT NULL COMMENT '变更前订单修订号',
    `to_revision_no` INT UNSIGNED NULL COMMENT '拟提交的订单修订号',
    `quote_id` BIGINT UNSIGNED NULL COMMENT '差额试算报价 ID',
    `change_type` TINYINT UNSIGNED NOT NULL COMMENT '1改期 2改址 3续租 4换车 5提前还车 6取消 7人工改价',
    `amount_diff_cent` BIGINT NOT NULL DEFAULT 0 COMMENT '带符号租赁款差额，正补收负退款',
    `deposit_diff_cent` BIGINT NOT NULL DEFAULT 0 COMMENT '带符号押金差额',
    `penalty_cent` BIGINT UNSIGNED NOT NULL DEFAULT 0 COMMENT '取消违约金',
    `change_snapshot` JSON NOT NULL COMMENT '改期改址及原新库存、车辆、费用的脱敏数据',
    `staff_id` BIGINT UNSIGNED NULL COMMENT '经办员工 ID',
    `reason` VARCHAR(500) NOT NULL COMMENT '变更原因',
    `status` TINYINT UNSIGNED NOT NULL DEFAULT 1 COMMENT '1待确认 2待补退 3生效 4取消或拒绝',
    `is_deleted` TINYINT UNSIGNED NOT NULL DEFAULT 0 COMMENT '是否逻辑删除',
    `gmt_create` DATETIME(3) NOT NULL DEFAULT CURRENT_TIMESTAMP(3) COMMENT '创建时间 UTC',
    `gmt_modified` DATETIME(3) NOT NULL DEFAULT CURRENT_TIMESTAMP(3) ON UPDATE CURRENT_TIMESTAMP(3) COMMENT '修改时间 UTC',
    PRIMARY KEY (`id`),
    UNIQUE KEY uk_tenant_change_no (tenant_id, change_no(40)),
    UNIQUE KEY uk_tenant_order_to_revision (tenant_id, order_id, to_revision_no),
    KEY idx_tenant_order_create (tenant_id, order_id, is_deleted, gmt_create DESC, id DESC),
    CONSTRAINT ck_rent_order_change_flags CHECK (`is_deleted` IN (0, 1)),
    CONSTRAINT ck_rent_order_change_revision CHECK (to_revision_no > from_revision_no)
) ENGINE = InnoDB DEFAULT CHARACTER SET = utf8mb4 COLLATE = utf8mb4_0900_ai_ci
  COMMENT = '改期、改址、续租、换车、取消及其他差额单';

CREATE TABLE IF NOT EXISTS rent_order_status_log (
    `id` BIGINT UNSIGNED NOT NULL AUTO_INCREMENT COMMENT '主键 ID',
    `tenant_id` BIGINT UNSIGNED NOT NULL COMMENT '芋道租户 ID',
    `order_id` BIGINT UNSIGNED NOT NULL COMMENT '订单 ID',
    `flow_no` INT UNSIGNED NOT NULL COMMENT '单内事件序号',
    `from_status` TINYINT UNSIGNED NOT NULL COMMENT '原订单状态，0 为创建',
    `to_status` TINYINT UNSIGNED NOT NULL COMMENT '目标订单状态',
    `actor_type` TINYINT UNSIGNED NOT NULL COMMENT '1员工 2客户 3渠道应用 4系统',
    `actor_id` BIGINT UNSIGNED NULL COMMENT '操作人或应用 ID',
    `reason` VARCHAR(500) NULL COMMENT '流转或回退原因',
    `is_deleted` TINYINT UNSIGNED NOT NULL DEFAULT 0 COMMENT '是否逻辑删除',
    `gmt_create` DATETIME(3) NOT NULL DEFAULT CURRENT_TIMESTAMP(3) COMMENT '创建时间 UTC',
    `gmt_modified` DATETIME(3) NOT NULL DEFAULT CURRENT_TIMESTAMP(3) COMMENT '修改时间 UTC',
    PRIMARY KEY (`id`),
    UNIQUE KEY uk_tenant_order_flow (tenant_id, order_id, flow_no),
    CONSTRAINT ck_rent_order_status_log_flags CHECK (`is_deleted` = 0),
    CONSTRAINT ck_rent_order_status_log_status CHECK (from_status <= 8 AND to_status BETWEEN 1 AND 8)
) ENGINE = InnoDB DEFAULT CHARACTER SET = utf8mb4 COLLATE = utf8mb4_0900_ai_ci
  COMMENT = '订单状态、异常回退原因及操作者流水，仅追加';

CREATE TABLE IF NOT EXISTS rent_order_archive (
    `id` BIGINT UNSIGNED NOT NULL AUTO_INCREMENT COMMENT '主键 ID',
    `tenant_id` BIGINT UNSIGNED NOT NULL COMMENT '芋道租户 ID',
    `order_id` BIGINT UNSIGNED NOT NULL COMMENT '原订单 ID',
    `archive_version` SMALLINT UNSIGNED NOT NULL COMMENT '归档格式版本',
    `private_file_id` BIGINT UNSIGNED NOT NULL COMMENT '归档明细的私有加密文件 ID',
    `archive_digest` BINARY(32) NOT NULL COMMENT '归档文件 SHA-256',
    `archived_at` DATETIME(3) NOT NULL COMMENT '归档时间 UTC',
    `is_deleted` TINYINT UNSIGNED NOT NULL DEFAULT 0 COMMENT '是否逻辑删除',
    `gmt_create` DATETIME(3) NOT NULL DEFAULT CURRENT_TIMESTAMP(3) COMMENT '创建时间 UTC',
    `gmt_modified` DATETIME(3) NOT NULL DEFAULT CURRENT_TIMESTAMP(3) ON UPDATE CURRENT_TIMESTAMP(3) COMMENT '修改时间 UTC',
    PRIMARY KEY (`id`),
    UNIQUE KEY uk_tenant_order_id (tenant_id, order_id),
    CONSTRAINT ck_rent_order_archive_flags CHECK (`is_deleted` IN (0, 1))
) ENGINE = InnoDB DEFAULT CHARACTER SET = utf8mb4 COLLATE = utf8mb4_0900_ai_ci
  COMMENT = '已完成两年以上订单的归档载荷，主表保持单号及列表字段';

CREATE TABLE IF NOT EXISTS rent_contract_template (
    `id` BIGINT UNSIGNED NOT NULL AUTO_INCREMENT COMMENT '主键 ID',
    `tenant_id` BIGINT UNSIGNED NOT NULL COMMENT '芋道租户 ID',
    `store_id` BIGINT UNSIGNED NOT NULL COMMENT '适用门店 ID，0 为租户默认',
    `model_id` BIGINT UNSIGNED NOT NULL COMMENT '适用车型 ID，0 为门店通用',
    `template_code` VARCHAR(32) CHARACTER SET ascii COLLATE ascii_bin NOT NULL COMMENT '模板编码',
    `version_no` INT UNSIGNED NOT NULL COMMENT '版本号',
    `provider_account_id` BIGINT UNSIGNED NOT NULL COMMENT '电子签接入账号 ID',
    `provider_template_ref` VARCHAR(128) CHARACTER SET ascii COLLATE ascii_bin NOT NULL COMMENT '服务商模板编号',
    `file_id` BIGINT UNSIGNED NULL COMMENT '原始模板文件 ID',
    `terms_snapshot` JSON NOT NULL COMMENT '模板条款及自动填充字段',
    `effective_at` DATETIME(3) NOT NULL COMMENT '启用时间 UTC',
    `status` TINYINT UNSIGNED NOT NULL DEFAULT 1 COMMENT '1草稿 2启用 3停用',
    `is_deleted` TINYINT UNSIGNED NOT NULL DEFAULT 0 COMMENT '是否逻辑删除',
    `gmt_create` DATETIME(3) NOT NULL DEFAULT CURRENT_TIMESTAMP(3) COMMENT '创建时间 UTC',
    `gmt_modified` DATETIME(3) NOT NULL DEFAULT CURRENT_TIMESTAMP(3) ON UPDATE CURRENT_TIMESTAMP(3) COMMENT '修改时间 UTC',
    PRIMARY KEY (`id`),
    UNIQUE KEY uk_tenant_template_version (tenant_id, template_code(32), version_no),
    KEY idx_tenant_store_model_effective (tenant_id, store_id, model_id, is_deleted, status, effective_at DESC, id DESC),
    CONSTRAINT ck_rent_contract_template_flags CHECK (`is_deleted` IN (0, 1))
) ENGINE = InnoDB DEFAULT CHARACTER SET = utf8mb4 COLLATE = utf8mb4_0900_ai_ci
  COMMENT = '门店车型合同版本';

CREATE TABLE IF NOT EXISTS rent_contract (
    `id` BIGINT UNSIGNED NOT NULL AUTO_INCREMENT COMMENT '主键 ID',
    `tenant_id` BIGINT UNSIGNED NOT NULL COMMENT '芋道租户 ID',
    `order_id` BIGINT UNSIGNED NOT NULL COMMENT '订单 ID',
    `contract_no` VARCHAR(40) CHARACTER SET ascii COLLATE ascii_bin NOT NULL COMMENT '合同编号',
    `template_id` BIGINT UNSIGNED NOT NULL COMMENT '模板版本 ID',
    `order_revision_no` INT UNSIGNED NOT NULL COMMENT '生成合同所用订单版本',
    `provider_account_id` BIGINT UNSIGNED NOT NULL COMMENT '电子签接入账号 ID',
    `provider_ref` VARCHAR(128) CHARACTER SET ascii COLLATE ascii_bin NULL COMMENT '渠道电子合同编号',
    `sign_status` TINYINT UNSIGNED NOT NULL DEFAULT 1 COMMENT '1待生成 2待签署 3已签署 4失败 5撤销',
    `draft_file_id` BIGINT UNSIGNED NULL COMMENT '待签文件 ID',
    `signed_file_id` BIGINT UNSIGNED NULL COMMENT '签署结果私有 PDF 文件 ID',
    `evidence_file_id` BIGINT UNSIGNED NULL COMMENT '服务商签署存证文件 ID',
    `signed_at` DATETIME(3) NULL COMMENT '签署完成 UTC',
    `terms_snapshot` JSON NOT NULL COMMENT '生成时的条款版本和业务非敏感快照',
    `is_deleted` TINYINT UNSIGNED NOT NULL DEFAULT 0 COMMENT '是否逻辑删除',
    `gmt_create` DATETIME(3) NOT NULL DEFAULT CURRENT_TIMESTAMP(3) COMMENT '创建时间 UTC',
    `gmt_modified` DATETIME(3) NOT NULL DEFAULT CURRENT_TIMESTAMP(3) ON UPDATE CURRENT_TIMESTAMP(3) COMMENT '修改时间 UTC',
    PRIMARY KEY (`id`),
    UNIQUE KEY uk_tenant_order_id (tenant_id, order_id),
    UNIQUE KEY uk_tenant_contract_no (tenant_id, contract_no(40)),
    UNIQUE KEY uk_tenant_provider_ref (tenant_id, provider_account_id, provider_ref(128)),
    CONSTRAINT ck_rent_contract_flags CHECK (`is_deleted` IN (0, 1)),
    CONSTRAINT ck_rent_contract_signature CHECK (sign_status <> 3 OR (NOT ISNULL(signed_file_id) AND NOT ISNULL(signed_at)))
) ENGINE = InnoDB DEFAULT CHARACTER SET = utf8mb4 COLLATE = utf8mb4_0900_ai_ci
  COMMENT = '单订单电子合同、签署及原文归档';

CREATE TABLE IF NOT EXISTS rent_fulfillment_task (
    `id` BIGINT UNSIGNED NOT NULL AUTO_INCREMENT COMMENT '主键 ID',
    `tenant_id` BIGINT UNSIGNED NOT NULL COMMENT '芋道租户 ID',
    `task_no` VARCHAR(40) CHARACTER SET ascii COLLATE ascii_bin NOT NULL COMMENT '任务编号',
    `order_id` BIGINT UNSIGNED NOT NULL COMMENT '订单 ID',
    `store_id` BIGINT UNSIGNED NOT NULL COMMENT '作业门店 ID',
    `vehicle_id` BIGINT UNSIGNED NOT NULL COMMENT '任务所用车辆 ID',
    `assignee_staff_id` BIGINT UNSIGNED NULL COMMENT '当前负责人 ID',
    `task_type` TINYINT UNSIGNED NOT NULL COMMENT '1到店取车 2送车 3到店还车 4上门收车',
    `plan_at` DATETIME(3) NOT NULL COMMENT '计划作业时间 UTC',
    `accepted_at` DATETIME(3) NULL COMMENT '接单时间 UTC',
    `completed_at` DATETIME(3) NULL COMMENT '完成时间 UTC',
    `deadline_at` DATETIME(3) NULL COMMENT '任务处理时限 UTC',
    `status` TINYINT UNSIGNED NOT NULL DEFAULT 1 COMMENT '1待派单 2待接单 3执行中 4完成 5取消',
    `is_deleted` TINYINT UNSIGNED NOT NULL DEFAULT 0 COMMENT '是否逻辑删除',
    `gmt_create` DATETIME(3) NOT NULL DEFAULT CURRENT_TIMESTAMP(3) COMMENT '创建时间 UTC',
    `gmt_modified` DATETIME(3) NOT NULL DEFAULT CURRENT_TIMESTAMP(3) ON UPDATE CURRENT_TIMESTAMP(3) COMMENT '修改时间 UTC',
    PRIMARY KEY (`id`),
    UNIQUE KEY uk_tenant_task_no (tenant_id, task_no(40)),
    KEY idx_tenant_order_id (tenant_id, order_id, is_deleted, task_type, id),
    KEY idx_tenant_store_status_plan_at (tenant_id, store_id, is_deleted, status, plan_at, id, order_id, vehicle_id, task_type, assignee_staff_id),
    KEY idx_tenant_assignee_status_plan_at (tenant_id, assignee_staff_id, is_deleted, status, plan_at, id, store_id, order_id, task_type),
    CONSTRAINT ck_rent_fulfillment_task_flags CHECK (`is_deleted` IN (0, 1)),
    CONSTRAINT ck_rent_fulfillment_task_type_status CHECK (task_type BETWEEN 1 AND 4 AND status BETWEEN 1 AND 5)
) ENGINE = InnoDB DEFAULT CHARACTER SET = utf8mb4 COLLATE = utf8mb4_0900_ai_ci
  COMMENT = '取送还车任务及门店工作台待办';

CREATE TABLE IF NOT EXISTS rent_task_log (
    `id` BIGINT UNSIGNED NOT NULL AUTO_INCREMENT COMMENT '主键 ID',
    `tenant_id` BIGINT UNSIGNED NOT NULL COMMENT '芋道租户 ID',
    `task_id` BIGINT UNSIGNED NOT NULL COMMENT '任务 ID',
    `staff_id` BIGINT UNSIGNED NULL COMMENT '操作人 ID，自动派单可为空',
    `from_staff_id` BIGINT UNSIGNED NULL COMMENT '原处理人 ID',
    `to_staff_id` BIGINT UNSIGNED NULL COMMENT '新处理人 ID',
    `from_status` TINYINT UNSIGNED NOT NULL COMMENT '原任务状态',
    `to_status` TINYINT UNSIGNED NOT NULL COMMENT '新任务状态',
    `reason` VARCHAR(500) NULL COMMENT '变更说明',
    `is_deleted` TINYINT UNSIGNED NOT NULL DEFAULT 0 COMMENT '是否逻辑删除',
    `gmt_create` DATETIME(3) NOT NULL DEFAULT CURRENT_TIMESTAMP(3) COMMENT '创建时间 UTC',
    `gmt_modified` DATETIME(3) NOT NULL DEFAULT CURRENT_TIMESTAMP(3) COMMENT '修改时间 UTC',
    PRIMARY KEY (`id`),
    KEY idx_tenant_task_create (tenant_id, task_id, gmt_create, id),
    CONSTRAINT ck_rent_task_log_flags CHECK (`is_deleted` = 0)
) ENGINE = InnoDB DEFAULT CHARACTER SET = utf8mb4 COLLATE = utf8mb4_0900_ai_ci
  COMMENT = '任务接单、转派、超时与作业结果，仅追加';

CREATE TABLE IF NOT EXISTS rent_handover (
    `id` BIGINT UNSIGNED NOT NULL AUTO_INCREMENT COMMENT '主键 ID',
    `tenant_id` BIGINT UNSIGNED NOT NULL COMMENT '芋道租户 ID',
    `handover_no` VARCHAR(40) CHARACTER SET ascii COLLATE ascii_bin NOT NULL COMMENT '交接单号',
    `order_id` BIGINT UNSIGNED NOT NULL COMMENT '订单 ID',
    `task_id` BIGINT UNSIGNED NOT NULL COMMENT '履约任务 ID',
    `vehicle_id` BIGINT UNSIGNED NOT NULL COMMENT '交接车辆 ID',
    `store_id` BIGINT UNSIGNED NOT NULL COMMENT '交接门店 ID',
    `staff_id` BIGINT UNSIGNED NOT NULL COMMENT '交接员工 ID',
    `handover_type` TINYINT UNSIGNED NOT NULL COMMENT '1交车 2验收归还',
    `revision_no` INT UNSIGNED NOT NULL COMMENT '任务内凭证版本',
    `mileage_km` DECIMAL(12,3) UNSIGNED NOT NULL COMMENT '表显里程千米',
    `fuel_percent` TINYINT UNSIGNED NULL COMMENT '油量百分比',
    `battery_percent` TINYINT UNSIGNED NULL COMMENT '电量百分比',
    `front_left_file_id` BIGINT UNSIGNED NOT NULL COMMENT '左前角车辆照片 ID',
    `front_right_file_id` BIGINT UNSIGNED NOT NULL COMMENT '右前角车辆照片 ID',
    `rear_left_file_id` BIGINT UNSIGNED NOT NULL COMMENT '左后角车辆照片 ID',
    `rear_right_file_id` BIGINT UNSIGNED NOT NULL COMMENT '右后角车辆照片 ID',
    `dashboard_file_id` BIGINT UNSIGNED NOT NULL COMMENT '仪表盘照片 ID',
    `confirmation_file_id` BIGINT UNSIGNED NOT NULL COMMENT '客户签字或确认凭证 ID',
    `accessory_checklist` JSON NOT NULL COMMENT '随车物品与车况检查清单',
    `customer_confirmed_at` DATETIME(3) NOT NULL COMMENT '客户确认时间 UTC',
    `reviewer_staff_id` BIGINT UNSIGNED NULL COMMENT '稽核人 ID',
    `review_note` VARCHAR(300) NULL COMMENT '稽核或退回原因',
    `status` TINYINT UNSIGNED NOT NULL DEFAULT 1 COMMENT '1已提交 2稽核通过 3稽核退回',
    `mobile_request_digest` BINARY(32) NULL COMMENT '门店端离线作业请求标识的 SHA-256',
    `is_deleted` TINYINT UNSIGNED NOT NULL DEFAULT 0 COMMENT '是否逻辑删除',
    `gmt_create` DATETIME(3) NOT NULL DEFAULT CURRENT_TIMESTAMP(3) COMMENT '创建时间 UTC',
    `gmt_modified` DATETIME(3) NOT NULL DEFAULT CURRENT_TIMESTAMP(3) ON UPDATE CURRENT_TIMESTAMP(3) COMMENT '修改时间 UTC',
    PRIMARY KEY (`id`),
    UNIQUE KEY uk_tenant_mobile_request (tenant_id, mobile_request_digest),
    UNIQUE KEY uk_tenant_handover_no (tenant_id, handover_no(40)),
    UNIQUE KEY uk_tenant_task_revision (tenant_id, task_id, revision_no),
    KEY idx_tenant_order_type (tenant_id, order_id, is_deleted, handover_type, id),
    KEY idx_tenant_store_status_create (tenant_id, store_id, is_deleted, status, gmt_create, id),
    CONSTRAINT ck_rent_handover_flags CHECK (`is_deleted` IN (0, 1)),
    CONSTRAINT ck_rent_handover_type_status CHECK (handover_type IN (1, 2) AND status BETWEEN 1 AND 3 AND revision_no > 0),
    CONSTRAINT ck_rent_handover_evidence CHECK (front_left_file_id > 0 AND front_right_file_id > 0 AND rear_left_file_id > 0 AND rear_right_file_id > 0 AND dashboard_file_id > 0 AND confirmation_file_id > 0),
    CONSTRAINT ck_rent_handover_energy CHECK ((NOT ISNULL(fuel_percent) OR NOT ISNULL(battery_percent)) AND (ISNULL(fuel_percent) OR fuel_percent <= 100) AND (ISNULL(battery_percent) OR battery_percent <= 100))
) ENGINE = InnoDB DEFAULT CHARACTER SET = utf8mb4 COLLATE = utf8mb4_0900_ai_ci
  COMMENT = '已提交取还车交接凭证，换车和稽核退回可补交版本';

-- 客户端可短期缓存已签发的高熵原码用于弱网展示。服务端仅保留摘要。
-- 门店在线核验角色、租户、任务及有效期，使用条件更新与交接单同事务核销。重签前撤销旧码。
CREATE TABLE IF NOT EXISTS rent_handover_code (
    `id` BIGINT UNSIGNED NOT NULL AUTO_INCREMENT COMMENT '主键 ID',
    `tenant_id` BIGINT UNSIGNED NOT NULL COMMENT '芋道租户 ID',
    `order_id` BIGINT UNSIGNED NOT NULL COMMENT '订单 ID',
    `task_id` BIGINT UNSIGNED NOT NULL COMMENT '取车或还车履约任务 ID',
    `customer_id` BIGINT UNSIGNED NOT NULL COMMENT '订单客户 ID',
    `store_id` BIGINT UNSIGNED NOT NULL COMMENT '可核销门店 ID',
    `code_type` TINYINT UNSIGNED NOT NULL COMMENT '1取车码 2还车码',
    `token_digest` BINARY(32) NOT NULL COMMENT '高熵原码 SHA-256 摘要',
    `issued_at` DATETIME(3) NOT NULL COMMENT '签发时间 UTC',
    `expires_at` DATETIME(3) NOT NULL COMMENT '到期时间 UTC',
    `consumed_at` DATETIME(3) NULL COMMENT '核销时间 UTC',
    `used_handover_id` BIGINT UNSIGNED NULL COMMENT '核销生成的交接单 ID',
    `status` TINYINT UNSIGNED NOT NULL DEFAULT 1 COMMENT '1已发放 2已核销 3已撤销 4已失效',
    `is_deleted` TINYINT UNSIGNED NOT NULL DEFAULT 0 COMMENT '是否逻辑删除',
    `active_order_id` BIGINT UNSIGNED GENERATED ALWAYS AS
        (CASE WHEN status = 1 AND is_deleted = 0 THEN order_id END) STORED COMMENT '有效码占用槽',
    `gmt_create` DATETIME(3) NOT NULL DEFAULT CURRENT_TIMESTAMP(3) COMMENT '创建时间 UTC',
    `gmt_modified` DATETIME(3) NOT NULL DEFAULT CURRENT_TIMESTAMP(3) ON UPDATE CURRENT_TIMESTAMP(3) COMMENT '修改时间 UTC',
    PRIMARY KEY (`id`),
    UNIQUE KEY uk_tenant_token_digest (tenant_id, token_digest),
    UNIQUE KEY uk_tenant_active_order_type (tenant_id, active_order_id, code_type),
    UNIQUE KEY uk_tenant_used_handover_id (tenant_id, used_handover_id),
    KEY idx_tenant_order_create (tenant_id, order_id, is_deleted, code_type, gmt_create DESC, id DESC, status, expires_at),
    KEY idx_status_expires (is_deleted, status, expires_at, id),
    CONSTRAINT ck_rent_handover_code_flags CHECK (is_deleted IN (0, 1)),
    CONSTRAINT ck_rent_handover_code_type_status CHECK (code_type IN (1, 2) AND status BETWEEN 1 AND 4),
    CONSTRAINT ck_rent_handover_code_period CHECK (issued_at < expires_at),
    CONSTRAINT ck_rent_handover_code_consumed CHECK (
        (status = 2 AND NOT ISNULL(consumed_at) AND NOT ISNULL(used_handover_id)
         AND consumed_at >= issued_at AND consumed_at < expires_at)
        OR (status <> 2 AND ISNULL(consumed_at) AND ISNULL(used_handover_id))
    )
) ENGINE = InnoDB DEFAULT CHARACTER SET = utf8mb4 COLLATE = utf8mb4_0900_ai_ci
  COMMENT = '小程序取还车码、有效期及一次性核销记录';

CREATE TABLE IF NOT EXISTS rent_incident (
    `id` BIGINT UNSIGNED NOT NULL AUTO_INCREMENT COMMENT '主键 ID',
    `tenant_id` BIGINT UNSIGNED NOT NULL COMMENT '芋道租户 ID',
    `incident_no` VARCHAR(40) CHARACTER SET ascii COLLATE ascii_bin NOT NULL COMMENT '异常单号',
    `order_id` BIGINT UNSIGNED NOT NULL COMMENT '订单 ID',
    `vehicle_id` BIGINT UNSIGNED NOT NULL COMMENT '事发车辆 ID',
    `customer_id` BIGINT UNSIGNED NOT NULL COMMENT '客户 ID',
    `store_id` BIGINT UNSIGNED NOT NULL COMMENT '处理归属门店 ID',
    `incident_type` TINYINT UNSIGNED NOT NULL COMMENT '1换车 2逾期 3车损 4事故 5库存冲突 6其他',
    `assignee_staff_id` BIGINT UNSIGNED NULL COMMENT '责任处理人 ID',
    `occurred_at` DATETIME(3) NOT NULL COMMENT '事发时间 UTC',
    `deadline_at` DATETIME(3) NULL COMMENT '处理时限 UTC',
    `closed_at` DATETIME(3) NULL COMMENT '结案时间 UTC',
    `liability_note` VARCHAR(500) NULL COMMENT '责任判定',
    `insurance_ref` VARCHAR(120) CHARACTER SET ascii COLLATE ascii_bin NULL COMMENT '第三方保险关联编号',
    `charge_cent` BIGINT UNSIGNED NOT NULL DEFAULT 0 COMMENT '核定费用',
    `description` VARCHAR(1000) NOT NULL COMMENT '异常描述与处置摘要',
    `status` TINYINT UNSIGNED NOT NULL DEFAULT 1 COMMENT '1待处理 2处理中 3已结案 4撤销',
    `is_deleted` TINYINT UNSIGNED NOT NULL DEFAULT 0 COMMENT '是否逻辑删除',
    `gmt_create` DATETIME(3) NOT NULL DEFAULT CURRENT_TIMESTAMP(3) COMMENT '创建时间 UTC',
    `gmt_modified` DATETIME(3) NOT NULL DEFAULT CURRENT_TIMESTAMP(3) ON UPDATE CURRENT_TIMESTAMP(3) COMMENT '修改时间 UTC',
    PRIMARY KEY (`id`),
    UNIQUE KEY uk_tenant_incident_no (tenant_id, incident_no(40)),
    KEY idx_tenant_order_occurred (tenant_id, order_id, is_deleted, occurred_at, id),
    KEY idx_tenant_store_status_deadline (tenant_id, store_id, is_deleted, status, deadline_at, id, incident_type),
    KEY idx_tenant_customer_occurred (tenant_id, customer_id, is_deleted, occurred_at DESC, id DESC),
    CONSTRAINT ck_rent_incident_flags CHECK (`is_deleted` IN (0, 1))
) ENGINE = InnoDB DEFAULT CHARACTER SET = utf8mb4 COLLATE = utf8mb4_0900_ai_ci
  COMMENT = '订单异常、车损、事故与逾期台账';

CREATE TABLE IF NOT EXISTS rent_violation (
    `id` BIGINT UNSIGNED NOT NULL AUTO_INCREMENT COMMENT '主键 ID',
    `tenant_id` BIGINT UNSIGNED NOT NULL COMMENT '芋道租户 ID',
    `violation_no` VARCHAR(40) CHARACTER SET ascii COLLATE ascii_bin NOT NULL COMMENT '平台违章编号',
    `external_ref` VARCHAR(128) CHARACTER SET ascii COLLATE ascii_bin NULL COMMENT '交管凭证编号',
    `vehicle_id` BIGINT UNSIGNED NOT NULL COMMENT '车辆 ID',
    `plate_no` VARCHAR(12) NOT NULL COMMENT '事发时车牌快照',
    `store_id` BIGINT UNSIGNED NOT NULL COMMENT '负责处理门店 ID',
    `order_id` BIGINT UNSIGNED NULL COMMENT '匹配后关联订单 ID',
    `customer_id` BIGINT UNSIGNED NULL COMMENT '确认责任客户 ID',
    `occurred_at` DATETIME(3) NOT NULL COMMENT '违章时间 UTC',
    `deadline_at` DATETIME(3) NULL COMMENT '处理截止 UTC',
    `location_description` VARCHAR(255) NOT NULL COMMENT '违章地点',
    `violation_description` VARCHAR(500) NOT NULL COMMENT '违章事项',
    `evidence_file_id` BIGINT UNSIGNED NULL COMMENT '违章凭证文件 ID',
    `fine_cent` BIGINT UNSIGNED NOT NULL DEFAULT 0 COMMENT '罚款',
    `deduct_cent` BIGINT UNSIGNED NOT NULL DEFAULT 0 COMMENT '押金抵扣金额',
    `status` TINYINT UNSIGNED NOT NULL DEFAULT 1 COMMENT '1待匹配 2待处理 3处理中 4已处理 5撤销',
    `is_deleted` TINYINT UNSIGNED NOT NULL DEFAULT 0 COMMENT '是否逻辑删除',
    `gmt_create` DATETIME(3) NOT NULL DEFAULT CURRENT_TIMESTAMP(3) COMMENT '创建时间 UTC',
    `gmt_modified` DATETIME(3) NOT NULL DEFAULT CURRENT_TIMESTAMP(3) ON UPDATE CURRENT_TIMESTAMP(3) COMMENT '修改时间 UTC',
    PRIMARY KEY (`id`),
    UNIQUE KEY uk_tenant_violation_no (tenant_id, violation_no(40)),
    KEY idx_tenant_order_occurred (tenant_id, order_id, is_deleted, occurred_at DESC, id DESC),
    KEY idx_tenant_plate_occurred (tenant_id, plate_no(12), is_deleted, occurred_at DESC, id DESC, vehicle_id, order_id, status),
    KEY idx_tenant_customer_occurred (tenant_id, customer_id, is_deleted, occurred_at DESC, id DESC, status),
    KEY idx_tenant_store_status_deadline (tenant_id, store_id, is_deleted, status, deadline_at, id),
    CONSTRAINT ck_rent_violation_flags CHECK (`is_deleted` IN (0, 1)),
    CONSTRAINT ck_rent_violation_customer CHECK (ISNULL(customer_id) OR NOT ISNULL(order_id))
) ENGINE = InnoDB DEFAULT CHARACTER SET = utf8mb4 COLLATE = utf8mb4_0900_ai_ci
  COMMENT = '交通违章录入、订单匹配及客户处理';

-- M5 财务、押金、结算、退款与对账
-- 原路退款使用原支付单和原资金明细。批准及提交时锁定原支付明细，统计占用中的退款，防止超退。
-- 业务服务在同一事务落资金流水、状态和回调处理结果。每个资金动作以来源与行号防重。
-- 记账流水采用反向行冲正。交易服务账号对 fin_fund_ledger 仅拥有查询和新增权限。
CREATE TABLE IF NOT EXISTS fin_payment (
    `id` BIGINT UNSIGNED NOT NULL AUTO_INCREMENT COMMENT '主键 ID',
    `tenant_id` BIGINT UNSIGNED NOT NULL COMMENT '芋道租户 ID',
    `payment_no` VARCHAR(40) CHARACTER SET ascii COLLATE ascii_bin NOT NULL COMMENT '平台支付单号',
    `order_id` BIGINT UNSIGNED NOT NULL COMMENT '原始租赁订单 ID',
    `store_id` BIGINT UNSIGNED NOT NULL COMMENT '收款归属门店 ID',
    `change_id` BIGINT UNSIGNED NULL COMMENT '差额变更单 ID',
    `settlement_revision_id` BIGINT UNSIGNED NULL COMMENT '结算版本 ID',
    `provider_account_id` BIGINT UNSIGNED NOT NULL COMMENT '收款渠道或门店线下收款账号 ID',
    `provider_trade_no` VARCHAR(96) CHARACTER SET ascii COLLATE ascii_bin NULL COMMENT '渠道支付流水号',
    `provider_payer_digest` BINARY(32) NULL COMMENT '原付款人渠道标识指纹',
    `offline_evidence_file_id` BIGINT UNSIGNED NULL COMMENT '门店线下收款凭证 ID',
    `recorded_by_staff_id` BIGINT UNSIGNED NULL COMMENT '线下收款登记员工 ID',
    `payment_method` TINYINT UNSIGNED NOT NULL COMMENT '1小程序支付 2扫码支付 3线下收款 4信用授权扣款',
    `amount_cent` BIGINT UNSIGNED NOT NULL COMMENT '支付请求总额',
    `currency_code` CHAR(3) CHARACTER SET ascii COLLATE ascii_bin NOT NULL DEFAULT 'CNY' COMMENT 'ISO 4217 币种',
    `paid_at` DATETIME(3) NULL COMMENT '渠道确认收款 UTC',
    `expire_at` DATETIME(3) NULL COMMENT '支付请求失效 UTC',
    `status` TINYINT UNSIGNED NOT NULL DEFAULT 1 COMMENT '1待支付 2支付中 3已支付 4失败 5关闭',
    `is_deleted` TINYINT UNSIGNED NOT NULL DEFAULT 0 COMMENT '是否逻辑删除',
    `gmt_create` DATETIME(3) NOT NULL DEFAULT CURRENT_TIMESTAMP(3) COMMENT '创建时间 UTC',
    `gmt_modified` DATETIME(3) NOT NULL DEFAULT CURRENT_TIMESTAMP(3) ON UPDATE CURRENT_TIMESTAMP(3) COMMENT '修改时间 UTC',
    `pay_order_id` BIGINT NULL COMMENT '原生渠道支付 pay_order.id',
    UNIQUE KEY uk_tenant_pay_order_id (tenant_id, pay_order_id),
    PRIMARY KEY (`id`),
    UNIQUE KEY uk_tenant_payment_no (tenant_id, payment_no(40)),
    UNIQUE KEY uk_tenant_provider_trade_no (tenant_id, provider_account_id, provider_trade_no(96)),
    KEY idx_tenant_order_create (tenant_id, order_id, is_deleted, gmt_create DESC, id DESC, amount_cent, status),
    KEY idx_tenant_store_paid_at (tenant_id, store_id, is_deleted, status, paid_at, id, amount_cent),
    CONSTRAINT ck_fin_payment_flags CHECK (`is_deleted` IN (0, 1)),
    CONSTRAINT ck_fin_payment_paid CHECK (status <> 3 OR NOT ISNULL(paid_at)),
    CONSTRAINT ck_fin_payment_offline CHECK (payment_method <> 3 OR (NOT ISNULL(offline_evidence_file_id) AND NOT ISNULL(recorded_by_staff_id)))
) ENGINE = InnoDB DEFAULT CHARACTER SET = utf8mb4 COLLATE = utf8mb4_0900_ai_ci
  COMMENT = '支付单，支持微信、信用收款和门店线下收款登记';

CREATE TABLE IF NOT EXISTS fin_payment_item (
    `id` BIGINT UNSIGNED NOT NULL AUTO_INCREMENT COMMENT '主键 ID',
    `tenant_id` BIGINT UNSIGNED NOT NULL COMMENT '芋道租户 ID',
    `payment_id` BIGINT UNSIGNED NOT NULL COMMENT '支付单 ID',
    `line_no` SMALLINT UNSIGNED NOT NULL COMMENT '单内行号',
    `account_type` TINYINT UNSIGNED NOT NULL COMMENT '1租赁款 2增值服务 3租车押金 4违章押金',
    `deposit_id` BIGINT UNSIGNED NULL COMMENT '押金类型对应的押金单 ID',
    `order_item_id` BIGINT UNSIGNED NULL COMMENT '原费用项 ID',
    `amount_cent` BIGINT UNSIGNED NOT NULL COMMENT '支付分账金额',
    `is_deleted` TINYINT UNSIGNED NOT NULL DEFAULT 0 COMMENT '是否逻辑删除',
    `gmt_create` DATETIME(3) NOT NULL DEFAULT CURRENT_TIMESTAMP(3) COMMENT '创建时间 UTC',
    `gmt_modified` DATETIME(3) NOT NULL DEFAULT CURRENT_TIMESTAMP(3) ON UPDATE CURRENT_TIMESTAMP(3) COMMENT '修改时间 UTC',
    PRIMARY KEY (`id`),
    UNIQUE KEY uk_tenant_payment_line (tenant_id, payment_id, line_no),
    KEY idx_tenant_deposit_id (tenant_id, deposit_id, is_deleted, payment_id, id),
    CONSTRAINT ck_fin_payment_item_flags CHECK (`is_deleted` IN (0, 1)),
    CONSTRAINT ck_fin_payment_item_account CHECK ((account_type IN (1, 2) AND ISNULL(deposit_id)) OR (account_type IN (3, 4) AND NOT ISNULL(deposit_id)))
) ENGINE = InnoDB DEFAULT CHARACTER SET = utf8mb4 COLLATE = utf8mb4_0900_ai_ci
  COMMENT = '一笔支付中的租赁款、增值服务及不同押金组成';

CREATE TABLE IF NOT EXISTS fin_deposit (
    `id` BIGINT UNSIGNED NOT NULL AUTO_INCREMENT COMMENT '主键 ID',
    `tenant_id` BIGINT UNSIGNED NOT NULL COMMENT '芋道租户 ID',
    `deposit_no` VARCHAR(40) CHARACTER SET ascii COLLATE ascii_bin NOT NULL COMMENT '押金单号',
    `order_id` BIGINT UNSIGNED NOT NULL COMMENT '订单 ID',
    `store_id` BIGINT UNSIGNED NOT NULL COMMENT '管理门店 ID',
    `credit_eval_id` BIGINT UNSIGNED NULL COMMENT '免押评估 ID',
    `deposit_type` TINYINT UNSIGNED NOT NULL COMMENT '1租车押金 2违章押金',
    `deposit_mode` TINYINT UNSIGNED NOT NULL COMMENT '1实收 2信用免押 3免押券',
    `amount_cent` BIGINT UNSIGNED NOT NULL COMMENT '当前应收或授权额度',
    `status` TINYINT UNSIGNED NOT NULL DEFAULT 1 COMMENT '1待收取或授权 2已收或已授权 3待退解 4已清退 5已抵扣 6失败或关闭',
    `released_at` DATETIME(3) NULL COMMENT '退还或信用解冻完成时间 UTC',
    `is_deleted` TINYINT UNSIGNED NOT NULL DEFAULT 0 COMMENT '是否逻辑删除',
    `gmt_create` DATETIME(3) NOT NULL DEFAULT CURRENT_TIMESTAMP(3) COMMENT '创建时间 UTC',
    `gmt_modified` DATETIME(3) NOT NULL DEFAULT CURRENT_TIMESTAMP(3) ON UPDATE CURRENT_TIMESTAMP(3) COMMENT '修改时间 UTC',
    PRIMARY KEY (`id`),
    UNIQUE KEY uk_tenant_deposit_no (tenant_id, deposit_no(40)),
    UNIQUE KEY uk_tenant_order_type (tenant_id, order_id, deposit_type),
    KEY idx_tenant_store_status_create (tenant_id, store_id, is_deleted, status, gmt_create, id, amount_cent),
    CONSTRAINT ck_fin_deposit_flags CHECK (`is_deleted` IN (0, 1)),
    CONSTRAINT ck_fin_deposit_mode CHECK (deposit_mode <> 2 OR NOT ISNULL(credit_eval_id))
) ENGINE = InnoDB DEFAULT CHARACTER SET = utf8mb4 COLLATE = utf8mb4_0900_ai_ci
  COMMENT = '租车押金、违章押金或信用免押额度的状态台账';

CREATE TABLE IF NOT EXISTS fin_deposit_action (
    `id` BIGINT UNSIGNED NOT NULL AUTO_INCREMENT COMMENT '主键 ID',
    `tenant_id` BIGINT UNSIGNED NOT NULL COMMENT '芋道租户 ID',
    `action_no` VARCHAR(40) CHARACTER SET ascii COLLATE ascii_bin NOT NULL COMMENT '押金动作编号',
    `deposit_id` BIGINT UNSIGNED NOT NULL COMMENT '押金单 ID',
    `action_type` TINYINT UNSIGNED NOT NULL COMMENT '1收取 2信用授权 3解冻 4扣款 5退还',
    `source_kind` TINYINT UNSIGNED NULL COMMENT '1异常事件 2违章',
    `source_id` BIGINT UNSIGNED NULL COMMENT '扣款来源单据 ID',
    `evidence_file_id` BIGINT UNSIGNED NULL COMMENT '扣款凭证 ID',
    `refund_id` BIGINT UNSIGNED NULL COMMENT '原路退还时的退款单 ID',
    `provider_account_id` BIGINT UNSIGNED NULL COMMENT '信用或支付渠道账号 ID',
    `provider_ref` VARCHAR(128) CHARACTER SET ascii COLLATE ascii_bin NULL COMMENT '渠道授权、解冻或扣款编号',
    `amount_cent` BIGINT UNSIGNED NOT NULL COMMENT '本次动作金额',
    `operated_at` DATETIME(3) NULL COMMENT '实际执行时间 UTC',
    `status` TINYINT UNSIGNED NOT NULL DEFAULT 1 COMMENT '1待审批 2待执行 3已执行 4失败或拒绝',
    `is_deleted` TINYINT UNSIGNED NOT NULL DEFAULT 0 COMMENT '是否逻辑删除',
    `gmt_create` DATETIME(3) NOT NULL DEFAULT CURRENT_TIMESTAMP(3) COMMENT '创建时间 UTC',
    `gmt_modified` DATETIME(3) NOT NULL DEFAULT CURRENT_TIMESTAMP(3) ON UPDATE CURRENT_TIMESTAMP(3) COMMENT '修改时间 UTC',
    PRIMARY KEY (`id`),
    UNIQUE KEY uk_tenant_action_no (tenant_id, action_no(40)),
    UNIQUE KEY uk_tenant_provider_ref (tenant_id, provider_account_id, action_type, provider_ref(128)),
    KEY idx_tenant_deposit_create (tenant_id, deposit_id, is_deleted, gmt_create, id, action_type, status, amount_cent),
    KEY idx_tenant_action_source (tenant_id, source_kind, source_id, is_deleted, id),
    CONSTRAINT ck_fin_deposit_action_flags CHECK (`is_deleted` IN (0, 1)),
    CONSTRAINT ck_fin_deposit_action_deduction CHECK (action_type <> 4 OR (NOT ISNULL(source_kind) AND source_kind IN (1, 2) AND NOT ISNULL(source_id) AND NOT ISNULL(evidence_file_id)))
) ENGINE = InnoDB DEFAULT CHARACTER SET = utf8mb4 COLLATE = utf8mb4_0900_ai_ci
  COMMENT = '押金收取、免押授权、扣款、解冻和退还明细';

CREATE TABLE IF NOT EXISTS fin_deposit_dispute (
    `id` BIGINT UNSIGNED NOT NULL AUTO_INCREMENT COMMENT '主键 ID',
    `tenant_id` BIGINT UNSIGNED NOT NULL COMMENT '芋道租户 ID',
    `deposit_action_id` BIGINT UNSIGNED NOT NULL COMMENT '押金扣款动作 ID',
    `customer_id` BIGINT UNSIGNED NOT NULL COMMENT '发起申诉的客户 ID',
    `assignee_staff_id` BIGINT UNSIGNED NULL COMMENT '处理员工 ID',
    `description` VARCHAR(1000) NOT NULL COMMENT '申诉内容',
    `resolution` VARCHAR(1000) NULL COMMENT '处理结论',
    `refund_id` BIGINT UNSIGNED NULL COMMENT '申诉后补退时的退款单 ID',
    `status` TINYINT UNSIGNED NOT NULL DEFAULT 1 COMMENT '1待受理 2处理中 3已结案',
    `is_deleted` TINYINT UNSIGNED NOT NULL DEFAULT 0 COMMENT '是否逻辑删除',
    `gmt_create` DATETIME(3) NOT NULL DEFAULT CURRENT_TIMESTAMP(3) COMMENT '创建时间 UTC',
    `gmt_modified` DATETIME(3) NOT NULL DEFAULT CURRENT_TIMESTAMP(3) ON UPDATE CURRENT_TIMESTAMP(3) COMMENT '修改时间 UTC',
    PRIMARY KEY (`id`),
    KEY idx_tenant_deposit_action (tenant_id, deposit_action_id, is_deleted, gmt_create, id),
    KEY idx_tenant_customer_create (tenant_id, customer_id, is_deleted, gmt_create, id),
    CONSTRAINT ck_fin_deposit_dispute_flags CHECK (`is_deleted` IN (0, 1))
) ENGINE = InnoDB DEFAULT CHARACTER SET = utf8mb4 COLLATE = utf8mb4_0900_ai_ci
  COMMENT = '押金扣款申诉记录和处理证据';

CREATE TABLE IF NOT EXISTS fin_settlement (
    `id` BIGINT UNSIGNED NOT NULL AUTO_INCREMENT COMMENT '主键 ID',
    `tenant_id` BIGINT UNSIGNED NOT NULL COMMENT '芋道租户 ID',
    `settlement_no` VARCHAR(40) CHARACTER SET ascii COLLATE ascii_bin NOT NULL COMMENT '结算单号',
    `order_id` BIGINT UNSIGNED NOT NULL COMMENT '订单 ID',
    `store_id` BIGINT UNSIGNED NOT NULL COMMENT '结算门店 ID',
    `current_revision_no` INT UNSIGNED NOT NULL DEFAULT 1 COMMENT '当前有效结算版本',
    `status` TINYINT UNSIGNED NOT NULL DEFAULT 1 COMMENT '1待确认 2待补退 3已结清 4撤销',
    `settled_at` DATETIME(3) NULL COMMENT '结清时间 UTC',
    `is_deleted` TINYINT UNSIGNED NOT NULL DEFAULT 0 COMMENT '是否逻辑删除',
    `gmt_create` DATETIME(3) NOT NULL DEFAULT CURRENT_TIMESTAMP(3) COMMENT '创建时间 UTC',
    `gmt_modified` DATETIME(3) NOT NULL DEFAULT CURRENT_TIMESTAMP(3) ON UPDATE CURRENT_TIMESTAMP(3) COMMENT '修改时间 UTC',
    PRIMARY KEY (`id`),
    UNIQUE KEY uk_tenant_settlement_no (tenant_id, settlement_no(40)),
    UNIQUE KEY uk_tenant_order_id (tenant_id, order_id),
    KEY idx_tenant_store_status_create (tenant_id, store_id, is_deleted, status, gmt_create, id),
    CONSTRAINT ck_fin_settlement_flags CHECK (`is_deleted` IN (0, 1))
) ENGINE = InnoDB DEFAULT CHARACTER SET = utf8mb4 COLLATE = utf8mb4_0900_ai_ci
  COMMENT = '订单结算主单，一笔订单对应一张结算主单';

CREATE TABLE IF NOT EXISTS fin_settlement_revision (
    `id` BIGINT UNSIGNED NOT NULL AUTO_INCREMENT COMMENT '主键 ID',
    `tenant_id` BIGINT UNSIGNED NOT NULL COMMENT '芋道租户 ID',
    `settlement_id` BIGINT UNSIGNED NOT NULL COMMENT '结算主单 ID',
    `revision_no` INT UNSIGNED NOT NULL COMMENT '结算版本号',
    `order_revision_no` INT UNSIGNED NOT NULL COMMENT '依据的订单费用版本号',
    `rent_cent` BIGINT UNSIGNED NOT NULL COMMENT '结算租金',
    `extra_fee_cent` BIGINT UNSIGNED NOT NULL DEFAULT 0 COMMENT '附加费合计',
    `discount_cent` BIGINT UNSIGNED NOT NULL DEFAULT 0 COMMENT '优惠合计',
    `receivable_cent` BIGINT UNSIGNED NOT NULL COMMENT '应收金额',
    `paid_cent` BIGINT UNSIGNED NOT NULL COMMENT '已收租赁款，扣除已退部分',
    `difference_cent` BIGINT NOT NULL COMMENT '应收与已收差额，正补收负退款',
    `currency_code` CHAR(3) CHARACTER SET ascii COLLATE ascii_bin NOT NULL DEFAULT 'CNY' COMMENT 'ISO 4217 币种',
    `amount_snapshot` JSON NOT NULL COMMENT '附加费用、优惠分摊与已收流水引用',
    `is_deleted` TINYINT UNSIGNED NOT NULL DEFAULT 0 COMMENT '是否逻辑删除',
    `gmt_create` DATETIME(3) NOT NULL DEFAULT CURRENT_TIMESTAMP(3) COMMENT '创建时间 UTC',
    `gmt_modified` DATETIME(3) NOT NULL DEFAULT CURRENT_TIMESTAMP(3) COMMENT '修改时间 UTC',
    PRIMARY KEY (`id`),
    UNIQUE KEY uk_tenant_settlement_revision (tenant_id, settlement_id, revision_no),
    CONSTRAINT ck_fin_settlement_revision_flags CHECK (`is_deleted` = 0),
    CONSTRAINT ck_fin_settlement_revision_receivable CHECK (CAST(receivable_cent AS DECIMAL(22,0)) + discount_cent = CAST(rent_cent AS DECIMAL(22,0)) + extra_fee_cent),
    CONSTRAINT ck_fin_settlement_revision_difference CHECK (CAST(receivable_cent AS DECIMAL(22,0)) - CAST(paid_cent AS DECIMAL(22,0)) = difference_cent)
) ENGINE = InnoDB DEFAULT CHARACTER SET = utf8mb4 COLLATE = utf8mb4_0900_ai_ci
  COMMENT = '历次结算金额及复算快照，仅追加';

CREATE TABLE IF NOT EXISTS fin_refund (
    `id` BIGINT UNSIGNED NOT NULL AUTO_INCREMENT COMMENT '主键 ID',
    `tenant_id` BIGINT UNSIGNED NOT NULL COMMENT '芋道租户 ID',
    `refund_no` VARCHAR(40) CHARACTER SET ascii COLLATE ascii_bin NOT NULL COMMENT '内部退款单号及渠道幂等请求号',
    `payment_id` BIGINT UNSIGNED NOT NULL COMMENT '需原路退回的原支付单 ID',
    `order_id` BIGINT UNSIGNED NOT NULL COMMENT '订单 ID',
    `store_id` BIGINT UNSIGNED NOT NULL COMMENT '退款归属门店 ID',
    `change_id` BIGINT UNSIGNED NULL COMMENT '关联差额变更单 ID',
    `settlement_revision_id` BIGINT UNSIGNED NULL COMMENT '关联结算修订版本 ID',
    `provider_account_id` BIGINT UNSIGNED NOT NULL COMMENT '原支付渠道账号 ID',
    `provider_ref` VARCHAR(96) CHARACTER SET ascii COLLATE ascii_bin NULL COMMENT '渠道退款流水号',
    `applicant_staff_id` BIGINT UNSIGNED NULL COMMENT '门店或后台申请人 ID',
    `evidence_file_id` BIGINT UNSIGNED NULL COMMENT '渠道退款到账或线下原路退款凭证 ID',
    `refund_cent` BIGINT UNSIGNED NOT NULL COMMENT '退款金额',
    `currency_code` CHAR(3) CHARACTER SET ascii COLLATE ascii_bin NOT NULL DEFAULT 'CNY' COMMENT 'ISO 4217 币种',
    `reason` VARCHAR(500) NOT NULL COMMENT '退款原因',
    `next_retry_at` DATETIME(3) NULL COMMENT '重试计划 UTC',
    `refunded_at` DATETIME(3) NULL COMMENT '实际到账确认 UTC',
    `status` TINYINT UNSIGNED NOT NULL DEFAULT 1 COMMENT '1待审批 2已批准 3退款中 4成功 5失败待重试 6拒绝或关闭',
    `is_deleted` TINYINT UNSIGNED NOT NULL DEFAULT 0 COMMENT '是否逻辑删除',
    `gmt_create` DATETIME(3) NOT NULL DEFAULT CURRENT_TIMESTAMP(3) COMMENT '创建时间 UTC',
    `gmt_modified` DATETIME(3) NOT NULL DEFAULT CURRENT_TIMESTAMP(3) ON UPDATE CURRENT_TIMESTAMP(3) COMMENT '修改时间 UTC',
    `pay_refund_id` BIGINT NULL COMMENT '原生渠道退款 pay_refund.id',
    UNIQUE KEY uk_tenant_pay_refund_id (tenant_id, pay_refund_id),
    PRIMARY KEY (`id`),
    UNIQUE KEY uk_tenant_refund_no (tenant_id, refund_no(40)),
    UNIQUE KEY uk_tenant_provider_ref (tenant_id, provider_account_id, provider_ref(96)),
    KEY idx_tenant_payment_create (tenant_id, payment_id, is_deleted, gmt_create, id, status, refund_cent),
    KEY idx_tenant_order_create (tenant_id, order_id, is_deleted, gmt_create, id, status, refund_cent),
    KEY idx_tenant_store_status_create (tenant_id, store_id, is_deleted, status, gmt_create, id, order_id, refund_cent),
    KEY idx_tenant_status_retry (tenant_id, is_deleted, status, next_retry_at, id),
    CONSTRAINT ck_fin_refund_flags CHECK (`is_deleted` IN (0, 1)),
    CONSTRAINT ck_fin_refund_amount CHECK (refund_cent > 0),
    CONSTRAINT ck_fin_refund_refunded CHECK (status <> 4 OR NOT ISNULL(refunded_at))
) ENGINE = InnoDB DEFAULT CHARACTER SET = utf8mb4 COLLATE = utf8mb4_0900_ai_ci
  COMMENT = '部分或全额原路退款申请、渠道结果和到账凭证';

CREATE TABLE IF NOT EXISTS fin_refund_item (
    `id` BIGINT UNSIGNED NOT NULL AUTO_INCREMENT COMMENT '主键 ID',
    `tenant_id` BIGINT UNSIGNED NOT NULL COMMENT '芋道租户 ID',
    `refund_id` BIGINT UNSIGNED NOT NULL COMMENT '退款单 ID',
    `payment_item_id` BIGINT UNSIGNED NOT NULL COMMENT '原支付分账明细 ID',
    `refund_cent` BIGINT UNSIGNED NOT NULL COMMENT '该资金科目的退款金额',
    `is_deleted` TINYINT UNSIGNED NOT NULL DEFAULT 0 COMMENT '是否逻辑删除',
    `gmt_create` DATETIME(3) NOT NULL DEFAULT CURRENT_TIMESTAMP(3) COMMENT '创建时间 UTC',
    `gmt_modified` DATETIME(3) NOT NULL DEFAULT CURRENT_TIMESTAMP(3) ON UPDATE CURRENT_TIMESTAMP(3) COMMENT '修改时间 UTC',
    PRIMARY KEY (`id`),
    UNIQUE KEY uk_tenant_refund_payment_item (tenant_id, refund_id, payment_item_id),
    KEY idx_tenant_payment_item (tenant_id, payment_item_id, is_deleted, refund_id, refund_cent),
    CONSTRAINT ck_fin_refund_item_flags CHECK (`is_deleted` IN (0, 1)),
    CONSTRAINT ck_fin_refund_item_amount CHECK (refund_cent > 0)
) ENGINE = InnoDB DEFAULT CHARACTER SET = utf8mb4 COLLATE = utf8mb4_0900_ai_ci
  COMMENT = '退款与原支付分账明细的分配关系';

CREATE TABLE IF NOT EXISTS fin_approval_log (
    `id` BIGINT UNSIGNED NOT NULL AUTO_INCREMENT COMMENT '主键 ID',
    `tenant_id` BIGINT UNSIGNED NOT NULL COMMENT '芋道租户 ID',
    `object_type` TINYINT UNSIGNED NOT NULL COMMENT '1退款单 2押金动作',
    `object_id` BIGINT UNSIGNED NOT NULL COMMENT '审批业务单 ID',
    `stage_no` SMALLINT UNSIGNED NOT NULL COMMENT '审批阶段，门店初审和财务复核递增',
    `decision_no` SMALLINT UNSIGNED NOT NULL COMMENT '同一申请各阶段共用的审批轮次',
    `applicant_staff_id` BIGINT UNSIGNED NULL COMMENT '原申请人 ID',
    `reviewer_staff_id` BIGINT UNSIGNED NOT NULL COMMENT '审批人 ID',
    `decision` TINYINT UNSIGNED NOT NULL COMMENT '1通过 2驳回 3退回',
    `approval_digest` BINARY(32) NULL COMMENT '一次性审批授权令牌指纹',
    `valid_until` DATETIME(3) NULL COMMENT '审批授权令牌失效 UTC',
    `reason` VARCHAR(500) NULL COMMENT '审核意见',
    `is_deleted` TINYINT UNSIGNED NOT NULL DEFAULT 0 COMMENT '是否逻辑删除',
    `gmt_create` DATETIME(3) NOT NULL DEFAULT CURRENT_TIMESTAMP(3) COMMENT '创建时间 UTC',
    `gmt_modified` DATETIME(3) NOT NULL DEFAULT CURRENT_TIMESTAMP(3) COMMENT '修改时间 UTC',
    PRIMARY KEY (`id`),
    UNIQUE KEY uk_tenant_object_decision (tenant_id, object_type, object_id, stage_no, decision_no),
    UNIQUE KEY uk_tenant_round_reviewer (tenant_id, object_type, object_id, decision_no, reviewer_staff_id),
    UNIQUE KEY uk_tenant_approval_digest (tenant_id, approval_digest),
    CONSTRAINT ck_fin_approval_log_flags CHECK (`is_deleted` = 0),
    CONSTRAINT ck_fin_approval_log_reviewer CHECK (applicant_staff_id <> reviewer_staff_id),
    CONSTRAINT ck_fin_approval_log_decision CHECK (decision BETWEEN 1 AND 3)
) ENGINE = InnoDB DEFAULT CHARACTER SET = utf8mb4 COLLATE = utf8mb4_0900_ai_ci
  COMMENT = '退款、退押与扣款等资金审批复核流水，仅追加';

CREATE TABLE IF NOT EXISTS fin_fund_ledger (
    `id` BIGINT UNSIGNED NOT NULL AUTO_INCREMENT COMMENT '主键 ID',
    `tenant_id` BIGINT UNSIGNED NOT NULL COMMENT '芋道租户 ID',
    `ledger_no` VARCHAR(40) CHARACTER SET ascii COLLATE ascii_bin NOT NULL COMMENT '资金流水编号',
    `store_id` BIGINT UNSIGNED NOT NULL COMMENT '归属门店 ID',
    `order_id` BIGINT UNSIGNED NOT NULL COMMENT '订单 ID',
    `provider_account_id` BIGINT UNSIGNED NULL COMMENT '渠道或银行账号 ID',
    `source_type` TINYINT UNSIGNED NOT NULL COMMENT '1支付 2退款 3押金动作 4渠道分账 5冲正',
    `source_id` BIGINT UNSIGNED NOT NULL COMMENT '来源业务单 ID',
    `source_line_no` SMALLINT UNSIGNED NOT NULL COMMENT '来源分录行号',
    `reversal_ledger_id` BIGINT UNSIGNED NULL COMMENT '被全额冲正的原分录 ID',
    `account_type` TINYINT UNSIGNED NOT NULL COMMENT '1租赁款 2增值服务 3租车押金 4违章押金 5渠道分账',
    `direction` TINYINT UNSIGNED NOT NULL COMMENT '1流入 2流出',
    `amount_cent` BIGINT UNSIGNED NOT NULL COMMENT '资金流水绝对金额',
    `currency_code` CHAR(3) CHARACTER SET ascii COLLATE ascii_bin NOT NULL DEFAULT 'CNY' COMMENT 'ISO 4217 币种',
    `booked_at` DATETIME(3) NOT NULL COMMENT '记账时间 UTC',
    `is_deleted` TINYINT UNSIGNED NOT NULL DEFAULT 0 COMMENT '是否逻辑删除',
    `gmt_create` DATETIME(3) NOT NULL DEFAULT CURRENT_TIMESTAMP(3) COMMENT '创建时间 UTC',
    `gmt_modified` DATETIME(3) NOT NULL DEFAULT CURRENT_TIMESTAMP(3) COMMENT '修改时间 UTC',
    PRIMARY KEY (`id`),
    UNIQUE KEY uk_tenant_ledger_no (tenant_id, ledger_no(40)),
    UNIQUE KEY uk_tenant_source_line (tenant_id, source_type, source_id, source_line_no),
    UNIQUE KEY uk_tenant_reversal_ledger (tenant_id, reversal_ledger_id),
    KEY idx_tenant_store_booked_at (tenant_id, store_id, booked_at, id, account_type, direction, amount_cent, currency_code),
    KEY idx_tenant_provider_booked_at (tenant_id, provider_account_id, booked_at, id, account_type, direction, amount_cent, currency_code),
    KEY idx_tenant_order_booked_at (tenant_id, order_id, booked_at, id),
    CONSTRAINT ck_fin_fund_ledger_flags CHECK (`is_deleted` = 0),
    CONSTRAINT ck_fin_fund_ledger_direction CHECK (direction BETWEEN 1 AND 2),
    CONSTRAINT ck_fin_fund_ledger_amount CHECK (amount_cent > 0),
    CONSTRAINT ck_fin_fund_ledger_reversal CHECK ((source_type = 5 AND NOT ISNULL(reversal_ledger_id)) OR (source_type <> 5 AND ISNULL(reversal_ledger_id)))
) ENGINE = InnoDB DEFAULT CHARACTER SET = utf8mb4 COLLATE = utf8mb4_0900_ai_ci
  COMMENT = '收退款、押金、扣款、渠道分账和冲正流水，仅追加';

CREATE TABLE IF NOT EXISTS fin_recon_batch (
    `id` BIGINT UNSIGNED NOT NULL AUTO_INCREMENT COMMENT '主键 ID',
    `tenant_id` BIGINT UNSIGNED NOT NULL COMMENT '芋道租户 ID',
    `provider_account_id` BIGINT UNSIGNED NOT NULL COMMENT '对账账号 ID',
    `batch_no` VARCHAR(40) CHARACTER SET ascii COLLATE ascii_bin NOT NULL COMMENT '对账批次号',
    `bill_date` DATE NOT NULL COMMENT '账单日，按渠道账单时区',
    `bill_type` TINYINT UNSIGNED NOT NULL COMMENT '1交易账单 2资金结算账单 3银行到账账单',
    `source_file_id` BIGINT UNSIGNED NOT NULL COMMENT '原始账单文件 ID',
    `imported_count` INT UNSIGNED NOT NULL DEFAULT 0 COMMENT '导入流水笔数',
    `mismatch_count` INT UNSIGNED NOT NULL DEFAULT 0 COMMENT '差异笔数',
    `status` TINYINT UNSIGNED NOT NULL DEFAULT 1 COMMENT '1待导入 2已解析 3已匹配 4存在差异 5失败',
    `is_deleted` TINYINT UNSIGNED NOT NULL DEFAULT 0 COMMENT '是否逻辑删除',
    `gmt_create` DATETIME(3) NOT NULL DEFAULT CURRENT_TIMESTAMP(3) COMMENT '创建时间 UTC',
    `gmt_modified` DATETIME(3) NOT NULL DEFAULT CURRENT_TIMESTAMP(3) ON UPDATE CURRENT_TIMESTAMP(3) COMMENT '修改时间 UTC',
    PRIMARY KEY (`id`),
    UNIQUE KEY uk_tenant_batch_no (tenant_id, batch_no(40)),
    UNIQUE KEY uk_tenant_provider_date_type (tenant_id, provider_account_id, bill_date, bill_type),
    CONSTRAINT ck_fin_recon_batch_flags CHECK (`is_deleted` IN (0, 1))
) ENGINE = InnoDB DEFAULT CHARACTER SET = utf8mb4 COLLATE = utf8mb4_0900_ai_ci
  COMMENT = '平台、支付渠道与银行对账批次';

CREATE TABLE IF NOT EXISTS fin_recon_entry (
    `id` BIGINT UNSIGNED NOT NULL AUTO_INCREMENT COMMENT '主键 ID',
    `tenant_id` BIGINT UNSIGNED NOT NULL COMMENT '芋道租户 ID',
    `batch_id` BIGINT UNSIGNED NOT NULL COMMENT '对账批次 ID',
    `row_no` INT UNSIGNED NOT NULL COMMENT '源账单行号',
    `provider_trade_no` VARCHAR(128) CHARACTER SET ascii COLLATE ascii_bin NULL COMMENT '三方支付或银行账单参考号',
    `order_id` BIGINT UNSIGNED NULL COMMENT '匹配订单 ID',
    `ledger_id` BIGINT UNSIGNED NULL COMMENT '匹配平台资金流水 ID',
    `provider_cent` BIGINT NOT NULL COMMENT '支付渠道资金变动金额，带符号',
    `bank_cent` BIGINT NULL COMMENT '银行到账金额，带符号',
    `platform_cent` BIGINT NULL COMMENT '平台应记金额，带符号',
    `currency_code` CHAR(3) CHARACTER SET ascii COLLATE ascii_bin NOT NULL DEFAULT 'CNY' COMMENT 'ISO 4217 币种',
    `trade_at` DATETIME(3) NULL COMMENT '交易发生 UTC',
    `match_status` TINYINT UNSIGNED NOT NULL DEFAULT 1 COMMENT '1待匹配 2一致 3有差异',
    `is_deleted` TINYINT UNSIGNED NOT NULL DEFAULT 0 COMMENT '是否逻辑删除',
    `gmt_create` DATETIME(3) NOT NULL DEFAULT CURRENT_TIMESTAMP(3) COMMENT '创建时间 UTC',
    `gmt_modified` DATETIME(3) NOT NULL DEFAULT CURRENT_TIMESTAMP(3) ON UPDATE CURRENT_TIMESTAMP(3) COMMENT '修改时间 UTC',
    PRIMARY KEY (`id`),
    UNIQUE KEY uk_tenant_batch_row (tenant_id, batch_id, row_no),
    KEY idx_tenant_ledger_id (tenant_id, ledger_id, is_deleted, batch_id, id),
    KEY idx_tenant_batch_match_status (tenant_id, batch_id, is_deleted, match_status, id),
    CONSTRAINT ck_fin_recon_entry_flags CHECK (`is_deleted` IN (0, 1))
) ENGINE = InnoDB DEFAULT CHARACTER SET = utf8mb4 COLLATE = utf8mb4_0900_ai_ci
  COMMENT = '对账文件流水及订单支付归集';

CREATE TABLE IF NOT EXISTS fin_recon_difference (
    `id` BIGINT UNSIGNED NOT NULL AUTO_INCREMENT COMMENT '主键 ID',
    `tenant_id` BIGINT UNSIGNED NOT NULL COMMENT '芋道租户 ID',
    `batch_id` BIGINT UNSIGNED NOT NULL COMMENT '对账批次 ID',
    `entry_id` BIGINT UNSIGNED NOT NULL COMMENT '对账流水 ID',
    `store_id` BIGINT UNSIGNED NULL COMMENT '归属门店 ID',
    `assignee_staff_id` BIGINT UNSIGNED NULL COMMENT '待办处理人 ID',
    `difference_kind` TINYINT UNSIGNED NOT NULL COMMENT '缺平台流水、缺银行流水、金额不符等分类',
    `difference_cent` BIGINT NOT NULL COMMENT '差额带符号',
    `deadline_at` DATETIME(3) NULL COMMENT '处理到期 UTC',
    `resolved_at` DATETIME(3) NULL COMMENT '核销时间 UTC',
    `resolution` VARCHAR(1000) NULL COMMENT '差异解释与处置依据',
    `status` TINYINT UNSIGNED NOT NULL DEFAULT 1 COMMENT '1已挂账 2处理中 3已核销 4忽略',
    `is_deleted` TINYINT UNSIGNED NOT NULL DEFAULT 0 COMMENT '是否逻辑删除',
    `gmt_create` DATETIME(3) NOT NULL DEFAULT CURRENT_TIMESTAMP(3) COMMENT '创建时间 UTC',
    `gmt_modified` DATETIME(3) NOT NULL DEFAULT CURRENT_TIMESTAMP(3) ON UPDATE CURRENT_TIMESTAMP(3) COMMENT '修改时间 UTC',
    PRIMARY KEY (`id`),
    UNIQUE KEY uk_tenant_entry_kind (tenant_id, entry_id, difference_kind),
    KEY idx_tenant_batch_status (tenant_id, batch_id, is_deleted, status, id),
    KEY idx_tenant_store_status_deadline (tenant_id, store_id, is_deleted, status, deadline_at, id),
    CONSTRAINT ck_fin_recon_difference_flags CHECK (`is_deleted` IN (0, 1))
) ENGINE = InnoDB DEFAULT CHARACTER SET = utf8mb4 COLLATE = utf8mb4_0900_ai_ci
  COMMENT = '三方对账差异的挂账、指派和核销';

CREATE TABLE IF NOT EXISTS fin_invoice_title (
    `id` BIGINT UNSIGNED NOT NULL AUTO_INCREMENT COMMENT '主键 ID',
    `tenant_id` BIGINT UNSIGNED NOT NULL COMMENT '芋道租户 ID',
    `customer_id` BIGINT UNSIGNED NOT NULL COMMENT '客户 ID',
    `title_type` TINYINT UNSIGNED NOT NULL COMMENT '1个人 2企业',
    `title_name_cipher` VARBINARY(1024) NOT NULL COMMENT '抬头名称密文',
    `tax_no_cipher` VARBINARY(512) NULL COMMENT '企业税号密文',
    `title_digest` BINARY(32) NOT NULL COMMENT '客户抬头标准化后的租户 HMAC',
    `is_default` TINYINT UNSIGNED NOT NULL DEFAULT 0 COMMENT '是否默认抬头',
    `default_customer_id` BIGINT UNSIGNED GENERATED ALWAYS AS (CASE WHEN is_default = 1 AND is_deleted = 0 THEN customer_id END) STORED COMMENT '有效默认抬头唯一槽位',
    `is_deleted` TINYINT UNSIGNED NOT NULL DEFAULT 0 COMMENT '是否逻辑删除',
    `gmt_create` DATETIME(3) NOT NULL DEFAULT CURRENT_TIMESTAMP(3) COMMENT '创建时间 UTC',
    `gmt_modified` DATETIME(3) NOT NULL DEFAULT CURRENT_TIMESTAMP(3) ON UPDATE CURRENT_TIMESTAMP(3) COMMENT '修改时间 UTC',
    PRIMARY KEY (`id`),
    UNIQUE KEY uk_tenant_customer_title (tenant_id, customer_id, title_digest),
    UNIQUE KEY uk_tenant_default_customer (tenant_id, default_customer_id),
    CONSTRAINT ck_fin_invoice_title_flags CHECK (`is_deleted` IN (0, 1) AND `is_default` IN (0, 1))
) ENGINE = InnoDB DEFAULT CHARACTER SET = utf8mb4 COLLATE = utf8mb4_0900_ai_ci
  COMMENT = '客户常用发票抬头';

CREATE TABLE IF NOT EXISTS fin_invoice (
    `id` BIGINT UNSIGNED NOT NULL AUTO_INCREMENT COMMENT '主键 ID',
    `tenant_id` BIGINT UNSIGNED NOT NULL COMMENT '芋道租户 ID',
    `request_no` VARCHAR(40) CHARACTER SET ascii COLLATE ascii_bin NOT NULL COMMENT '开票申请编号',
    `order_id` BIGINT UNSIGNED NOT NULL COMMENT '订单 ID',
    `customer_id` BIGINT UNSIGNED NOT NULL COMMENT '客户 ID',
    `store_id` BIGINT UNSIGNED NOT NULL COMMENT '开票归属门店 ID',
    `title_id` BIGINT UNSIGNED NULL COMMENT '发票抬头记录 ID',
    `original_invoice_id` BIGINT UNSIGNED NULL COMMENT '作废或重开的原发票 ID',
    `provider_account_id` BIGINT UNSIGNED NULL COMMENT '电子发票供应商账号 ID',
    `provider_ref` VARCHAR(128) CHARACTER SET ascii COLLATE ascii_bin NULL COMMENT '服务商申请或开票编号',
    `invoice_code` VARCHAR(64) CHARACTER SET ascii COLLATE ascii_bin NULL COMMENT '电子发票号码',
    `title_snapshot_cipher` VARBINARY(2048) NOT NULL COMMENT '抬头、税号及送票信息密文',
    `amount_cent` BIGINT UNSIGNED NOT NULL COMMENT '申请开票金额',
    `currency_code` CHAR(3) CHARACTER SET ascii COLLATE ascii_bin NOT NULL DEFAULT 'CNY' COMMENT 'ISO 4217 币种',
    `file_id` BIGINT UNSIGNED NULL COMMENT '发票文件 ID',
    `issued_at` DATETIME(3) NULL COMMENT '开票时间 UTC',
    `status` TINYINT UNSIGNED NOT NULL DEFAULT 1 COMMENT '1待审核 2开票中 3已开票 4失败 5作废',
    `is_deleted` TINYINT UNSIGNED NOT NULL DEFAULT 0 COMMENT '是否逻辑删除',
    `gmt_create` DATETIME(3) NOT NULL DEFAULT CURRENT_TIMESTAMP(3) COMMENT '创建时间 UTC',
    `gmt_modified` DATETIME(3) NOT NULL DEFAULT CURRENT_TIMESTAMP(3) ON UPDATE CURRENT_TIMESTAMP(3) COMMENT '修改时间 UTC',
    PRIMARY KEY (`id`),
    UNIQUE KEY uk_tenant_invoice_request (tenant_id, request_no(40)),
    UNIQUE KEY uk_tenant_provider_ref (tenant_id, provider_account_id, provider_ref(128)),
    KEY idx_tenant_order_create (tenant_id, order_id, is_deleted, gmt_create, id),
    KEY idx_tenant_customer_create (tenant_id, customer_id, is_deleted, gmt_create DESC, id DESC),
    KEY idx_tenant_store_status_create (tenant_id, store_id, is_deleted, status, gmt_create, id, amount_cent),
    CONSTRAINT ck_fin_invoice_flags CHECK (`is_deleted` IN (0, 1)),
    CONSTRAINT ck_fin_invoice_issued CHECK (status <> 3 OR (NOT ISNULL(invoice_code) AND NOT ISNULL(issued_at) AND NOT ISNULL(file_id)))
) ENGINE = InnoDB DEFAULT CHARACTER SET = utf8mb4 COLLATE = utf8mb4_0900_ai_ci
  COMMENT = '申请、开票、作废及重开记录';

-- M6 客服与会员
CREATE TABLE IF NOT EXISTS svc_ticket (
    `id` BIGINT UNSIGNED NOT NULL AUTO_INCREMENT COMMENT '主键 ID',
    `tenant_id` BIGINT UNSIGNED NOT NULL COMMENT '芋道租户 ID',
    `ticket_no` VARCHAR(40) CHARACTER SET ascii COLLATE ascii_bin NOT NULL COMMENT '工单编号',
    `customer_id` BIGINT UNSIGNED NOT NULL COMMENT '客户 ID',
    `store_id` BIGINT UNSIGNED NOT NULL COMMENT '归属门店 ID',
    `order_id` BIGINT UNSIGNED NULL COMMENT '相关订单 ID',
    `assignee_staff_id` BIGINT UNSIGNED NULL COMMENT '当前处理人 ID',
    `ticket_type` TINYINT UNSIGNED NOT NULL COMMENT '1咨询 2投诉 3救援',
    `source_type` TINYINT UNSIGNED NOT NULL COMMENT '1小程序 2门店 3电话 4后台 5智能客服转人工',
    `priority` TINYINT UNSIGNED NOT NULL COMMENT '优先级',
    `subject` VARCHAR(160) NOT NULL COMMENT '工单主题',
    `description` VARCHAR(1500) NOT NULL COMMENT '问题描述',
    `deadline_at` DATETIME(3) NULL COMMENT 'SLA 或人工处理时限 UTC',
    `closed_at` DATETIME(3) NULL COMMENT '结单 UTC',
    `status` TINYINT UNSIGNED NOT NULL DEFAULT 1 COMMENT '1待分配 2处理中 3已升级 4已结单',
    `is_deleted` TINYINT UNSIGNED NOT NULL DEFAULT 0 COMMENT '是否逻辑删除',
    `gmt_create` DATETIME(3) NOT NULL DEFAULT CURRENT_TIMESTAMP(3) COMMENT '创建时间 UTC',
    `gmt_modified` DATETIME(3) NOT NULL DEFAULT CURRENT_TIMESTAMP(3) ON UPDATE CURRENT_TIMESTAMP(3) COMMENT '修改时间 UTC',
    PRIMARY KEY (`id`),
    UNIQUE KEY uk_tenant_ticket_no (tenant_id, ticket_no(40)),
    KEY idx_tenant_customer_create (tenant_id, customer_id, is_deleted, gmt_create DESC, id DESC),
    KEY idx_tenant_order_create (tenant_id, order_id, is_deleted, gmt_create, id),
    KEY idx_tenant_store_status_deadline (tenant_id, store_id, is_deleted, status, deadline_at, id),
    KEY idx_tenant_assignee_status_deadline (tenant_id, assignee_staff_id, is_deleted, status, deadline_at, id),
    CONSTRAINT ck_svc_ticket_flags CHECK (`is_deleted` IN (0, 1))
) ENGINE = InnoDB DEFAULT CHARACTER SET = utf8mb4 COLLATE = utf8mb4_0900_ai_ci
  COMMENT = '咨询、投诉和救援工单';

CREATE TABLE IF NOT EXISTS svc_ticket_log (
    `id` BIGINT UNSIGNED NOT NULL AUTO_INCREMENT COMMENT '主键 ID',
    `tenant_id` BIGINT UNSIGNED NOT NULL COMMENT '芋道租户 ID',
    `ticket_id` BIGINT UNSIGNED NOT NULL COMMENT '工单 ID',
    `actor_id` BIGINT UNSIGNED NULL COMMENT '回复人或操作员工 ID',
    `actor_type` TINYINT UNSIGNED NOT NULL COMMENT '1员工 2客户 3系统',
    `action_type` TINYINT UNSIGNED NOT NULL COMMENT '1回复 2指派 3升级 4结单',
    `content` VARCHAR(2000) NULL COMMENT '回复或处理记录',
    `file_id` BIGINT UNSIGNED NULL COMMENT '消息凭证文件 ID',
    `is_deleted` TINYINT UNSIGNED NOT NULL DEFAULT 0 COMMENT '是否逻辑删除',
    `gmt_create` DATETIME(3) NOT NULL DEFAULT CURRENT_TIMESTAMP(3) COMMENT '创建时间 UTC',
    `gmt_modified` DATETIME(3) NOT NULL DEFAULT CURRENT_TIMESTAMP(3) COMMENT '修改时间 UTC',
    PRIMARY KEY (`id`),
    KEY idx_tenant_ticket_create (tenant_id, ticket_id, gmt_create, id),
    CONSTRAINT ck_svc_ticket_log_flags CHECK (`is_deleted` = 0)
) ENGINE = InnoDB DEFAULT CHARACTER SET = utf8mb4 COLLATE = utf8mb4_0900_ai_ci
  COMMENT = '工单回复、指派与现场事件处理历史，仅追加';

CREATE TABLE IF NOT EXISTS svc_follow_up (
    `id` BIGINT UNSIGNED NOT NULL AUTO_INCREMENT COMMENT '主键 ID',
    `tenant_id` BIGINT UNSIGNED NOT NULL COMMENT '芋道租户 ID',
    `order_id` BIGINT UNSIGNED NOT NULL COMMENT '订单 ID',
    `customer_id` BIGINT UNSIGNED NOT NULL COMMENT '客户 ID',
    `store_id` BIGINT UNSIGNED NOT NULL COMMENT '归属门店 ID',
    `staff_id` BIGINT UNSIGNED NULL COMMENT '回访员工 ID',
    `plan_at` DATETIME(3) NOT NULL COMMENT '计划回访 UTC',
    `finished_at` DATETIME(3) NULL COMMENT '实际回访 UTC',
    `satisfaction_score` TINYINT UNSIGNED NULL COMMENT '满意度，1 至 5',
    `nps_score` TINYINT UNSIGNED NULL COMMENT '推荐意愿，0 至 10',
    `content` VARCHAR(1000) NULL COMMENT '回访结果及建议',
    `status` TINYINT UNSIGNED NOT NULL DEFAULT 1 COMMENT '1待回访 2已回访 3无法联系 4取消',
    `is_deleted` TINYINT UNSIGNED NOT NULL DEFAULT 0 COMMENT '是否逻辑删除',
    `gmt_create` DATETIME(3) NOT NULL DEFAULT CURRENT_TIMESTAMP(3) COMMENT '创建时间 UTC',
    `gmt_modified` DATETIME(3) NOT NULL DEFAULT CURRENT_TIMESTAMP(3) ON UPDATE CURRENT_TIMESTAMP(3) COMMENT '修改时间 UTC',
    PRIMARY KEY (`id`),
    UNIQUE KEY uk_tenant_order_id (tenant_id, order_id),
    KEY idx_tenant_store_status_plan (tenant_id, store_id, is_deleted, status, plan_at, id),
    CONSTRAINT ck_svc_follow_up_flags CHECK (`is_deleted` IN (0, 1)),
    CONSTRAINT ck_svc_follow_up_score CHECK (satisfaction_score BETWEEN 1 AND 5 AND nps_score <= 10)
) ENGINE = InnoDB DEFAULT CHARACTER SET = utf8mb4 COLLATE = utf8mb4_0900_ai_ci
  COMMENT = '还车回访任务及满意度';

CREATE TABLE IF NOT EXISTS svc_order_review (
    `id` BIGINT UNSIGNED NOT NULL AUTO_INCREMENT COMMENT '主键 ID',
    `tenant_id` BIGINT UNSIGNED NOT NULL COMMENT '芋道租户 ID',
    `order_id` BIGINT UNSIGNED NOT NULL COMMENT '订单 ID',
    `customer_id` BIGINT UNSIGNED NOT NULL COMMENT '评价客户 ID',
    `store_id` BIGINT UNSIGNED NOT NULL COMMENT '评价归属门店 ID',
    `model_id` BIGINT UNSIGNED NOT NULL COMMENT '被评价车型 ID',
    `service_score` TINYINT UNSIGNED NOT NULL COMMENT '服务评分 1 至 5',
    `vehicle_score` TINYINT UNSIGNED NOT NULL COMMENT '车况评分 1 至 5',
    `store_score` TINYINT UNSIGNED NOT NULL COMMENT '门店评分 1 至 5',
    `tags_snapshot` JSON NULL COMMENT '评价标签',
    `review_content` VARCHAR(1200) NULL COMMENT '评价文字',
    `status` TINYINT UNSIGNED NOT NULL DEFAULT 1 COMMENT '1待审核 2公开 3拒绝或隐藏',
    `is_deleted` TINYINT UNSIGNED NOT NULL DEFAULT 0 COMMENT '是否逻辑删除',
    `gmt_create` DATETIME(3) NOT NULL DEFAULT CURRENT_TIMESTAMP(3) COMMENT '创建时间 UTC',
    `gmt_modified` DATETIME(3) NOT NULL DEFAULT CURRENT_TIMESTAMP(3) ON UPDATE CURRENT_TIMESTAMP(3) COMMENT '修改时间 UTC',
    PRIMARY KEY (`id`),
    UNIQUE KEY uk_tenant_order_id (tenant_id, order_id),
    KEY idx_tenant_model_status_create (tenant_id, model_id, is_deleted, status, gmt_create DESC, id DESC),
    KEY idx_tenant_store_status_create (tenant_id, store_id, is_deleted, status, gmt_create DESC, id DESC),
    CONSTRAINT ck_svc_order_review_flags CHECK (`is_deleted` IN (0, 1)),
    CONSTRAINT ck_svc_order_review_score CHECK (service_score BETWEEN 1 AND 5 AND vehicle_score BETWEEN 1 AND 5 AND store_score BETWEEN 1 AND 5)
) ENGINE = InnoDB DEFAULT CHARACTER SET = utf8mb4 COLLATE = utf8mb4_0900_ai_ci
  COMMENT = '客户对门店、车况和服务的三维评价';

-- M7 营销、优惠券与渠道
CREATE TABLE IF NOT EXISTS mkt_campaign (
    `id` BIGINT UNSIGNED NOT NULL AUTO_INCREMENT COMMENT '主键 ID',
    `tenant_id` BIGINT UNSIGNED NOT NULL COMMENT '芋道租户 ID',
    `campaign_code` VARCHAR(40) CHARACTER SET ascii COLLATE ascii_bin NOT NULL COMMENT '活动编码',
    `campaign_name` VARCHAR(120) NOT NULL COMMENT '活动名称',
    `cover_file_id` BIGINT UNSIGNED NULL COMMENT '活动封面文件 ID',
    `content_file_id` BIGINT UNSIGNED NULL COMMENT '图文内容对象文件 ID',
    `target_type` TINYINT UNSIGNED NULL COMMENT '跳转类型，车型、领券入口或页面',
    `target_id` BIGINT UNSIGNED NULL COMMENT '跳转资源 ID',
    `budget_cent` BIGINT UNSIGNED NULL COMMENT '活动预算金额',
    `start_at` DATETIME(3) NOT NULL COMMENT '活动开始 UTC',
    `end_at` DATETIME(3) NOT NULL COMMENT '活动结束 UTC',
    `rule_config` JSON NOT NULL COMMENT '活动规则与发布配置',
    `status` TINYINT UNSIGNED NOT NULL DEFAULT 1 COMMENT '1草稿 2上线 3下线',
    `is_deleted` TINYINT UNSIGNED NOT NULL DEFAULT 0 COMMENT '是否逻辑删除',
    `gmt_create` DATETIME(3) NOT NULL DEFAULT CURRENT_TIMESTAMP(3) COMMENT '创建时间 UTC',
    `gmt_modified` DATETIME(3) NOT NULL DEFAULT CURRENT_TIMESTAMP(3) ON UPDATE CURRENT_TIMESTAMP(3) COMMENT '修改时间 UTC',
    PRIMARY KEY (`id`),
    UNIQUE KEY uk_tenant_campaign_code (tenant_id, campaign_code(40)),
    KEY idx_tenant_status_start_at (tenant_id, is_deleted, status, start_at, id, end_at),
    CONSTRAINT ck_mkt_campaign_flags CHECK (`is_deleted` IN (0, 1)),
    CONSTRAINT ck_mkt_campaign_period CHECK (start_at < end_at)
) ENGINE = InnoDB DEFAULT CHARACTER SET = utf8mb4 COLLATE = utf8mb4_0900_ai_ci
  COMMENT = '活动运营、活动页及可跳转资源';

CREATE TABLE IF NOT EXISTS mkt_campaign_store (
    `id` BIGINT UNSIGNED NOT NULL AUTO_INCREMENT COMMENT '主键 ID',
    `tenant_id` BIGINT UNSIGNED NOT NULL COMMENT '芋道租户 ID',
    `campaign_id` BIGINT UNSIGNED NOT NULL COMMENT '活动 ID',
    `store_id` BIGINT UNSIGNED NOT NULL COMMENT '适用门店 ID',
    `is_deleted` TINYINT UNSIGNED NOT NULL DEFAULT 0 COMMENT '是否逻辑删除',
    `gmt_create` DATETIME(3) NOT NULL DEFAULT CURRENT_TIMESTAMP(3) COMMENT '创建时间 UTC',
    `gmt_modified` DATETIME(3) NOT NULL DEFAULT CURRENT_TIMESTAMP(3) ON UPDATE CURRENT_TIMESTAMP(3) COMMENT '修改时间 UTC',
    PRIMARY KEY (`id`),
    UNIQUE KEY uk_tenant_campaign_store (tenant_id, campaign_id, store_id),
    KEY idx_tenant_store_campaign (tenant_id, store_id, is_deleted, campaign_id),
    CONSTRAINT ck_mkt_campaign_store_flags CHECK (`is_deleted` IN (0, 1))
) ENGINE = InnoDB DEFAULT CHARACTER SET = utf8mb4 COLLATE = utf8mb4_0900_ai_ci
  COMMENT = '活动适用门店，未配置时按活动通用规则';

CREATE TABLE IF NOT EXISTS mkt_coupon_scope (
    `id` BIGINT UNSIGNED NOT NULL AUTO_INCREMENT COMMENT '主键 ID',
    `tenant_id` BIGINT UNSIGNED NOT NULL COMMENT '芋道租户 ID',
    `template_id` BIGINT UNSIGNED NOT NULL COMMENT '原生 promotion_coupon_template.id',
    `scope_type` TINYINT UNSIGNED NOT NULL COMMENT '1适用门店 2适用车型',
    `target_id` BIGINT UNSIGNED NOT NULL COMMENT '门店或车型 ID',
    `is_deleted` TINYINT UNSIGNED NOT NULL DEFAULT 0 COMMENT '是否逻辑删除',
    `gmt_create` DATETIME(3) NOT NULL DEFAULT CURRENT_TIMESTAMP(3) COMMENT '创建时间 UTC',
    `gmt_modified` DATETIME(3) NOT NULL DEFAULT CURRENT_TIMESTAMP(3) ON UPDATE CURRENT_TIMESTAMP(3) COMMENT '修改时间 UTC',
    PRIMARY KEY (`id`),
    UNIQUE KEY uk_tenant_template_scope (tenant_id, template_id, scope_type, target_id),
    CONSTRAINT ck_mkt_coupon_scope_flags CHECK (`is_deleted` IN (0, 1))
) ENGINE = InnoDB DEFAULT CHARACTER SET = utf8mb4 COLLATE = utf8mb4_0900_ai_ci
  COMMENT = '优惠券门店和车型使用范围';

CREATE TABLE IF NOT EXISTS mkt_coupon_log (
    `id` BIGINT UNSIGNED NOT NULL AUTO_INCREMENT COMMENT '主键 ID',
    `tenant_id` BIGINT UNSIGNED NOT NULL COMMENT '芋道租户 ID',
    `coupon_id` BIGINT UNSIGNED NOT NULL COMMENT '原生 promotion_coupon.id',
    `order_id` BIGINT UNSIGNED NULL COMMENT '相关订单 ID',
    `customer_id` BIGINT UNSIGNED NOT NULL COMMENT '客户 ID',
    `operation` TINYINT UNSIGNED NOT NULL COMMENT '1发放或领取 2占用 3核销 4返券 5过期',
    `event_digest` BINARY(32) NOT NULL COMMENT '业务动作唯一指纹',
    `discount_cent` BIGINT UNSIGNED NOT NULL DEFAULT 0 COMMENT '本次核销优惠金额',
    `is_deleted` TINYINT UNSIGNED NOT NULL DEFAULT 0 COMMENT '是否逻辑删除',
    `gmt_create` DATETIME(3) NOT NULL DEFAULT CURRENT_TIMESTAMP(3) COMMENT '创建时间 UTC',
    `gmt_modified` DATETIME(3) NOT NULL DEFAULT CURRENT_TIMESTAMP(3) COMMENT '修改时间 UTC',
    PRIMARY KEY (`id`),
    UNIQUE KEY uk_tenant_event_digest (tenant_id, event_digest),
    KEY idx_tenant_coupon_create (tenant_id, coupon_id, gmt_create, id),
    KEY idx_tenant_order_create (tenant_id, order_id, gmt_create, id),
    CONSTRAINT ck_mkt_coupon_log_flags CHECK (`is_deleted` = 0)
) ENGINE = InnoDB DEFAULT CHARACTER SET = utf8mb4 COLLATE = utf8mb4_0900_ai_ci
  COMMENT = '领券、占用、核销、返券与过期流水，仅追加';

CREATE TABLE IF NOT EXISTS mkt_channel (
    `id` BIGINT UNSIGNED NOT NULL AUTO_INCREMENT COMMENT '主键 ID',
    `tenant_id` BIGINT UNSIGNED NOT NULL COMMENT '芋道租户 ID',
    `channel_code` VARCHAR(40) CHARACTER SET ascii COLLATE ascii_bin NOT NULL COMMENT '归因渠道编码',
    `channel_name` VARCHAR(120) NOT NULL COMMENT '渠道名称',
    `channel_type` TINYINT UNSIGNED NOT NULL COMMENT '1自有 2门店 3地推 4合作方 5分销员',
    `owner_customer_id` BIGINT UNSIGNED NULL COMMENT '分销员关联的客户 ID',
    `qr_file_id` BIGINT UNSIGNED NULL COMMENT '渠道二维码私有文件 ID',
    `commission_ratio` DECIMAL(9,5) UNSIGNED NOT NULL DEFAULT 0 COMMENT '渠道佣金比例，0 至 1',
    `is_enabled` TINYINT UNSIGNED NOT NULL DEFAULT 1 COMMENT '是否启用',
    `is_deleted` TINYINT UNSIGNED NOT NULL DEFAULT 0 COMMENT '是否逻辑删除',
    `gmt_create` DATETIME(3) NOT NULL DEFAULT CURRENT_TIMESTAMP(3) COMMENT '创建时间 UTC',
    `gmt_modified` DATETIME(3) NOT NULL DEFAULT CURRENT_TIMESTAMP(3) ON UPDATE CURRENT_TIMESTAMP(3) COMMENT '修改时间 UTC',
    PRIMARY KEY (`id`),
    UNIQUE KEY uk_tenant_channel_code (tenant_id, channel_code(40)),
    CONSTRAINT ck_mkt_channel_flags CHECK (`is_deleted` IN (0, 1) AND `is_enabled` IN (0, 1)),
    CONSTRAINT ck_mkt_channel_commission CHECK (commission_ratio <= 1)
) ENGINE = InnoDB DEFAULT CHARACTER SET = utf8mb4 COLLATE = utf8mb4_0900_ai_ci
  COMMENT = '小程序码、地推、合作方渠道及佣金配置';

CREATE TABLE IF NOT EXISTS mkt_channel_settlement (
    `id` BIGINT UNSIGNED NOT NULL AUTO_INCREMENT COMMENT '主键 ID',
    `tenant_id` BIGINT UNSIGNED NOT NULL COMMENT '芋道租户 ID',
    `channel_id` BIGINT UNSIGNED NOT NULL COMMENT '渠道 ID',
    `bill_no` VARCHAR(40) CHARACTER SET ascii COLLATE ascii_bin NOT NULL COMMENT '渠道账单或提现单号',
    `bill_type` TINYINT UNSIGNED NOT NULL COMMENT '1分账结算 2提现',
    `period_start_date` DATE NOT NULL COMMENT '结算开始日，含',
    `period_end_date` DATE NOT NULL COMMENT '结算结束日，不含',
    `commission_cent` BIGINT UNSIGNED NOT NULL COMMENT '账单或提现金额',
    `file_id` BIGINT UNSIGNED NULL COMMENT '账单或提现回执文件 ID',
    `paid_at` DATETIME(3) NULL COMMENT '实际支付 UTC',
    `status` TINYINT UNSIGNED NOT NULL DEFAULT 1 COMMENT '1待确认 2待审核 3支付中 4已完成 5驳回',
    `is_deleted` TINYINT UNSIGNED NOT NULL DEFAULT 0 COMMENT '是否逻辑删除',
    `gmt_create` DATETIME(3) NOT NULL DEFAULT CURRENT_TIMESTAMP(3) COMMENT '创建时间 UTC',
    `gmt_modified` DATETIME(3) NOT NULL DEFAULT CURRENT_TIMESTAMP(3) ON UPDATE CURRENT_TIMESTAMP(3) COMMENT '修改时间 UTC',
    PRIMARY KEY (`id`),
    UNIQUE KEY uk_tenant_bill_no (tenant_id, bill_no(40)),
    KEY idx_tenant_channel_period (tenant_id, channel_id, is_deleted, period_start_date, id),
    CONSTRAINT ck_mkt_channel_settlement_flags CHECK (`is_deleted` IN (0, 1)),
    CONSTRAINT ck_mkt_channel_settlement_period CHECK (period_start_date < period_end_date)
) ENGINE = InnoDB DEFAULT CHARACTER SET = utf8mb4 COLLATE = utf8mb4_0900_ai_ci
  COMMENT = '渠道结算或提现审批单，二期';

CREATE TABLE IF NOT EXISTS mkt_channel_commission (
    `id` BIGINT UNSIGNED NOT NULL AUTO_INCREMENT COMMENT '主键 ID',
    `tenant_id` BIGINT UNSIGNED NOT NULL COMMENT '芋道租户 ID',
    `channel_id` BIGINT UNSIGNED NOT NULL COMMENT '渠道 ID',
    `order_id` BIGINT UNSIGNED NOT NULL COMMENT '订单 ID',
    `fund_ledger_id` BIGINT UNSIGNED NOT NULL COMMENT '来源资金流水 ID',
    `settlement_id` BIGINT UNSIGNED NULL COMMENT '所属分账账单 ID',
    `commission_ratio` DECIMAL(9,5) UNSIGNED NOT NULL COMMENT '下单确认时的佣金比例',
    `commission_diff_cent` BIGINT NOT NULL COMMENT '带符号应结佣金',
    `is_deleted` TINYINT UNSIGNED NOT NULL DEFAULT 0 COMMENT '是否逻辑删除',
    `gmt_create` DATETIME(3) NOT NULL DEFAULT CURRENT_TIMESTAMP(3) COMMENT '创建时间 UTC',
    `gmt_modified` DATETIME(3) NOT NULL DEFAULT CURRENT_TIMESTAMP(3) ON UPDATE CURRENT_TIMESTAMP(3) COMMENT '修改时间 UTC',
    PRIMARY KEY (`id`),
    UNIQUE KEY uk_tenant_channel_ledger (tenant_id, channel_id, fund_ledger_id),
    KEY idx_tenant_settlement_channel (tenant_id, settlement_id, is_deleted, channel_id, id),
    KEY idx_tenant_order_id (tenant_id, order_id, is_deleted, id),
    CONSTRAINT ck_mkt_channel_commission_flags CHECK (`is_deleted` IN (0, 1)),
    CONSTRAINT ck_mkt_channel_commission_commission CHECK (commission_ratio <= 1)
) ENGINE = InnoDB DEFAULT CHARACTER SET = utf8mb4 COLLATE = utf8mb4_0900_ai_ci
  COMMENT = '订单实收或退款对应的渠道佣金明细，二期';


-- M8 经营指标、大屏与异步导出
CREATE TABLE IF NOT EXISTS bi_metric_definition (
    `id` BIGINT UNSIGNED NOT NULL AUTO_INCREMENT COMMENT '主键 ID',
    `tenant_id` BIGINT UNSIGNED NOT NULL COMMENT '芋道租户 ID',
    `metric_code` VARCHAR(48) CHARACTER SET ascii COLLATE ascii_bin NOT NULL COMMENT '指标编码',
    `version_no` INT UNSIGNED NOT NULL COMMENT '指标规则版本',
    `metric_name` VARCHAR(120) NOT NULL COMMENT '指标名称',
    `definition` VARCHAR(1600) NOT NULL COMMENT '计算口径与数据来源',
    `is_enabled` TINYINT UNSIGNED NOT NULL DEFAULT 1 COMMENT '是否启用',
    `is_deleted` TINYINT UNSIGNED NOT NULL DEFAULT 0 COMMENT '是否逻辑删除',
    `gmt_create` DATETIME(3) NOT NULL DEFAULT CURRENT_TIMESTAMP(3) COMMENT '创建时间 UTC',
    `gmt_modified` DATETIME(3) NOT NULL DEFAULT CURRENT_TIMESTAMP(3) ON UPDATE CURRENT_TIMESTAMP(3) COMMENT '修改时间 UTC',
    PRIMARY KEY (`id`),
    UNIQUE KEY uk_tenant_metric_version (tenant_id, metric_code(48), version_no),
    CONSTRAINT ck_bi_metric_definition_flags CHECK (`is_deleted` IN (0, 1) AND `is_enabled` IN (0, 1))
) ENGINE = InnoDB DEFAULT CHARACTER SET = utf8mb4 COLLATE = utf8mb4_0900_ai_ci
  COMMENT = '指标字典及计算版本';

CREATE TABLE IF NOT EXISTS bi_metric_snapshot (
    `id` BIGINT UNSIGNED NOT NULL AUTO_INCREMENT COMMENT '主键 ID',
    `tenant_id` BIGINT UNSIGNED NOT NULL COMMENT '芋道租户 ID',
    `store_id` BIGINT UNSIGNED NOT NULL COMMENT '门店 ID，0 为租户汇总',
    `dimension_type` TINYINT UNSIGNED NOT NULL COMMENT '1门店或租户 2车型 3车辆 4渠道 5活动',
    `dimension_id` BIGINT UNSIGNED NOT NULL COMMENT '维度对象 ID，门店或租户汇总填 0',
    `metric_date` DATE NOT NULL COMMENT '指标归属的业务日',
    `definition_version` INT UNSIGNED NOT NULL COMMENT '指标字典口径版本',
    `order_count` INT UNSIGNED NOT NULL DEFAULT 0 COMMENT '订单数',
    `cancel_count` INT UNSIGNED NOT NULL DEFAULT 0 COMMENT '取消订单数',
    `revenue_cent` BIGINT NOT NULL DEFAULT 0 COMMENT '当日净营收，可为负',
    `rented_vehicle_day` INT UNSIGNED NOT NULL DEFAULT 0 COMMENT '已租车辆日数量',
    `available_vehicle_day` INT UNSIGNED NOT NULL DEFAULT 0 COMMENT '有效运力车辆日数量',
    `metrics_json` JSON NULL COMMENT '人效、转化率、对账差异和更多聚合数据',
    `is_deleted` TINYINT UNSIGNED NOT NULL DEFAULT 0 COMMENT '是否逻辑删除',
    `gmt_create` DATETIME(3) NOT NULL DEFAULT CURRENT_TIMESTAMP(3) COMMENT '创建时间 UTC',
    `gmt_modified` DATETIME(3) NOT NULL DEFAULT CURRENT_TIMESTAMP(3) ON UPDATE CURRENT_TIMESTAMP(3) COMMENT '修改时间 UTC',
    PRIMARY KEY (`id`),
    UNIQUE KEY uk_tenant_store_dimension_date (tenant_id, store_id, dimension_type, dimension_id, metric_date),
    KEY idx_tenant_dimension_date_store (tenant_id, dimension_type, is_deleted, metric_date, store_id, dimension_id),
    CONSTRAINT ck_bi_metric_snapshot_flags CHECK (`is_deleted` IN (0, 1))
) ENGINE = InnoDB DEFAULT CHARACTER SET = utf8mb4 COLLATE = utf8mb4_0900_ai_ci
  COMMENT = '门店、车型、车辆等日经营预聚合';

CREATE TABLE IF NOT EXISTS bi_event_definition (
    `id` BIGINT UNSIGNED NOT NULL AUTO_INCREMENT COMMENT '主键 ID',
    `tenant_id` BIGINT UNSIGNED NOT NULL COMMENT '芋道租户 ID',
    `event_code` VARCHAR(64) CHARACTER SET ascii COLLATE ascii_bin NOT NULL COMMENT '事件编码',
    `version_no` INT UNSIGNED NOT NULL COMMENT '埋点协议版本',
    `event_name` VARCHAR(120) NOT NULL COMMENT '事件名称',
    `property_schema` JSON NOT NULL COMMENT '可采集属性与字段校验规则',
    `is_enabled` TINYINT UNSIGNED NOT NULL DEFAULT 1 COMMENT '是否启用',
    `is_deleted` TINYINT UNSIGNED NOT NULL DEFAULT 0 COMMENT '是否逻辑删除',
    `gmt_create` DATETIME(3) NOT NULL DEFAULT CURRENT_TIMESTAMP(3) COMMENT '创建时间 UTC',
    `gmt_modified` DATETIME(3) NOT NULL DEFAULT CURRENT_TIMESTAMP(3) ON UPDATE CURRENT_TIMESTAMP(3) COMMENT '修改时间 UTC',
    PRIMARY KEY (`id`),
    UNIQUE KEY uk_tenant_event_version (tenant_id, event_code(64), version_no),
    CONSTRAINT ck_bi_event_definition_flags CHECK (`is_deleted` IN (0, 1) AND `is_enabled` IN (0, 1))
) ENGINE = InnoDB DEFAULT CHARACTER SET = utf8mb4 COLLATE = utf8mb4_0900_ai_ci
  COMMENT = '埋点事件及属性约定，二期';

CREATE TABLE IF NOT EXISTS bi_event_log (
    `id` BIGINT UNSIGNED NOT NULL AUTO_INCREMENT COMMENT '主键 ID',
    `tenant_id` BIGINT UNSIGNED NOT NULL COMMENT '芋道租户 ID',
    `event_uid` BINARY(32) NOT NULL COMMENT '来源端事件唯一指纹',
    `event_type_id` BIGINT UNSIGNED NOT NULL COMMENT '事件字典版本 ID',
    `store_id` BIGINT UNSIGNED NULL COMMENT '事件归属门店 ID',
    `customer_id` BIGINT UNSIGNED NULL COMMENT '登录客户 ID',
    `visitor_digest` BINARY(32) NULL COMMENT '匿名访问主体指纹',
    `order_id` BIGINT UNSIGNED NULL COMMENT '关联订单 ID',
    `occurred_at` DATETIME(3) NOT NULL COMMENT '事件发生 UTC',
    `properties` JSON NOT NULL COMMENT '白名单内的脱敏事件属性',
    `is_deleted` TINYINT UNSIGNED NOT NULL DEFAULT 0 COMMENT '是否逻辑删除',
    `gmt_create` DATETIME(3) NOT NULL DEFAULT CURRENT_TIMESTAMP(3) COMMENT '创建时间 UTC',
    `gmt_modified` DATETIME(3) NOT NULL DEFAULT CURRENT_TIMESTAMP(3) COMMENT '修改时间 UTC',
    PRIMARY KEY (`id`),
    UNIQUE KEY uk_tenant_event_uid (tenant_id, event_uid),
    KEY idx_tenant_type_occurred (tenant_id, event_type_id, occurred_at, id),
    KEY idx_occurred_at (occurred_at, id),
    CONSTRAINT ck_bi_event_log_flags CHECK (`is_deleted` = 0)
) ENGINE = InnoDB DEFAULT CHARACTER SET = utf8mb4 COLLATE = utf8mb4_0900_ai_ci
  COMMENT = '行为埋点与订单漏斗明细，仅追加';

CREATE TABLE IF NOT EXISTS bi_vehicle_cost (
    `id` BIGINT UNSIGNED NOT NULL AUTO_INCREMENT COMMENT '主键 ID',
    `tenant_id` BIGINT UNSIGNED NOT NULL COMMENT '芋道租户 ID',
    `vehicle_id` BIGINT UNSIGNED NOT NULL COMMENT '车辆 ID',
    `store_id` BIGINT UNSIGNED NOT NULL COMMENT '归属门店 ID',
    `cost_date` DATE NOT NULL COMMENT '财务业务日期',
    `cost_type` TINYINT UNSIGNED NOT NULL COMMENT '1保险 2折旧 3维保 4能耗 5其他',
    `amount_cent` BIGINT UNSIGNED NOT NULL COMMENT '成本金额',
    `source_digest` BINARY(32) NOT NULL COMMENT '费用或分摊入账的唯一指纹',
    `evidence_file_id` BIGINT UNSIGNED NULL COMMENT '费用凭证 ID',
    `is_deleted` TINYINT UNSIGNED NOT NULL DEFAULT 0 COMMENT '是否逻辑删除',
    `gmt_create` DATETIME(3) NOT NULL DEFAULT CURRENT_TIMESTAMP(3) COMMENT '创建时间 UTC',
    `gmt_modified` DATETIME(3) NOT NULL DEFAULT CURRENT_TIMESTAMP(3) ON UPDATE CURRENT_TIMESTAMP(3) COMMENT '修改时间 UTC',
    PRIMARY KEY (`id`),
    UNIQUE KEY uk_tenant_source_digest (tenant_id, source_digest),
    KEY idx_tenant_vehicle_cost_date (tenant_id, vehicle_id, is_deleted, cost_date, id, cost_type, amount_cent),
    KEY idx_tenant_store_cost_date (tenant_id, store_id, is_deleted, cost_date, id),
    CONSTRAINT ck_bi_vehicle_cost_flags CHECK (`is_deleted` IN (0, 1))
) ENGINE = InnoDB DEFAULT CHARACTER SET = utf8mb4 COLLATE = utf8mb4_0900_ai_ci
  COMMENT = '车辆成本明细与日度 TCO 统计来源，二期';

CREATE TABLE IF NOT EXISTS bi_export_task (
    `id` BIGINT UNSIGNED NOT NULL AUTO_INCREMENT COMMENT '主键 ID',
    `tenant_id` BIGINT UNSIGNED NOT NULL COMMENT '芋道租户 ID',
    `request_no` VARCHAR(40) CHARACTER SET ascii COLLATE ascii_bin NOT NULL COMMENT '导出请求编号',
    `staff_id` BIGINT UNSIGNED NOT NULL COMMENT '导出申请人 ID',
    `store_id` BIGINT UNSIGNED NULL COMMENT '归属门店 ID',
    `report_code` VARCHAR(48) CHARACTER SET ascii COLLATE ascii_bin NOT NULL COMMENT '报表编码',
    `filter_snapshot` JSON NOT NULL COMMENT '查询参数、权限范围及脱敏策略',
    `file_id` BIGINT UNSIGNED NULL COMMENT '已完成报表文件 ID',
    `row_count` INT UNSIGNED NULL COMMENT '成功导出行数',
    `attempt_count` TINYINT UNSIGNED NOT NULL DEFAULT 0 COMMENT '已尝试次数',
    `next_run_at` DATETIME(3) NOT NULL COMMENT '执行或重试计划 UTC',
    `expire_at` DATETIME(3) NULL COMMENT '导出文件失效 UTC',
    `status` TINYINT UNSIGNED NOT NULL DEFAULT 1 COMMENT '1待执行 2执行中 3完成 4失败 5过期',
    `is_deleted` TINYINT UNSIGNED NOT NULL DEFAULT 0 COMMENT '是否逻辑删除',
    `gmt_create` DATETIME(3) NOT NULL DEFAULT CURRENT_TIMESTAMP(3) COMMENT '创建时间 UTC',
    `gmt_modified` DATETIME(3) NOT NULL DEFAULT CURRENT_TIMESTAMP(3) ON UPDATE CURRENT_TIMESTAMP(3) COMMENT '修改时间 UTC',
    PRIMARY KEY (`id`),
    UNIQUE KEY uk_tenant_request_no (tenant_id, request_no(40)),
    KEY idx_tenant_staff_create (tenant_id, staff_id, is_deleted, gmt_create DESC, id DESC),
    KEY idx_status_next_run (status, is_deleted, next_run_at, id),
    CONSTRAINT ck_bi_export_task_flags CHECK (`is_deleted` IN (0, 1))
) ENGINE = InnoDB DEFAULT CHARACTER SET = utf8mb4 COLLATE = utf8mb4_0900_ai_ci
  COMMENT = '订单、车辆、客户、资金和对账的异步导出';

-- M9 开放平台、消息、文件与共享配置
CREATE TABLE IF NOT EXISTS sys_status_dictionary (
    `id` BIGINT UNSIGNED NOT NULL AUTO_INCREMENT COMMENT '主键 ID',
    `tenant_id` BIGINT UNSIGNED NOT NULL COMMENT '芋道租户 ID',
    `domain_code` VARCHAR(40) CHARACTER SET ascii COLLATE ascii_bin NOT NULL COMMENT '业务状态集合编码',
    `status_code` TINYINT UNSIGNED NOT NULL COMMENT '状态值',
    `status_key` VARCHAR(40) CHARACTER SET ascii COLLATE ascii_bin NOT NULL COMMENT '稳定的程序状态标识',
    `display_name` VARCHAR(80) NOT NULL COMMENT '默认展示名称',
    `sort_no` SMALLINT UNSIGNED NOT NULL DEFAULT 0 COMMENT '展示排序',
    `is_deleted` TINYINT UNSIGNED NOT NULL DEFAULT 0 COMMENT '是否逻辑删除',
    `gmt_create` DATETIME(3) NOT NULL DEFAULT CURRENT_TIMESTAMP(3) COMMENT '创建时间 UTC',
    `gmt_modified` DATETIME(3) NOT NULL DEFAULT CURRENT_TIMESTAMP(3) ON UPDATE CURRENT_TIMESTAMP(3) COMMENT '修改时间 UTC',
    PRIMARY KEY (`id`),
    UNIQUE KEY uk_tenant_domain_status (tenant_id, domain_code(40), status_code),
    UNIQUE KEY uk_tenant_domain_status_key (tenant_id, domain_code(40), status_key(40)),
    CONSTRAINT ck_sys_status_dictionary_flags CHECK (`is_deleted` IN (0, 1))
) ENGINE = InnoDB DEFAULT CHARACTER SET = utf8mb4 COLLATE = utf8mb4_0900_ai_ci
  COMMENT = '业务状态码及展示字典';

-- 业务服务按生效时间选择当前版本，已发布的文档内容通过新版本更新，原件用于历史举证。
CREATE TABLE IF NOT EXISTS sys_agreement_version (
    `id` BIGINT UNSIGNED NOT NULL AUTO_INCREMENT COMMENT '主键 ID',
    `tenant_id` BIGINT UNSIGNED NOT NULL COMMENT '芋道租户 ID',
    `agreement_code` VARCHAR(40) CHARACTER SET ascii COLLATE ascii_bin NOT NULL COMMENT '协议编码，例如 rental_terms 和 privacy_policy',
    `client_type` TINYINT UNSIGNED NOT NULL COMMENT '适用端，1顾客端 2门店端 3通用',
    `version_code` VARCHAR(40) CHARACTER SET ascii COLLATE ascii_bin NOT NULL COMMENT '对外协议版本号',
    `title` VARCHAR(120) NOT NULL COMMENT '协议标题',
    `file_id` BIGINT UNSIGNED NOT NULL COMMENT '协议原文文件 ID',
    `content_digest` BINARY(32) NOT NULL COMMENT '协议原件 SHA-256',
    `effective_at` DATETIME(3) NULL COMMENT '生效时间 UTC',
    `expires_at` DATETIME(3) NULL COMMENT '失效时间 UTC',
    `status` TINYINT UNSIGNED NOT NULL DEFAULT 1 COMMENT '1草稿 2已发布 3停用',
    `is_deleted` TINYINT UNSIGNED NOT NULL DEFAULT 0 COMMENT '是否逻辑删除',
    `gmt_create` DATETIME(3) NOT NULL DEFAULT CURRENT_TIMESTAMP(3) COMMENT '创建时间 UTC',
    `gmt_modified` DATETIME(3) NOT NULL DEFAULT CURRENT_TIMESTAMP(3) ON UPDATE CURRENT_TIMESTAMP(3) COMMENT '修改时间 UTC',
    PRIMARY KEY (`id`),
    UNIQUE KEY uk_tenant_agreement_version (tenant_id, agreement_code(40), client_type, version_code(40)),
    KEY idx_tenant_agreement_effective (tenant_id, agreement_code(40), client_type, is_deleted, status, effective_at DESC, id DESC, expires_at, file_id),
    CONSTRAINT ck_sys_agreement_version_flags CHECK (is_deleted IN (0, 1)),
    CONSTRAINT ck_sys_agreement_version_type_status CHECK (client_type BETWEEN 1 AND 3 AND status BETWEEN 1 AND 3),
    CONSTRAINT ck_sys_agreement_version_period CHECK (ISNULL(expires_at) OR (NOT ISNULL(effective_at) AND expires_at > effective_at)),
    CONSTRAINT ck_sys_agreement_version_publish CHECK (status <> 2 OR NOT ISNULL(effective_at))
) ENGINE = InnoDB DEFAULT CHARACTER SET = utf8mb4 COLLATE = utf8mb4_0900_ai_ci
  COMMENT = '顾客与门店小程序的服务协议和隐私政策版本';

CREATE TABLE IF NOT EXISTS sys_config (
    `id` BIGINT UNSIGNED NOT NULL AUTO_INCREMENT COMMENT '主键 ID',
    `tenant_id` BIGINT UNSIGNED NOT NULL COMMENT '芋道租户 ID',
    `store_id` BIGINT UNSIGNED NOT NULL DEFAULT 0 COMMENT '门店 ID，0 为租户默认',
    `config_key` VARCHAR(96) CHARACTER SET ascii COLLATE ascii_bin NOT NULL COMMENT '配置项标识',
    `config_value` JSON NOT NULL COMMENT '配置内容与灰度范围',
    `version_no` INT UNSIGNED NOT NULL DEFAULT 1 COMMENT '配置乐观锁版本',
    `is_deleted` TINYINT UNSIGNED NOT NULL DEFAULT 0 COMMENT '是否逻辑删除',
    `gmt_create` DATETIME(3) NOT NULL DEFAULT CURRENT_TIMESTAMP(3) COMMENT '创建时间 UTC',
    `gmt_modified` DATETIME(3) NOT NULL DEFAULT CURRENT_TIMESTAMP(3) ON UPDATE CURRENT_TIMESTAMP(3) COMMENT '修改时间 UTC',
    PRIMARY KEY (`id`),
    UNIQUE KEY uk_tenant_store_config_key (tenant_id, store_id, config_key(96)),
    CONSTRAINT ck_sys_config_flags CHECK (`is_deleted` IN (0, 1))
) ENGINE = InnoDB DEFAULT CHARACTER SET = utf8mb4 COLLATE = utf8mb4_0900_ai_ci
  COMMENT = '租户和门店的业务配置及功能开关';

CREATE TABLE IF NOT EXISTS sys_file (
    `id` BIGINT UNSIGNED NOT NULL AUTO_INCREMENT COMMENT '主键 ID',
    `tenant_id` BIGINT UNSIGNED NOT NULL COMMENT '芋道租户 ID',
    `bucket_name` VARCHAR(96) CHARACTER SET ascii COLLATE ascii_bin NOT NULL COMMENT '对象存储桶',
    `object_key` VARCHAR(512) CHARACTER SET ascii COLLATE ascii_bin NOT NULL COMMENT '含租户前缀的对象键',
    `object_digest` BINARY(32) NOT NULL COMMENT '供应商、存储桶和对象键的组合指纹',
    `provider_code` VARCHAR(24) CHARACTER SET ascii COLLATE ascii_bin NOT NULL COMMENT '对象存储服务商',
    `content_digest` BINARY(32) NULL COMMENT '原文件 SHA-256',
    `content_type` VARCHAR(96) CHARACTER SET ascii COLLATE ascii_bin NOT NULL COMMENT 'MIME 类型',
    `file_size_byte` BIGINT UNSIGNED NOT NULL COMMENT '文件大小字节数',
    `origin_file_id` BIGINT UNSIGNED NULL COMMENT '压缩或水印前的源文件 ID',
    `security_level` TINYINT UNSIGNED NOT NULL COMMENT '1公开信息 2内部 3敏感 4高敏',
    `retention_until` DATETIME(3) NULL COMMENT '合规留存截止 UTC',
    `expires_at` DATETIME(3) NULL COMMENT '临时文件清理时间 UTC',
    `status` TINYINT UNSIGNED NOT NULL DEFAULT 1 COMMENT '1上传中 2可用 3隔离 4移除',
    `is_deleted` TINYINT UNSIGNED NOT NULL DEFAULT 0 COMMENT '是否逻辑删除',
    `gmt_create` DATETIME(3) NOT NULL DEFAULT CURRENT_TIMESTAMP(3) COMMENT '创建时间 UTC',
    `gmt_modified` DATETIME(3) NOT NULL DEFAULT CURRENT_TIMESTAMP(3) ON UPDATE CURRENT_TIMESTAMP(3) COMMENT '修改时间 UTC',
    PRIMARY KEY (`id`),
    UNIQUE KEY uk_tenant_object_digest (tenant_id, object_digest),
    KEY idx_tenant_origin_id (tenant_id, origin_file_id, is_deleted, id),
    KEY idx_status_expires (is_deleted, status, expires_at, id, retention_until),
    CONSTRAINT ck_sys_file_flags CHECK (`is_deleted` IN (0, 1)),
    CONSTRAINT ck_sys_file_object CHECK (file_size_byte > 0)
) ENGINE = InnoDB DEFAULT CHARACTER SET = utf8mb4 COLLATE = utf8mb4_0900_ai_ci
  COMMENT = '私有对象存储及文件存证元数据';

CREATE TABLE IF NOT EXISTS sys_file_link (
    `id` BIGINT UNSIGNED NOT NULL AUTO_INCREMENT COMMENT '主键 ID',
    `tenant_id` BIGINT UNSIGNED NOT NULL COMMENT '芋道租户 ID',
    `entity_type` VARCHAR(40) CHARACTER SET ascii COLLATE ascii_bin NOT NULL COMMENT '归属实体类型，整备、故障、事故、评价等',
    `entity_id` BIGINT UNSIGNED NOT NULL COMMENT '业务实体 ID',
    `file_id` BIGINT UNSIGNED NOT NULL COMMENT '私有文件 ID',
    `purpose_code` VARCHAR(32) CHARACTER SET ascii COLLATE ascii_bin NOT NULL COMMENT '附件用途',
    `sort_no` SMALLINT UNSIGNED NOT NULL DEFAULT 0 COMMENT '顺序',
    `is_deleted` TINYINT UNSIGNED NOT NULL DEFAULT 0 COMMENT '是否逻辑删除',
    `gmt_create` DATETIME(3) NOT NULL DEFAULT CURRENT_TIMESTAMP(3) COMMENT '创建时间 UTC',
    `gmt_modified` DATETIME(3) NOT NULL DEFAULT CURRENT_TIMESTAMP(3) ON UPDATE CURRENT_TIMESTAMP(3) COMMENT '修改时间 UTC',
    PRIMARY KEY (`id`),
    UNIQUE KEY uk_tenant_entity_file_purpose (tenant_id, entity_type(40), entity_id, file_id, purpose_code(32)),
    KEY idx_tenant_entity_sort (tenant_id, entity_type(40), entity_id, is_deleted, purpose_code(32), sort_no, id),
    KEY idx_tenant_file_id (tenant_id, file_id, is_deleted, id),
    CONSTRAINT ck_sys_file_link_flags CHECK (`is_deleted` IN (0, 1))
) ENGINE = InnoDB DEFAULT CHARACTER SET = utf8mb4 COLLATE = utf8mb4_0900_ai_ci
  COMMENT = '业务单据的附加照片和凭证关联';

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

CREATE TABLE IF NOT EXISTS sys_provider_credential_version (
    id BIGINT UNSIGNED NOT NULL AUTO_INCREMENT COMMENT '主键 ID',
    tenant_id BIGINT UNSIGNED NOT NULL COMMENT '租户 ID',
    account_id BIGINT UNSIGNED NOT NULL COMMENT '接入账号 ID',
    version_no INT UNSIGNED NOT NULL COMMENT '凭据版本',
    nonce BINARY(12) NOT NULL COMMENT 'AES-GCM 随机数',
    ciphertext VARBINARY(8192) NOT NULL COMMENT '含认证标签的凭据密文',
    operator_id BIGINT UNSIGNED NOT NULL COMMENT '轮换操作人',
    gmt_create DATETIME(3) NOT NULL DEFAULT CURRENT_TIMESTAMP(3) COMMENT '创建时间 UTC',
    gmt_modified DATETIME(3) NOT NULL DEFAULT CURRENT_TIMESTAMP(3) ON UPDATE CURRENT_TIMESTAMP(3) COMMENT '修改时间 UTC',
    PRIMARY KEY (id),
    UNIQUE KEY uk_tenant_account_version (tenant_id,account_id,version_no)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_0900_ai_ci COMMENT='第三方服务账号凭据版本';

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

CREATE TABLE IF NOT EXISTS sys_message_template (
    `id` BIGINT UNSIGNED NOT NULL AUTO_INCREMENT COMMENT '主键 ID',
    `tenant_id` BIGINT UNSIGNED NOT NULL COMMENT '芋道租户 ID',
    `store_id` BIGINT UNSIGNED NOT NULL DEFAULT 0 COMMENT '门店 ID，0 为租户默认',
    `template_code` VARCHAR(48) CHARACTER SET ascii COLLATE ascii_bin NOT NULL COMMENT '模板编码',
    `version_no` INT UNSIGNED NOT NULL COMMENT '模板版本',
    `channel_type` TINYINT UNSIGNED NOT NULL COMMENT '1微信订阅消息 2短信 3站内信',
    `provider_account_id` BIGINT UNSIGNED NULL COMMENT '外部通知账号 ID',
    `provider_template_ref` VARCHAR(128) CHARACTER SET ascii COLLATE ascii_bin NULL COMMENT '外部审核模板标识',
    `template_payload` JSON NOT NULL COMMENT '标题、正文、变量及跳转白名单',
    `is_enabled` TINYINT UNSIGNED NOT NULL DEFAULT 1 COMMENT '是否启用',
    `is_deleted` TINYINT UNSIGNED NOT NULL DEFAULT 0 COMMENT '是否逻辑删除',
    `gmt_create` DATETIME(3) NOT NULL DEFAULT CURRENT_TIMESTAMP(3) COMMENT '创建时间 UTC',
    `gmt_modified` DATETIME(3) NOT NULL DEFAULT CURRENT_TIMESTAMP(3) ON UPDATE CURRENT_TIMESTAMP(3) COMMENT '修改时间 UTC',
    PRIMARY KEY (`id`),
    UNIQUE KEY uk_tenant_template_version (tenant_id, store_id, template_code(48), channel_type, version_no),
    CONSTRAINT ck_sys_message_template_flags CHECK (`is_deleted` IN (0, 1) AND `is_enabled` IN (0, 1))
) ENGINE = InnoDB DEFAULT CHARACTER SET = utf8mb4 COLLATE = utf8mb4_0900_ai_ci
  COMMENT = '租户、门店及渠道的通知模板版本';

CREATE TABLE IF NOT EXISTS sys_message (
    `id` BIGINT UNSIGNED NOT NULL AUTO_INCREMENT COMMENT '主键 ID',
    `tenant_id` BIGINT UNSIGNED NOT NULL COMMENT '芋道租户 ID',
    `message_no` VARCHAR(40) CHARACTER SET ascii COLLATE ascii_bin NOT NULL COMMENT '消息业务编号',
    `template_id` BIGINT UNSIGNED NOT NULL COMMENT '消息模板版本 ID',
    `customer_id` BIGINT UNSIGNED NULL COMMENT '收件客户 ID',
    `staff_id` BIGINT UNSIGNED NULL COMMENT '收件员工 ID',
    `entity_type` VARCHAR(40) CHARACTER SET ascii COLLATE ascii_bin NOT NULL COMMENT '来源业务类型',
    `entity_id` BIGINT UNSIGNED NOT NULL COMMENT '来源业务 ID',
    `channel_type` TINYINT UNSIGNED NOT NULL COMMENT '1微信订阅消息 2短信 3站内信',
    `receiver_cipher` VARBINARY(512) NULL COMMENT '外部渠道的具体收件账号密文',
    `render_params` JSON NULL COMMENT '可持久化的脱敏模板参数',
    `next_retry_at` DATETIME(3) NULL COMMENT '重试计划 UTC',
    `sent_at` DATETIME(3) NULL COMMENT '发送时间 UTC',
    `read_at` DATETIME(3) NULL COMMENT '站内信阅读时间 UTC',
    `status` TINYINT UNSIGNED NOT NULL DEFAULT 1 COMMENT '1待发送 2发送中 3已发送 4等待重试 5失败',
    `is_deleted` TINYINT UNSIGNED NOT NULL DEFAULT 0 COMMENT '是否逻辑删除',
    `gmt_create` DATETIME(3) NOT NULL DEFAULT CURRENT_TIMESTAMP(3) COMMENT '创建时间 UTC',
    `gmt_modified` DATETIME(3) NOT NULL DEFAULT CURRENT_TIMESTAMP(3) ON UPDATE CURRENT_TIMESTAMP(3) COMMENT '修改时间 UTC',
    PRIMARY KEY (`id`),
    UNIQUE KEY uk_tenant_message_no (tenant_id, message_no(40)),
    KEY idx_tenant_customer_create (tenant_id, customer_id, is_deleted, gmt_create DESC, id DESC, status, channel_type),
    KEY idx_tenant_staff_create (tenant_id, staff_id, is_deleted, gmt_create DESC, id DESC, status, channel_type),
    KEY idx_status_next_retry (is_deleted, status, next_retry_at, id),
    CONSTRAINT ck_sys_message_flags CHECK (`is_deleted` IN (0, 1)),
    CONSTRAINT ck_sys_message_recipient CHECK ((NOT ISNULL(customer_id) AND ISNULL(staff_id)) OR (ISNULL(customer_id) AND NOT ISNULL(staff_id)))
) ENGINE = InnoDB DEFAULT CHARACTER SET = utf8mb4 COLLATE = utf8mb4_0900_ai_ci
  COMMENT = '统一消息发送、重试及客户站内信';

CREATE TABLE IF NOT EXISTS sys_message_receipt (
    `id` BIGINT UNSIGNED NOT NULL AUTO_INCREMENT COMMENT '主键 ID',
    `tenant_id` BIGINT UNSIGNED NOT NULL COMMENT '芋道租户 ID',
    `message_id` BIGINT UNSIGNED NOT NULL COMMENT '通知消息 ID',
    `attempt_no` SMALLINT UNSIGNED NOT NULL COMMENT '发送尝试序号',
    `receipt_no` SMALLINT UNSIGNED NOT NULL COMMENT '同一尝试中的回执序号',
    `provider_account_id` BIGINT UNSIGNED NULL COMMENT '通知渠道账号 ID',
    `provider_ref` VARCHAR(128) CHARACTER SET ascii COLLATE ascii_bin NULL COMMENT '渠道跟踪标识',
    `receipt_status` TINYINT UNSIGNED NOT NULL COMMENT '1提交 2送达 3失败',
    `received_at` DATETIME(3) NOT NULL COMMENT '接收回执时间 UTC',
    `receipt_payload` JSON NULL COMMENT '脱敏的回执结果或失败原因',
    `is_deleted` TINYINT UNSIGNED NOT NULL DEFAULT 0 COMMENT '是否逻辑删除',
    `gmt_create` DATETIME(3) NOT NULL DEFAULT CURRENT_TIMESTAMP(3) COMMENT '创建时间 UTC',
    `gmt_modified` DATETIME(3) NOT NULL DEFAULT CURRENT_TIMESTAMP(3) COMMENT '修改时间 UTC',
    PRIMARY KEY (`id`),
    UNIQUE KEY uk_tenant_message_attempt_receipt (tenant_id, message_id, attempt_no, receipt_no),
    KEY idx_tenant_provider_receipt (tenant_id, provider_account_id, provider_ref(128), received_at, id),
    CONSTRAINT ck_sys_message_receipt_flags CHECK (`is_deleted` = 0)
) ENGINE = InnoDB DEFAULT CHARACTER SET = utf8mb4 COLLATE = utf8mb4_0900_ai_ci
  COMMENT = '统一消息发送尝试与渠道回执，仅追加';

CREATE TABLE IF NOT EXISTS open_client_app (
    `id` BIGINT UNSIGNED NOT NULL AUTO_INCREMENT COMMENT '主键 ID',
    `tenant_id` BIGINT UNSIGNED NOT NULL COMMENT '芋道租户 ID',
    `channel_id` BIGINT UNSIGNED NOT NULL COMMENT '归因渠道 ID',
    `app_key` CHAR(32) CHARACTER SET ascii COLLATE ascii_bin NOT NULL COMMENT '对外固定长度 AppKey，全平台唯一',
    `app_name` VARCHAR(120) NOT NULL COMMENT '应用名称',
    `environment_type` TINYINT UNSIGNED NOT NULL COMMENT '1沙箱 2生产',
    `qps_limit` INT UNSIGNED NOT NULL DEFAULT 20 COMMENT '默认每秒请求数',
    `burst_limit` INT UNSIGNED NOT NULL DEFAULT 50 COMMENT '突发限额',
    `daily_quota` INT UNSIGNED NULL COMMENT '每日调用配额',
    `status` TINYINT UNSIGNED NOT NULL DEFAULT 1 COMMENT '1待审核 2启用 3暂停 4停用',
    `is_deleted` TINYINT UNSIGNED NOT NULL DEFAULT 0 COMMENT '是否逻辑删除',
    `gmt_create` DATETIME(3) NOT NULL DEFAULT CURRENT_TIMESTAMP(3) COMMENT '创建时间 UTC',
    `gmt_modified` DATETIME(3) NOT NULL DEFAULT CURRENT_TIMESTAMP(3) ON UPDATE CURRENT_TIMESTAMP(3) COMMENT '修改时间 UTC',
    PRIMARY KEY (`id`),
    UNIQUE KEY uk_app_key (app_key),
    KEY idx_tenant_channel_status (tenant_id, channel_id, is_deleted, status),
    CONSTRAINT ck_open_client_app_flags CHECK (`is_deleted` IN (0, 1)),
    CONSTRAINT ck_open_client_app_limits CHECK (qps_limit > 0 AND burst_limit >= qps_limit)
) ENGINE = InnoDB DEFAULT CHARACTER SET = utf8mb4 COLLATE = utf8mb4_0900_ai_ci
  COMMENT = '开放平台渠道应用、环境与配额';

CREATE TABLE IF NOT EXISTS open_client_secret (
    `id` BIGINT UNSIGNED NOT NULL AUTO_INCREMENT COMMENT '主键 ID',
    `tenant_id` BIGINT UNSIGNED NOT NULL COMMENT '芋道租户 ID',
    `app_id` BIGINT UNSIGNED NOT NULL COMMENT '开放平台应用 ID',
    `secret_version` INT UNSIGNED NOT NULL COMMENT '密钥版本号',
    `slot_no` TINYINT UNSIGNED NULL COMMENT '活跃轮换槽位 1 或 2，退役后置空',
    `secret_hash` VARCHAR(255) CHARACTER SET ascii COLLATE ascii_bin NOT NULL COMMENT '用于验证客户端密钥的哈希',
    `secret_ref` VARCHAR(255) CHARACTER SET ascii COLLATE ascii_bin NULL COMMENT '需执行 HMAC 时的密钥管理服务引用',
    `valid_from` DATETIME(3) NOT NULL COMMENT '密钥起效 UTC',
    `valid_until` DATETIME(3) NULL COMMENT '密钥失效 UTC',
    `revoked_at` DATETIME(3) NULL COMMENT '密钥撤销 UTC',
    `is_deleted` TINYINT UNSIGNED NOT NULL DEFAULT 0 COMMENT '是否逻辑删除',
    `gmt_create` DATETIME(3) NOT NULL DEFAULT CURRENT_TIMESTAMP(3) COMMENT '创建时间 UTC',
    `gmt_modified` DATETIME(3) NOT NULL DEFAULT CURRENT_TIMESTAMP(3) ON UPDATE CURRENT_TIMESTAMP(3) COMMENT '修改时间 UTC',
    PRIMARY KEY (`id`),
    UNIQUE KEY uk_tenant_app_version (tenant_id, app_id, secret_version),
    UNIQUE KEY uk_tenant_app_slot (tenant_id, app_id, slot_no),
    CONSTRAINT ck_open_client_secret_flags CHECK (`is_deleted` IN (0, 1)),
    CONSTRAINT ck_open_client_secret_slot CHECK (slot_no IN (1, 2)),
    CONSTRAINT ck_open_client_secret_period CHECK (valid_from < valid_until)
) ENGINE = InnoDB DEFAULT CHARACTER SET = utf8mb4 COLLATE = utf8mb4_0900_ai_ci
  COMMENT = '应用密钥轮换，允许两个有效密钥槽位';

CREATE TABLE IF NOT EXISTS open_app_scope (
    `id` BIGINT UNSIGNED NOT NULL AUTO_INCREMENT COMMENT '主键 ID',
    `tenant_id` BIGINT UNSIGNED NOT NULL COMMENT '芋道租户 ID',
    `app_id` BIGINT UNSIGNED NOT NULL COMMENT '开放平台应用 ID',
    `scope_code` VARCHAR(48) CHARACTER SET ascii COLLATE ascii_bin NOT NULL COMMENT '受授予的接口权限编码',
    `is_deleted` TINYINT UNSIGNED NOT NULL DEFAULT 0 COMMENT '是否逻辑删除',
    `gmt_create` DATETIME(3) NOT NULL DEFAULT CURRENT_TIMESTAMP(3) COMMENT '创建时间 UTC',
    `gmt_modified` DATETIME(3) NOT NULL DEFAULT CURRENT_TIMESTAMP(3) ON UPDATE CURRENT_TIMESTAMP(3) COMMENT '修改时间 UTC',
    PRIMARY KEY (`id`),
    UNIQUE KEY uk_tenant_app_scope (tenant_id, app_id, scope_code(48)),
    CONSTRAINT ck_open_app_scope_flags CHECK (`is_deleted` IN (0, 1))
) ENGINE = InnoDB DEFAULT CHARACTER SET = utf8mb4 COLLATE = utf8mb4_0900_ai_ci
  COMMENT = '应用 API 授权范围';

CREATE TABLE IF NOT EXISTS open_app_ip_rule (
    `id` BIGINT UNSIGNED NOT NULL AUTO_INCREMENT COMMENT '主键 ID',
    `tenant_id` BIGINT UNSIGNED NOT NULL COMMENT '芋道租户 ID',
    `app_id` BIGINT UNSIGNED NOT NULL COMMENT '开放平台应用 ID',
    `ip_family` TINYINT UNSIGNED NOT NULL COMMENT '地址类型，4 或 6',
    `network_address` VARBINARY(16) NOT NULL COMMENT '规范化后的 4 或 16 字节网络地址',
    `prefix_length` TINYINT UNSIGNED NOT NULL COMMENT 'CIDR 前缀长度',
    `is_deleted` TINYINT UNSIGNED NOT NULL DEFAULT 0 COMMENT '是否逻辑删除',
    `gmt_create` DATETIME(3) NOT NULL DEFAULT CURRENT_TIMESTAMP(3) COMMENT '创建时间 UTC',
    `gmt_modified` DATETIME(3) NOT NULL DEFAULT CURRENT_TIMESTAMP(3) ON UPDATE CURRENT_TIMESTAMP(3) COMMENT '修改时间 UTC',
    PRIMARY KEY (`id`),
    UNIQUE KEY uk_tenant_app_network_prefix (tenant_id, app_id, ip_family, network_address, prefix_length),
    CONSTRAINT ck_open_app_ip_rule_flags CHECK (`is_deleted` IN (0, 1)),
    CONSTRAINT ck_open_app_ip_rule_network CHECK ((ip_family = 4 AND OCTET_LENGTH(network_address) = 4 AND prefix_length <= 32) OR (ip_family = 6 AND OCTET_LENGTH(network_address) = 16 AND prefix_length <= 128))
) ENGINE = InnoDB DEFAULT CHARACTER SET = utf8mb4 COLLATE = utf8mb4_0900_ai_ci
  COMMENT = '开放平台应用 IP 白名单，支持 IPv4 与 IPv6 CIDR';

CREATE TABLE IF NOT EXISTS open_idempotency (
    `id` BIGINT UNSIGNED NOT NULL AUTO_INCREMENT COMMENT '主键 ID',
    `tenant_id` BIGINT UNSIGNED NOT NULL COMMENT '芋道租户 ID',
    `caller_type` TINYINT UNSIGNED NOT NULL COMMENT '1客户 2员工 3渠道应用 4系统',
    `caller_id` BIGINT UNSIGNED NOT NULL COMMENT '请求方主体 ID',
    `operation_code` VARCHAR(48) CHARACTER SET ascii COLLATE ascii_bin NOT NULL COMMENT 'HTTP 方法及路由对应的能力编码',
    `key_digest` BINARY(32) NOT NULL COMMENT '客户端 Idempotency-Key 的 SHA-256',
    `request_digest` BINARY(32) NOT NULL COMMENT '规范化请求参数摘要',
    `resource_id` BIGINT UNSIGNED NULL COMMENT '首次产生的业务记录 ID',
    `response_status` SMALLINT UNSIGNED NULL COMMENT '首次结果 HTTP 状态码',
    `response_cipher` VARBINARY(8192) NULL COMMENT '密文的首次响应，限可重试写接口结果',
    `response_file_id` BIGINT UNSIGNED NULL COMMENT '首次结果较大时的私有加密文件 ID',
    `locked_until` DATETIME(3) NULL COMMENT '处理中租约截止 UTC',
    `expires_at` DATETIME(3) NOT NULL COMMENT '幂等有效期终点 UTC，通常 24 小时',
    `status` TINYINT UNSIGNED NOT NULL DEFAULT 1 COMMENT '1处理中 2有可复用结果 3允许恢复执行',
    `is_deleted` TINYINT UNSIGNED NOT NULL DEFAULT 0 COMMENT '是否逻辑删除',
    `gmt_create` DATETIME(3) NOT NULL DEFAULT CURRENT_TIMESTAMP(3) COMMENT '创建时间 UTC',
    `gmt_modified` DATETIME(3) NOT NULL DEFAULT CURRENT_TIMESTAMP(3) ON UPDATE CURRENT_TIMESTAMP(3) COMMENT '修改时间 UTC',
    PRIMARY KEY (`id`),
    UNIQUE KEY uk_tenant_caller_operation_key (tenant_id, caller_type, caller_id, operation_code(48), key_digest),
    KEY idx_expires_at (expires_at, id),
    CONSTRAINT ck_open_idempotency_flags CHECK (`is_deleted` IN (0, 1))
) ENGINE = InnoDB DEFAULT CHARACTER SET = utf8mb4 COLLATE = utf8mb4_0900_ai_ci
  COMMENT = '写接口幂等键、请求摘要与首次执行结果';

CREATE TABLE IF NOT EXISTS open_api_log (
    `id` BIGINT UNSIGNED NOT NULL AUTO_INCREMENT COMMENT '主键 ID',
    `tenant_id` BIGINT UNSIGNED NOT NULL COMMENT '芋道租户 ID',
    `app_id` BIGINT UNSIGNED NULL COMMENT '开放平台应用 ID',
    `trace_id` CHAR(32) CHARACTER SET ascii COLLATE ascii_bin NOT NULL COMMENT '调用链 ID',
    `operation_code` VARCHAR(48) CHARACTER SET ascii COLLATE ascii_bin NOT NULL COMMENT '接口能力编码',
    `http_method` VARCHAR(8) CHARACTER SET ascii COLLATE ascii_bin NOT NULL COMMENT 'HTTP 方法',
    `route_path` VARCHAR(255) CHARACTER SET ascii COLLATE ascii_bin NOT NULL COMMENT '路由模板路径',
    `http_status` SMALLINT UNSIGNED NOT NULL COMMENT 'HTTP 状态码',
    `response_code` INT UNSIGNED NOT NULL COMMENT '平台业务响应码',
    `duration_ms` INT UNSIGNED NOT NULL COMMENT '接口调用毫秒数',
    `ip_address` VARBINARY(16) NULL COMMENT '调用方地址',
    `is_deleted` TINYINT UNSIGNED NOT NULL DEFAULT 0 COMMENT '是否逻辑删除',
    `gmt_create` DATETIME(3) NOT NULL DEFAULT CURRENT_TIMESTAMP(3) COMMENT '创建时间 UTC',
    `gmt_modified` DATETIME(3) NOT NULL DEFAULT CURRENT_TIMESTAMP(3) COMMENT '修改时间 UTC',
    PRIMARY KEY (`id`),
    KEY idx_tenant_app_create (tenant_id, app_id, gmt_create DESC, id DESC, http_status, response_code, duration_ms),
    KEY idx_tenant_trace_id (tenant_id, trace_id),
    KEY idx_gmt_create (gmt_create, id),
    CONSTRAINT ck_open_api_log_flags CHECK (`is_deleted` = 0)
) ENGINE = InnoDB DEFAULT CHARACTER SET = utf8mb4 COLLATE = utf8mb4_0900_ai_ci
  COMMENT = 'API 调用日志和耗时监控，仅追加';

CREATE TABLE IF NOT EXISTS open_callback_inbox (
    `id` BIGINT UNSIGNED NOT NULL AUTO_INCREMENT COMMENT '主键 ID',
    `tenant_id` BIGINT UNSIGNED NOT NULL COMMENT '芋道租户 ID',
    `provider_account_id` BIGINT UNSIGNED NOT NULL COMMENT '第三方接入账号 ID',
    `event_type` VARCHAR(48) CHARACTER SET ascii COLLATE ascii_bin NOT NULL COMMENT '支付、退款、签约、消息等回调类型',
    `event_digest` BINARY(32) NOT NULL COMMENT '三方通知事件唯一键 SHA-256',
    `payload_cipher` VARBINARY(8192) NULL COMMENT '原始敏感回调体的加密内容',
    `payload_file_id` BIGINT UNSIGNED NULL COMMENT '较大回调体的私有文件 ID',
    `resource_id` BIGINT UNSIGNED NULL COMMENT '处理后关联的本地业务 ID',
    `next_retry_at` DATETIME(3) NULL COMMENT '失败恢复执行 UTC',
    `processed_at` DATETIME(3) NULL COMMENT '成功处理时间 UTC',
    `status` TINYINT UNSIGNED NOT NULL DEFAULT 1 COMMENT '1待处理 2处理中 3成功 4等待重试 5失败',
    `is_deleted` TINYINT UNSIGNED NOT NULL DEFAULT 0 COMMENT '是否逻辑删除',
    `gmt_create` DATETIME(3) NOT NULL DEFAULT CURRENT_TIMESTAMP(3) COMMENT '创建时间 UTC',
    `gmt_modified` DATETIME(3) NOT NULL DEFAULT CURRENT_TIMESTAMP(3) ON UPDATE CURRENT_TIMESTAMP(3) COMMENT '修改时间 UTC',
    PRIMARY KEY (`id`),
    UNIQUE KEY uk_tenant_provider_event (tenant_id, provider_account_id, event_type(48), event_digest),
    KEY idx_status_next_retry (is_deleted, status, next_retry_at, id),
    CONSTRAINT ck_open_callback_inbox_flags CHECK (`is_deleted` IN (0, 1))
) ENGINE = InnoDB DEFAULT CHARACTER SET = utf8mb4 COLLATE = utf8mb4_0900_ai_ci
  COMMENT = '验签后的第三方回调接收记录与消费幂等';

CREATE TABLE IF NOT EXISTS open_event_outbox (
    `id` BIGINT UNSIGNED NOT NULL AUTO_INCREMENT COMMENT '主键 ID',
    `tenant_id` BIGINT UNSIGNED NOT NULL COMMENT '芋道租户 ID',
    `event_uid` CHAR(32) CHARACTER SET ascii COLLATE ascii_bin NOT NULL COMMENT '稳定且可对外返回的事件 ID',
    `event_type` VARCHAR(48) CHARACTER SET ascii COLLATE ascii_bin NOT NULL COMMENT '事件编码，例如 order.status_changed',
    `aggregate_type` VARCHAR(32) CHARACTER SET ascii COLLATE ascii_bin NOT NULL COMMENT '来源聚合类型',
    `aggregate_id` BIGINT UNSIGNED NOT NULL COMMENT '聚合对象 ID',
    `aggregate_event_no` INT UNSIGNED NOT NULL COMMENT '该类型事件在聚合上的序号',
    `audience_app_id` BIGINT UNSIGNED NULL COMMENT '对外仅允许投递到授权的目标应用',
    `payload` JSON NOT NULL COMMENT '脱敏业务事件载荷',
    `available_at` DATETIME(3) NOT NULL COMMENT '最早投递 UTC',
    `lease_until` DATETIME(3) NULL COMMENT '发布工作者的消费租约 UTC',
    `retry_count` TINYINT UNSIGNED NOT NULL DEFAULT 0 COMMENT '已重试次数',
    `published_at` DATETIME(3) NULL COMMENT '发布至消息队列时间 UTC',
    `status` TINYINT UNSIGNED NOT NULL DEFAULT 1 COMMENT '1待发 2发布中 3已发 4待重试 5失败',
    `is_deleted` TINYINT UNSIGNED NOT NULL DEFAULT 0 COMMENT '是否逻辑删除',
    `gmt_create` DATETIME(3) NOT NULL DEFAULT CURRENT_TIMESTAMP(3) COMMENT '创建时间 UTC',
    `gmt_modified` DATETIME(3) NOT NULL DEFAULT CURRENT_TIMESTAMP(3) ON UPDATE CURRENT_TIMESTAMP(3) COMMENT '修改时间 UTC',
    PRIMARY KEY (`id`),
    UNIQUE KEY uk_tenant_event_uid (tenant_id, event_uid),
    UNIQUE KEY uk_tenant_aggregate_event (tenant_id, aggregate_type(32), aggregate_id, event_type(48), aggregate_event_no),
    KEY idx_status_available_at (is_deleted, status, available_at, id),
    CONSTRAINT ck_open_event_outbox_flags CHECK (`is_deleted` IN (0, 1))
) ENGINE = InnoDB DEFAULT CHARACTER SET = utf8mb4 COLLATE = utf8mb4_0900_ai_ci
  COMMENT = '本地事务内落库的业务事件与延迟任务投递';

CREATE TABLE IF NOT EXISTS open_event_subscription (
    `id` BIGINT UNSIGNED NOT NULL AUTO_INCREMENT COMMENT '主键 ID',
    `tenant_id` BIGINT UNSIGNED NOT NULL COMMENT '芋道租户 ID',
    `app_id` BIGINT UNSIGNED NOT NULL COMMENT '目标渠道应用 ID',
    `event_type` VARCHAR(48) CHARACTER SET ascii COLLATE ascii_bin NOT NULL COMMENT '订阅事件类型',
    `callback_url` VARCHAR(1024) CHARACTER SET ascii COLLATE ascii_bin NOT NULL COMMENT 'HTTPS 回调地址',
    `sign_secret_ref` VARCHAR(255) CHARACTER SET ascii COLLATE ascii_bin NOT NULL COMMENT '签名密钥引用',
    `is_enabled` TINYINT UNSIGNED NOT NULL DEFAULT 1 COMMENT '是否启用',
    `is_deleted` TINYINT UNSIGNED NOT NULL DEFAULT 0 COMMENT '是否逻辑删除',
    `gmt_create` DATETIME(3) NOT NULL DEFAULT CURRENT_TIMESTAMP(3) COMMENT '创建时间 UTC',
    `gmt_modified` DATETIME(3) NOT NULL DEFAULT CURRENT_TIMESTAMP(3) ON UPDATE CURRENT_TIMESTAMP(3) COMMENT '修改时间 UTC',
    PRIMARY KEY (`id`),
    UNIQUE KEY uk_tenant_app_event (tenant_id, app_id, event_type(48)),
    CONSTRAINT ck_open_event_subscription_flags CHECK (`is_deleted` IN (0, 1) AND `is_enabled` IN (0, 1))
) ENGINE = InnoDB DEFAULT CHARACTER SET = utf8mb4 COLLATE = utf8mb4_0900_ai_ci
  COMMENT = '渠道应用事件订阅和签名目标，二期';

CREATE TABLE IF NOT EXISTS open_event_delivery (
    `id` BIGINT UNSIGNED NOT NULL AUTO_INCREMENT COMMENT '主键 ID',
    `tenant_id` BIGINT UNSIGNED NOT NULL COMMENT '芋道租户 ID',
    `event_id` BIGINT UNSIGNED NOT NULL COMMENT '发件箱事件 ID',
    `subscription_id` BIGINT UNSIGNED NOT NULL COMMENT '订阅 ID',
    `attempt_count` TINYINT UNSIGNED NOT NULL DEFAULT 0 COMMENT '已发尝试数',
    `next_retry_at` DATETIME(3) NULL COMMENT '下次重试 UTC',
    `lease_until` DATETIME(3) NULL COMMENT '回调投递执行租约 UTC',
    `delivered_at` DATETIME(3) NULL COMMENT '成功送达 UTC',
    `status` TINYINT UNSIGNED NOT NULL DEFAULT 1 COMMENT '1待发 2投递中 3已送达 4等待重试 5已耗尽',
    `is_deleted` TINYINT UNSIGNED NOT NULL DEFAULT 0 COMMENT '是否逻辑删除',
    `gmt_create` DATETIME(3) NOT NULL DEFAULT CURRENT_TIMESTAMP(3) COMMENT '创建时间 UTC',
    `gmt_modified` DATETIME(3) NOT NULL DEFAULT CURRENT_TIMESTAMP(3) ON UPDATE CURRENT_TIMESTAMP(3) COMMENT '修改时间 UTC',
    PRIMARY KEY (`id`),
    UNIQUE KEY uk_tenant_event_subscription (tenant_id, event_id, subscription_id),
    KEY idx_status_next_retry (is_deleted, status, next_retry_at, id),
    CONSTRAINT ck_open_event_delivery_flags CHECK (`is_deleted` IN (0, 1)),
    CONSTRAINT ck_open_event_delivery_attempt CHECK (attempt_count <= 8)
) ENGINE = InnoDB DEFAULT CHARACTER SET = utf8mb4 COLLATE = utf8mb4_0900_ai_ci
  COMMENT = '至少一次的回调投递、退避和终态，二期';

CREATE TABLE IF NOT EXISTS open_event_delivery_log (
    `id` BIGINT UNSIGNED NOT NULL AUTO_INCREMENT COMMENT '主键 ID',
    `tenant_id` BIGINT UNSIGNED NOT NULL COMMENT '芋道租户 ID',
    `delivery_id` BIGINT UNSIGNED NOT NULL COMMENT '投递记录 ID',
    `attempt_no` TINYINT UNSIGNED NOT NULL COMMENT '尝试序号',
    `http_status` SMALLINT UNSIGNED NULL COMMENT '对方 HTTP 响应状态',
    `duration_ms` INT UNSIGNED NULL COMMENT '对方响应耗时毫秒数',
    `error_code` VARCHAR(48) CHARACTER SET ascii COLLATE ascii_bin NULL COMMENT '脱敏失败类型',
    `completed_at` DATETIME(3) NOT NULL COMMENT '本次请求结束 UTC',
    `is_deleted` TINYINT UNSIGNED NOT NULL DEFAULT 0 COMMENT '是否逻辑删除',
    `gmt_create` DATETIME(3) NOT NULL DEFAULT CURRENT_TIMESTAMP(3) COMMENT '创建时间 UTC',
    `gmt_modified` DATETIME(3) NOT NULL DEFAULT CURRENT_TIMESTAMP(3) COMMENT '修改时间 UTC',
    PRIMARY KEY (`id`),
    UNIQUE KEY uk_tenant_delivery_attempt (tenant_id, delivery_id, attempt_no),
    CONSTRAINT ck_open_event_delivery_log_flags CHECK (`is_deleted` = 0),
    CONSTRAINT ck_open_event_delivery_log_attempt CHECK (attempt_no BETWEEN 1 AND 8)
) ENGINE = InnoDB DEFAULT CHARACTER SET = utf8mb4 COLLATE = utf8mb4_0900_ai_ci
  COMMENT = '每次回调请求与响应结果，仅追加';

-- 为指定芋道租户初始化默认配置和业务状态字典
SET @haiyu_init_tenant_id = COALESCE(@haiyu_seed_tenant_id, 1);

INSERT INTO sys_config (tenant_id, store_id, config_key, config_value)
VALUES
    (@haiyu_init_tenant_id, 0, 'order.payment_hold_minutes', JSON_OBJECT('value', 30)),
    (@haiyu_init_tenant_id, 0, 'order.archive_after_years', JSON_OBJECT('value', 2)),
    (@haiyu_init_tenant_id, 0, 'open.idempotency_ttl_hours', JSON_OBJECT('value', 24)),
    (@haiyu_init_tenant_id, 0, 'open.access_token_ttl_hours', JSON_OBJECT('value', 2)),
    (@haiyu_init_tenant_id, 0, 'open.webhook_retry', JSON_OBJECT('max_attempts', 8, 'delay_minutes', JSON_ARRAY(1, 5, 30))),
    (@haiyu_init_tenant_id, 0, 'audit.minimum_retention_months', JSON_OBJECT('value', 6))
ON DUPLICATE KEY UPDATE id = id;

INSERT INTO sys_status_dictionary (tenant_id, domain_code, status_code, status_key, display_name, sort_no)
VALUES
    (@haiyu_init_tenant_id, 'rent_order', 1, 'pending_payment', '待支付', 1),
    (@haiyu_init_tenant_id, 'rent_order', 2, 'pending_signature', '待签约', 2),
    (@haiyu_init_tenant_id, 'rent_order', 3, 'pending_pickup', '待取车', 3),
    (@haiyu_init_tenant_id, 'rent_order', 4, 'in_rental', '租赁中', 4),
    (@haiyu_init_tenant_id, 'rent_order', 5, 'pending_return', '待还车', 5),
    (@haiyu_init_tenant_id, 'rent_order', 6, 'pending_settlement', '待结算', 6),
    (@haiyu_init_tenant_id, 'rent_order', 7, 'completed', '已完成', 7),
    (@haiyu_init_tenant_id, 'rent_order', 8, 'cancelled', '已取消', 8),
    (@haiyu_init_tenant_id, 'stock', 1, 'available', '可租', 1),
    (@haiyu_init_tenant_id, 'stock', 2, 'payment_hold', '待支付锁定', 2),
    (@haiyu_init_tenant_id, 'stock', 3, 'booked', '已预订或租赁', 3),
    (@haiyu_init_tenant_id, 'stock', 4, 'blocked', '不可租', 4),
    (@haiyu_init_tenant_id, 'fleet_vehicle', 1, 'available', '可用', 1),
    (@haiyu_init_tenant_id, 'fleet_vehicle', 2, 'rented', '租赁中', 2),
    (@haiyu_init_tenant_id, 'fleet_vehicle', 3, 'preparing', '整备中', 3),
    (@haiyu_init_tenant_id, 'fleet_vehicle', 4, 'repairing', '维修中', 4),
    (@haiyu_init_tenant_id, 'fleet_vehicle', 5, 'disabled', '停用', 5),
    (@haiyu_init_tenant_id, 'fleet_vehicle', 6, 'scrapped', '报废', 6),
    (@haiyu_init_tenant_id, 'rent_task', 1, 'pending_assignment', '待派单', 1),
    (@haiyu_init_tenant_id, 'rent_task', 2, 'pending_acceptance', '待接单', 2),
    (@haiyu_init_tenant_id, 'rent_task', 3, 'in_progress', '执行中', 3),
    (@haiyu_init_tenant_id, 'rent_task', 4, 'completed', '已完成', 4),
    (@haiyu_init_tenant_id, 'rent_task', 5, 'cancelled', '已取消', 5),
    (@haiyu_init_tenant_id, 'rent_handover', 1, 'submitted', '已提交', 1),
    (@haiyu_init_tenant_id, 'rent_handover', 2, 'approved', '稽核通过', 2),
    (@haiyu_init_tenant_id, 'rent_handover', 3, 'rejected', '稽核退回', 3),
    (@haiyu_init_tenant_id, 'rent_contract', 1, 'pending_generation', '待生成', 1),
    (@haiyu_init_tenant_id, 'rent_contract', 2, 'pending_signature', '待签署', 2),
    (@haiyu_init_tenant_id, 'rent_contract', 3, 'signed', '已签署', 3),
    (@haiyu_init_tenant_id, 'rent_contract', 4, 'failed', '失败', 4),
    (@haiyu_init_tenant_id, 'rent_contract', 5, 'revoked', '撤销', 5),
    (@haiyu_init_tenant_id, 'rent_order_change', 1, 'pending_confirmation', '待确认', 1),
    (@haiyu_init_tenant_id, 'rent_order_change', 2, 'pending_adjustment', '待补退', 2),
    (@haiyu_init_tenant_id, 'rent_order_change', 3, 'applied', '已生效', 3),
    (@haiyu_init_tenant_id, 'rent_order_change', 4, 'closed', '取消或拒绝', 4),
    (@haiyu_init_tenant_id, 'rent_incident', 1, 'pending', '待处理', 1),
    (@haiyu_init_tenant_id, 'rent_incident', 2, 'in_progress', '处理中', 2),
    (@haiyu_init_tenant_id, 'rent_incident', 3, 'closed', '已结案', 3),
    (@haiyu_init_tenant_id, 'rent_incident', 4, 'revoked', '撤销', 4),
    (@haiyu_init_tenant_id, 'rent_violation', 1, 'unmatched', '待匹配', 1),
    (@haiyu_init_tenant_id, 'rent_violation', 2, 'pending', '待处理', 2),
    (@haiyu_init_tenant_id, 'rent_violation', 3, 'in_progress', '处理中', 3),
    (@haiyu_init_tenant_id, 'rent_violation', 4, 'processed', '已处理', 4),
    (@haiyu_init_tenant_id, 'rent_violation', 5, 'revoked', '撤销', 5),
    (@haiyu_init_tenant_id, 'fin_payment', 1, 'pending', '待支付', 1),
    (@haiyu_init_tenant_id, 'fin_payment', 2, 'processing', '支付中', 2),
    (@haiyu_init_tenant_id, 'fin_payment', 3, 'paid', '已支付', 3),
    (@haiyu_init_tenant_id, 'fin_payment', 4, 'failed', '失败', 4),
    (@haiyu_init_tenant_id, 'fin_payment', 5, 'closed', '已关闭', 5),
    (@haiyu_init_tenant_id, 'fin_refund', 1, 'pending_approval', '待审批', 1),
    (@haiyu_init_tenant_id, 'fin_refund', 2, 'approved', '已批准', 2),
    (@haiyu_init_tenant_id, 'fin_refund', 3, 'processing', '退款中', 3),
    (@haiyu_init_tenant_id, 'fin_refund', 4, 'succeeded', '成功', 4),
    (@haiyu_init_tenant_id, 'fin_refund', 5, 'retry_wait', '失败待重试', 5),
    (@haiyu_init_tenant_id, 'fin_refund', 6, 'closed', '拒绝或关闭', 6),
    (@haiyu_init_tenant_id, 'fin_deposit', 1, 'pending', '待收取或授权', 1),
    (@haiyu_init_tenant_id, 'fin_deposit', 2, 'held', '已收或已授权', 2),
    (@haiyu_init_tenant_id, 'fin_deposit', 3, 'release_pending', '待退解', 3),
    (@haiyu_init_tenant_id, 'fin_deposit', 4, 'released', '已清退', 4),
    (@haiyu_init_tenant_id, 'fin_deposit', 5, 'deducted', '已抵扣', 5),
    (@haiyu_init_tenant_id, 'fin_deposit', 6, 'closed', '失败或关闭', 6),
    (@haiyu_init_tenant_id, 'fin_settlement', 1, 'pending', '待确认', 1),
    (@haiyu_init_tenant_id, 'fin_settlement', 2, 'unbalanced', '待补退', 2),
    (@haiyu_init_tenant_id, 'fin_settlement', 3, 'settled', '已结清', 3),
    (@haiyu_init_tenant_id, 'fin_settlement', 4, 'revoked', '撤销', 4),
    (@haiyu_init_tenant_id, 'fin_invoice', 1, 'pending', '待审核', 1),
    (@haiyu_init_tenant_id, 'fin_invoice', 2, 'processing', '开票中', 2),
    (@haiyu_init_tenant_id, 'fin_invoice', 3, 'issued', '已开票', 3),
    (@haiyu_init_tenant_id, 'fin_invoice', 4, 'failed', '失败', 4),
    (@haiyu_init_tenant_id, 'fin_invoice', 5, 'voided', '作废', 5),
    (@haiyu_init_tenant_id, 'coupon', 1, 'available', '可使用', 1),
    (@haiyu_init_tenant_id, 'coupon', 2, 'held', '已占用', 2),
    (@haiyu_init_tenant_id, 'coupon', 3, 'redeemed', '已核销', 3),
    (@haiyu_init_tenant_id, 'coupon', 4, 'expired', '已过期', 4),
    (@haiyu_init_tenant_id, 'coupon', 5, 'voided', '作废', 5),
    (@haiyu_init_tenant_id, 'cust_verification', 1, 'pending', '待核验', 1),
    (@haiyu_init_tenant_id, 'cust_verification', 2, 'verified', '通过', 2),
    (@haiyu_init_tenant_id, 'cust_verification', 3, 'rejected', '拒绝', 3),
    (@haiyu_init_tenant_id, 'cust_verification', 4, 'invalidated', '失效', 4),
    (@haiyu_init_tenant_id, 'svc_ticket', 1, 'unassigned', '待分配', 1),
    (@haiyu_init_tenant_id, 'svc_ticket', 2, 'processing', '处理中', 2),
    (@haiyu_init_tenant_id, 'svc_ticket', 3, 'escalated', '已升级', 3),
    (@haiyu_init_tenant_id, 'svc_ticket', 4, 'closed', '已结单', 4),
    (@haiyu_init_tenant_id, 'open_outbox', 1, 'pending', '待发', 1),
    (@haiyu_init_tenant_id, 'open_outbox', 2, 'processing', '发布中', 2),
    (@haiyu_init_tenant_id, 'open_outbox', 3, 'published', '已发', 3),
    (@haiyu_init_tenant_id, 'open_outbox', 4, 'retry_wait', '待重试', 4),
    (@haiyu_init_tenant_id, 'open_outbox', 5, 'failed', '失败', 5),
    (@haiyu_init_tenant_id, 'rent_handover_code', 1, 'issued', '已发放', 1),
    (@haiyu_init_tenant_id, 'rent_handover_code', 2, 'consumed', '已核销', 2),
    (@haiyu_init_tenant_id, 'rent_handover_code', 3, 'revoked', '已撤销', 3),
    (@haiyu_init_tenant_id, 'rent_handover_code', 4, 'expired', '已失效', 4),
    (@haiyu_init_tenant_id, 'sys_agreement_version', 1, 'draft', '草稿', 1),
    (@haiyu_init_tenant_id, 'sys_agreement_version', 2, 'published', '已发布', 2),
    (@haiyu_init_tenant_id, 'sys_agreement_version', 3, 'disabled', '停用', 3)
ON DUPLICATE KEY UPDATE id = id;

SET @haiyu_init_tenant_id = NULL;

-- 小程序数据复用约定
-- 小程序身份关联复用 cust_social_identity，微信应用配置通过芋道三方客户端管理。
-- 门店弱网草稿留在客户端，恢复网络后使用 open_idempotency 记录请求和结果。
-- 交接、整备和故障单保留移动请求指纹，避免通用幂等记录过期后重复生成单据。
-- 取还车码签发与核销、协议文档发布均由业务服务执行，并校验当前租户和主体范围。

-- 高频接口的覆盖查询示例
-- id 用于同一排序时间下的稳定游标。可选状态不传时采用相应的不带状态查询。
-- ORD-03 门店按状态查订单
-- SELECT id, order_no, status, payable_cent, vehicle_id, customer_id, gmt_create
-- FROM rent_rental_order
-- WHERE tenant_id = ? AND store_id = ? AND is_deleted = 0 AND status = ?
-- ORDER BY gmt_create DESC, id DESC LIMIT ?;
-- 门店端按今日或本周查询订单，状态筛选未传时使用创建时间范围
-- SELECT id, order_no, status, payable_cent, vehicle_id, customer_id, gmt_create
-- FROM rent_rental_order USE INDEX (idx_tenant_store_create)
-- WHERE tenant_id = ? AND store_id = ? AND is_deleted = 0
--   AND gmt_create >= ? AND gmt_create < ?
-- ORDER BY gmt_create DESC, id DESC LIMIT ?;
-- ORD-03 客户订单列表
-- SELECT id, order_no, status, store_id, payable_cent, gmt_create
-- FROM rent_rental_order USE INDEX (idx_tenant_customer_create)
-- WHERE tenant_id = ? AND customer_id = ? AND is_deleted = 0
-- ORDER BY gmt_create DESC, id DESC LIMIT ?;
-- VEH-02 固定门店和车型逐日筛选候选库存，天数等于所需库存日数时该车才可租
-- SELECT vehicle_id, COUNT(*) AS available_day_count
-- FROM rent_stock_calendar
-- WHERE tenant_id = ? AND store_id = ? AND model_id = ? AND is_deleted = 0
--   AND stock_status = 1 AND stock_date >= ? AND stock_date < ?
-- GROUP BY vehicle_id HAVING COUNT(*) = ?;
-- PRC-02 价格日历
-- SELECT price_date, daily_price_cent, plan_id
-- FROM rent_price_calendar
-- WHERE tenant_id = ? AND store_id = ? AND model_id = ? AND is_deleted = 0
--   AND price_date >= ? AND price_date < ? ORDER BY price_date;
-- FUL-01 门店分状态待办
-- SELECT id, order_id, vehicle_id, task_type, assignee_staff_id, plan_at
-- FROM rent_fulfillment_task
-- WHERE tenant_id = ? AND store_id = ? AND is_deleted = 0 AND status = ?
--   AND plan_at >= ? AND plan_at < ? ORDER BY plan_at, id LIMIT ?;
-- 资金台账导出，追加流水的 is_deleted 由约束固定为 0
-- SELECT id, booked_at, account_type, direction, amount_cent, currency_code
-- FROM fin_fund_ledger
-- WHERE tenant_id = ? AND store_id = ? AND booked_at >= ? AND booked_at < ?
-- ORDER BY booked_at, id LIMIT ?;
-- VIO-01 按车牌和时间查违章
-- SELECT id, occurred_at, vehicle_id, order_id, status
-- FROM rent_violation
-- WHERE tenant_id = ? AND plate_no = ? AND is_deleted = 0
--   AND occurred_at >= ? AND occurred_at < ? ORDER BY occurred_at DESC, id DESC LIMIT ?;

SET SESSION auto_increment_increment = @haiyu_saved_auto_increment_increment;
SET SESSION auto_increment_offset = @haiyu_saved_auto_increment_offset;
SET SESSION sql_mode = @haiyu_saved_sql_mode;
SET SESSION time_zone = @haiyu_saved_time_zone;
SET SESSION character_set_client = @haiyu_saved_character_set_client;
SET SESSION character_set_connection = @haiyu_saved_character_set_connection;
SET SESSION character_set_results = @haiyu_saved_character_set_results;
SET SESSION collation_connection = @haiyu_saved_collation_connection;
