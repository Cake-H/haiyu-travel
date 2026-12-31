-- 追加核对证据，不回填、不覆盖原对账批次及核销结果。
CREATE TABLE IF NOT EXISTS fin_recon_followup (
    id BIGINT UNSIGNED NOT NULL AUTO_INCREMENT,
    tenant_id BIGINT UNSIGNED NOT NULL,
    batch_id BIGINT UNSIGNED NOT NULL,
    entry_id BIGINT UNSIGNED NOT NULL COMMENT '关联原差异或新增差异明细',
    ledger_id BIGINT UNSIGNED NULL COMMENT '迟到的业务分录',
    source_file_id BIGINT UNSIGNED NULL COMMENT '渠道证据私有文件版本',
    file_row INT UNSIGNED NULL,
    staff_id BIGINT UNSIGNED NULL,
    provider_trade_no VARCHAR(128) CHARACTER SET ascii COLLATE ascii_bin NULL,
    source_line_no INT UNSIGNED NOT NULL,
    evidence_key VARCHAR(68) CHARACTER SET ascii COLLATE ascii_bin NOT NULL,
    is_deleted TINYINT UNSIGNED NOT NULL DEFAULT 0,
    gmt_create DATETIME(3) NOT NULL DEFAULT CURRENT_TIMESTAMP(3),
    gmt_modified DATETIME(3) NOT NULL DEFAULT CURRENT_TIMESTAMP(3) ON UPDATE CURRENT_TIMESTAMP(3),
    PRIMARY KEY (id),
    UNIQUE KEY uk_batch_evidence (tenant_id,batch_id,evidence_key),
    UNIQUE KEY uk_batch_ledger (tenant_id,batch_id,ledger_id),
    KEY idx_batch_trade (tenant_id,batch_id,provider_trade_no,source_line_no),
    KEY idx_entry_staff (tenant_id,entry_id,staff_id)
) ENGINE=InnoDB COMMENT='已结束批次的迟到证据及渠道补充文件';
