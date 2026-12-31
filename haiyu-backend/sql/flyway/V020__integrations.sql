CREATE TABLE IF NOT EXISTS sys_mini_wechat_binding (
    id BIGINT UNSIGNED NOT NULL AUTO_INCREMENT COMMENT '主键',
    tenant_id BIGINT UNSIGNED NOT NULL COMMENT '企业',
    account_id BIGINT UNSIGNED NOT NULL COMMENT '不可换 AppID 的小程序账号',
    member_id BIGINT UNSIGNED NOT NULL COMMENT '会员',
    open_id VARCHAR(128) CHARACTER SET ascii COLLATE ascii_bin NOT NULL COMMENT '该应用用户标识',
    gmt_create DATETIME(3) NOT NULL DEFAULT CURRENT_TIMESTAMP(3) COMMENT '绑定时间 UTC',
    gmt_modified DATETIME(3) NOT NULL DEFAULT CURRENT_TIMESTAMP(3) ON UPDATE CURRENT_TIMESTAMP(3) COMMENT '修改时间 UTC',
    PRIMARY KEY (id),
    UNIQUE KEY uk_member (tenant_id,account_id,member_id),
    UNIQUE KEY uk_open (tenant_id,account_id,open_id)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COMMENT='租户小程序会员绑定，不保存登录码、会话密钥和令牌';

-- 海域 020。与原有 002/004/005 共用账号、密文版本、授权。无默认凭据。
CREATE TABLE IF NOT EXISTS sys_provider_audit (
    id BIGINT UNSIGNED NOT NULL AUTO_INCREMENT COMMENT '主键',
    tenant_id BIGINT UNSIGNED NOT NULL COMMENT '企业',
    account_id BIGINT UNSIGNED NOT NULL COMMENT '接入账号',
    operator_id BIGINT UNSIGNED NOT NULL COMMENT '管理员',
    action_code VARCHAR(24) CHARACTER SET ascii NOT NULL COMMENT '操作',
    version_no INT UNSIGNED NOT NULL COMMENT '凭据版本，0 为未配置',
    gmt_create DATETIME(3) NOT NULL DEFAULT CURRENT_TIMESTAMP(3) COMMENT '操作时间 UTC',
    gmt_modified DATETIME(3) NOT NULL DEFAULT CURRENT_TIMESTAMP(3) ON UPDATE CURRENT_TIMESTAMP(3) COMMENT '更新时间 UTC',
    PRIMARY KEY (id),
    KEY idx_account (tenant_id,account_id,id)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COMMENT='第三方账号操作记录，不含凭据与报文';

CREATE TABLE IF NOT EXISTS sys_provider_dispatch (
    id BIGINT UNSIGNED NOT NULL AUTO_INCREMENT COMMENT '主键',
    tenant_id BIGINT UNSIGNED NOT NULL COMMENT '企业',
    job_key VARCHAR(80) CHARACTER SET ascii COLLATE ascii_bin NOT NULL COMMENT '业务幂等键',
    retry_at DATETIME(3) NOT NULL COMMENT '下次领取时间 UTC',
    attempts INT UNSIGNED NOT NULL DEFAULT 0 COMMENT '已尝试次数',
    is_done TINYINT UNSIGNED NOT NULL DEFAULT 0 COMMENT '是否完成',
    gmt_create DATETIME(3) NOT NULL DEFAULT CURRENT_TIMESTAMP(3) COMMENT '创建时间 UTC',
    gmt_modified DATETIME(3) NOT NULL DEFAULT CURRENT_TIMESTAMP(3) ON UPDATE CURRENT_TIMESTAMP(3) COMMENT '更新时间 UTC',
    PRIMARY KEY (id),
    UNIQUE KEY uk_job (tenant_id,job_key),
    KEY idx_retry (tenant_id,is_done,retry_at)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COMMENT='小程序第三方任务租约与重试';
