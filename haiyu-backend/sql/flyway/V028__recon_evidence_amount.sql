-- 先核实 027 表结构及恢复证据。仅追加补件字段，旧文件不推断金额，保留原始证据。
SET @haiyu_028 = IF(EXISTS (
    SELECT 1 FROM information_schema.columns WHERE table_schema=DATABASE()
      AND table_name='fin_recon_followup' AND column_name='provider_cent'
), 'SELECT 1', 'ALTER TABLE fin_recon_followup
    ADD COLUMN provider_cent BIGINT NULL COMMENT ''追加证据中的渠道分'',
    ADD COLUMN bank_cent BIGINT NULL COMMENT ''追加证据中的银行到账分'',
    ADD COLUMN currency_code CHAR(3) CHARACTER SET ascii COLLATE ascii_bin NULL COMMENT ''追加证据币种'',
    ADD COLUMN source_order_no VARCHAR(128) NULL COMMENT ''追加证据中的订单号'',
    ADD KEY idx_entry_evidence (tenant_id,entry_id,is_deleted,id)');
PREPARE haiyu_028_stmt FROM @haiyu_028;
EXECUTE haiyu_028_stmt;
DEALLOCATE PREPARE haiyu_028_stmt;
SET @haiyu_028 = NULL;
