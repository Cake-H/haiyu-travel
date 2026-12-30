-- 阶段 7 可选菜单增量。只登记按钮，不授予套餐和角色，不自动执行。
SET @review_menu=(SELECT MIN(id) FROM system_menu WHERE permission='haiyu:review:query' AND deleted=0);
INSERT INTO system_menu(name,permission,type,sort,parent_id)
SELECT ops.title,CONCAT('haiyu:finance:',ops.code),3,ops.seq,@review_menu FROM (
 SELECT '账单导入' title,'import' code,6 seq UNION ALL SELECT '差异处置','propose',7
 UNION ALL SELECT '差异核销','resolve',8 UNION ALL SELECT '押金任务','deposit-query',9
 UNION ALL SELECT '押金申请','deposit-request',10 UNION ALL SELECT '押金初审','deposit-first',11
 UNION ALL SELECT '押金复核及争议','deposit-finance',12
) ops WHERE @review_menu IS NOT NULL AND NOT EXISTS(
 SELECT 1 FROM system_menu WHERE deleted=0 AND permission=CONCAT('haiyu:finance:',ops.code));
SET @review_menu=NULL;
