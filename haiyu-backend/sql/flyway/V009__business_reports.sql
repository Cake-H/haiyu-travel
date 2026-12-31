-- 支付日报的租户、状态、成功日期范围索引。可重复执行。
SET @haiyu_report_sql = IF(EXISTS(
    SELECT 1 FROM information_schema.statistics
    WHERE table_schema=DATABASE() AND table_name='pay_order' AND index_name='idx_tenant_paid_daily'
), 'SELECT 1', 'ALTER TABLE pay_order ADD KEY idx_tenant_paid_daily (tenant_id, deleted, status, success_time, price)');
PREPARE haiyu_report_stmt FROM @haiyu_report_sql;
EXECUTE haiyu_report_stmt;
DEALLOCATE PREPARE haiyu_report_stmt;

SET @haiyu_report_sql = IF(EXISTS(
    SELECT 1 FROM information_schema.statistics
    WHERE table_schema=DATABASE() AND table_name='pay_refund' AND index_name='idx_tenant_refund_daily'
), 'SELECT 1', 'ALTER TABLE pay_refund ADD KEY idx_tenant_refund_daily (tenant_id, deleted, status, success_time, refund_price)');
PREPARE haiyu_report_stmt FROM @haiyu_report_sql;
EXECUTE haiyu_report_stmt;
DEALLOCATE PREPARE haiyu_report_stmt;

SET @haiyu_report_sql=NULL;

START TRANSACTION;
SET @haiyu_report_parent=(SELECT MIN(id) FROM system_menu WHERE path='/report' AND parent_id=0 AND deleted=0);
INSERT INTO system_menu (name,permission,type,sort,parent_id,path,icon,component,component_name,visible)
SELECT '经营日报','haiyu:report:query',2,40,@haiyu_report_parent,'reports','ep:data-analysis','haiyu/report/index','HaiyuBusinessReport',1
WHERE @haiyu_report_parent IS NOT NULL
AND NOT EXISTS(SELECT 1 FROM system_menu WHERE deleted=0 AND permission='haiyu:report:query');

SET @haiyu_report_menu=(SELECT MIN(id) FROM system_menu WHERE permission='haiyu:report:query' AND deleted=0);
INSERT INTO system_menu (name,permission,type,sort,parent_id)
SELECT ops.title,ops.permission,3,ops.sort_no,@haiyu_report_menu FROM (
    SELECT '门店订单日报' AS title,'haiyu:report:orders' AS permission,1 AS sort_no
    UNION ALL SELECT '支付收退款日报','haiyu:report:payment',2
) ops
WHERE @haiyu_report_menu IS NOT NULL
AND NOT EXISTS(SELECT 1 FROM system_menu m WHERE m.permission=ops.permission AND m.deleted=0);
COMMIT;
SET @haiyu_report_parent=NULL,@haiyu_report_menu=NULL;
