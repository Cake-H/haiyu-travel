-- MySQL 8.0.16+，根据本版本模块实体和回归测试结构迁移。使用既有报表菜单和字典。

CREATE TABLE IF NOT EXISTS report_go_view_project (
    `id` bigint NOT NULL AUTO_INCREMENT,
    `name` VARCHAR(128) NOT NULL,
    `pic_url` VARCHAR(512),
    `content` MEDIUMTEXT,
    `status` VARCHAR(128) NOT NULL,
    `remark` VARCHAR(512),
    `creator` VARCHAR(128) DEFAULT '',
    `create_time` datetime NOT NULL DEFAULT CURRENT_TIMESTAMP,
    `updater` VARCHAR(128) DEFAULT '',
    `update_time` datetime NOT NULL DEFAULT CURRENT_TIMESTAMP ON UPDATE CURRENT_TIMESTAMP,
    `deleted` BIT(1) NOT NULL DEFAULT b'0',
    tenant_id BIGINT NOT NULL COMMENT '租户 ID',
    PRIMARY KEY (`id`),
    KEY idx_go_view_tenant (tenant_id,deleted,id)
) ENGINE=InnoDB DEFAULT CHARACTER SET=utf8mb4 COLLATE=utf8mb4_0900_ai_ci COMMENT='GoView 项目表';

CREATE TABLE IF NOT EXISTS report_ureport_file (
    `id` bigint NOT NULL AUTO_INCREMENT,
    `name` varchar(128) NOT NULL,
    `content` MEDIUMTEXT NOT NULL,
    `creator` VARCHAR(128) DEFAULT '',
    `create_time` datetime NOT NULL DEFAULT CURRENT_TIMESTAMP,
    `updater` VARCHAR(128) DEFAULT '',
    `update_time` datetime NOT NULL DEFAULT CURRENT_TIMESTAMP ON UPDATE CURRENT_TIMESTAMP,
    `deleted` BIT(1) NOT NULL DEFAULT b'0',
    `tenant_id` bigint NOT NULL,
    PRIMARY KEY (`id`),
    active_name VARCHAR(128) GENERATED ALWAYS AS (IF(deleted=b'0',name,NULL)) STORED,
    UNIQUE KEY uk_ureport_tenant_name (tenant_id,active_name),
    KEY idx_ureport_tenant (tenant_id,deleted,id)
) ENGINE=InnoDB DEFAULT CHARACTER SET=utf8mb4 COLLATE=utf8mb4_0900_ai_ci COMMENT='UReport2 报表模板表';

CREATE TABLE IF NOT EXISTS report_aj_report (
    `id` bigint NOT NULL AUTO_INCREMENT,
    `code` varchar(50) NOT NULL,
    `name` varchar(100) NOT NULL,
    `group_name` varchar(100) DEFAULT '',
    `type` varchar(20) NOT NULL,
    `pic_url` varchar(512) DEFAULT '',
    `description` varchar(255) DEFAULT '',
    `author` varchar(512) DEFAULT '',
    `download_count` bigint NOT NULL DEFAULT 0,
    `status` tinyint NOT NULL DEFAULT 0,
    `view_scope` tinyint NOT NULL DEFAULT 0,
    `view_user_ids` varchar(1024),
    `view_role_ids` varchar(1024),
    `set_codes` varchar(2048),
    `set_param` varchar(1024),
    `content` MEDIUMTEXT,
    `version` int NOT NULL DEFAULT 0,
    `creator` varchar(64) DEFAULT '',
    `create_time` datetime NOT NULL DEFAULT CURRENT_TIMESTAMP,
    `updater` varchar(64) DEFAULT '',
    `update_time` datetime NOT NULL DEFAULT CURRENT_TIMESTAMP ON UPDATE CURRENT_TIMESTAMP,
    `deleted` BIT(1) NOT NULL DEFAULT b'0',
    `tenant_id` bigint NOT NULL,
    `active_code` varchar(50) GENERATED ALWAYS AS (CASE WHEN `deleted` = b'0' THEN `code` ELSE NULL END),
    PRIMARY KEY (`id`),
    UNIQUE KEY uk_report_aj_report_active_code (tenant_id,active_code),
    KEY idx_aj_report_tenant_type (tenant_id,deleted,type,id)
) ENGINE=InnoDB DEFAULT CHARACTER SET=utf8mb4 COLLATE=utf8mb4_0900_ai_ci COMMENT='AJ 报表表';

CREATE TABLE IF NOT EXISTS report_aj_data_set (
    `id` bigint NOT NULL AUTO_INCREMENT,
    `code` varchar(50) NOT NULL,
    `name` varchar(100) NOT NULL,
    `description` varchar(255) DEFAULT '',
    `type` varchar(10) NOT NULL,
    `source_code` varchar(50) DEFAULT '',
    `query` MEDIUMTEXT,
    `sample_result` MEDIUMTEXT,
    `status` tinyint NOT NULL DEFAULT 0,
    `cache_time` int NOT NULL DEFAULT 0,
    `version` int NOT NULL DEFAULT 0,
    `creator` varchar(64) DEFAULT '',
    `create_time` datetime NOT NULL DEFAULT CURRENT_TIMESTAMP,
    `updater` varchar(64) DEFAULT '',
    `update_time` datetime NOT NULL DEFAULT CURRENT_TIMESTAMP ON UPDATE CURRENT_TIMESTAMP,
    `deleted` BIT(1) NOT NULL DEFAULT b'0',
    `tenant_id` bigint NOT NULL,
    PRIMARY KEY (`id`),
    KEY idx_aj_data_set_code (tenant_id,code,deleted)
) ENGINE=InnoDB DEFAULT CHARACTER SET=utf8mb4 COLLATE=utf8mb4_0900_ai_ci COMMENT='AJ 数据集表';

CREATE TABLE IF NOT EXISTS report_aj_data_set_param (
    `id` bigint NOT NULL AUTO_INCREMENT,
    `set_code` varchar(50) NOT NULL,
    `name` varchar(50) NOT NULL,
    `description` varchar(100),
    `type` varchar(255),
    `sample_value` varchar(1080),
    `required` BIT(1) NOT NULL DEFAULT b'1',
    `validation_script` varchar(2048),
    `sort` int NOT NULL DEFAULT 0,
    `creator` varchar(64) DEFAULT '',
    `create_time` datetime NOT NULL DEFAULT CURRENT_TIMESTAMP,
    `updater` varchar(64) DEFAULT '',
    `update_time` datetime NOT NULL DEFAULT CURRENT_TIMESTAMP ON UPDATE CURRENT_TIMESTAMP,
    `deleted` BIT(1) NOT NULL DEFAULT b'0',
    `tenant_id` bigint NOT NULL,
    PRIMARY KEY (`id`),
    KEY idx_aj_param_set (tenant_id,set_code,deleted,sort)
) ENGINE=InnoDB DEFAULT CHARACTER SET=utf8mb4 COLLATE=utf8mb4_0900_ai_ci COMMENT='AJ 数据集查询参数表';

CREATE TABLE IF NOT EXISTS report_aj_data_set_transform (
    `id` bigint NOT NULL AUTO_INCREMENT,
    `set_code` varchar(50) NOT NULL,
    `type` varchar(50) NOT NULL,
    `transform_script` varchar(10800),
    `stage` varchar(16) NOT NULL DEFAULT 'after',
    `sort` int NOT NULL DEFAULT 0,
    `creator` varchar(64) DEFAULT '',
    `create_time` datetime NOT NULL DEFAULT CURRENT_TIMESTAMP,
    `updater` varchar(64) DEFAULT '',
    `update_time` datetime NOT NULL DEFAULT CURRENT_TIMESTAMP ON UPDATE CURRENT_TIMESTAMP,
    `deleted` BIT(1) NOT NULL DEFAULT b'0',
    `tenant_id` bigint NOT NULL,
    PRIMARY KEY (`id`),
    KEY idx_aj_transform_set (tenant_id,set_code,deleted,sort)
) ENGINE=InnoDB DEFAULT CHARACTER SET=utf8mb4 COLLATE=utf8mb4_0900_ai_ci COMMENT='AJ 数据集数据转换表';

CREATE TABLE IF NOT EXISTS report_aj_data_source (
    `id` bigint NOT NULL AUTO_INCREMENT,
    `code` varchar(100) NOT NULL,
    `name` varchar(100) NOT NULL,
    `description` varchar(255) DEFAULT '',
    `type` varchar(50) NOT NULL,
    `config` varchar(2048) NOT NULL,
    `status` tinyint NOT NULL DEFAULT 0,
    `version` int NOT NULL DEFAULT 0,
    `creator` varchar(64) DEFAULT '',
    `create_time` datetime NOT NULL DEFAULT CURRENT_TIMESTAMP,
    `updater` varchar(64) DEFAULT '',
    `update_time` datetime NOT NULL DEFAULT CURRENT_TIMESTAMP ON UPDATE CURRENT_TIMESTAMP,
    `deleted` BIT(1) NOT NULL DEFAULT b'0',
    `tenant_id` bigint NOT NULL,
    PRIMARY KEY (`id`),
    KEY idx_aj_data_source_code (tenant_id,code,deleted)
) ENGINE=InnoDB DEFAULT CHARACTER SET=utf8mb4 COLLATE=utf8mb4_0900_ai_ci COMMENT='AJ 数据源表';

CREATE TABLE IF NOT EXISTS report_aj_share (
    `id` bigint NOT NULL AUTO_INCREMENT,
    `code` varchar(50) NOT NULL,
    `valid_days` int,
    `expire_time` datetime,
    `token_seed` varchar(255),
    `url` varchar(100),
    `password` varchar(10),
    `report_code` varchar(50) NOT NULL,
    `report_type` varchar(20),
    `report_name` varchar(100),
    `creator` varchar(64) DEFAULT '',
    `create_time` datetime NOT NULL DEFAULT CURRENT_TIMESTAMP,
    `updater` varchar(64) DEFAULT '',
    `update_time` datetime NOT NULL DEFAULT CURRENT_TIMESTAMP ON UPDATE CURRENT_TIMESTAMP,
    `deleted` BIT(1) NOT NULL DEFAULT b'0',
    `tenant_id` bigint NOT NULL,
    PRIMARY KEY (`id`),
    UNIQUE KEY uk_report_aj_share_code (code),
    KEY idx_aj_share_tenant (tenant_id,deleted,id)
) ENGINE=InnoDB DEFAULT CHARACTER SET=utf8mb4 COLLATE=utf8mb4_0900_ai_ci COMMENT='AJ 报表分享表';
