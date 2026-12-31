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
