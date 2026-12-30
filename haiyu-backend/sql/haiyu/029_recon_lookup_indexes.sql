-- 仅为迟到核对和未关联退款增加索引。执行前核对同名索引列顺序、表容量与在线 DDL 窗口。

SET @haiyu_029 = IF(EXISTS (
    SELECT 1 FROM information_schema.statistics WHERE table_schema=DATABASE()
      AND table_name='fin_payment' AND index_name='idx_tenant_account_paid'
), 'SELECT 1', 'ALTER TABLE fin_payment ADD INDEX idx_tenant_account_paid
    (tenant_id,provider_account_id,is_deleted,status,paid_at,id,amount_cent), ALGORITHM=INPLACE, LOCK=NONE');
PREPARE haiyu_029_stmt FROM @haiyu_029;
EXECUTE haiyu_029_stmt;
DEALLOCATE PREPARE haiyu_029_stmt;

SET @haiyu_029 = IF(EXISTS (
    SELECT 1 FROM information_schema.statistics WHERE table_schema=DATABASE()
      AND table_name='fin_refund' AND index_name='idx_tenant_account_refunded'
), 'SELECT 1', 'ALTER TABLE fin_refund ADD INDEX idx_tenant_account_refunded
    (tenant_id,provider_account_id,is_deleted,status,refunded_at,id,payment_id,refund_cent), ALGORITHM=INPLACE, LOCK=NONE');
PREPARE haiyu_029_stmt FROM @haiyu_029;
EXECUTE haiyu_029_stmt;
DEALLOCATE PREPARE haiyu_029_stmt;

SET @haiyu_029 = IF(EXISTS (
    SELECT 1 FROM information_schema.statistics WHERE table_schema=DATABASE()
      AND table_name='fin_refund' AND index_name='idx_tenant_unbound_refund'
), 'SELECT 1', 'ALTER TABLE fin_refund ADD INDEX idx_tenant_unbound_refund
    (tenant_id,status,is_deleted,pay_refund_id,gmt_modified,id), ALGORITHM=INPLACE, LOCK=NONE');
PREPARE haiyu_029_stmt FROM @haiyu_029;
EXECUTE haiyu_029_stmt;
DEALLOCATE PREPARE haiyu_029_stmt;
SET @haiyu_029 = NULL;
