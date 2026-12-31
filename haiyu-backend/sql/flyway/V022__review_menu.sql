-- 菜单和按钮按套餐、角色显式授权，不向现有角色自动授予复核权限。
SET @review_parent=(SELECT MIN(id) FROM system_menu WHERE parent_id=0 AND path='/haiyu' AND deleted=0);
INSERT INTO system_menu(name,permission,type,sort,parent_id,path,icon,component,component_name)
SELECT '履约与财务复核','haiyu:review:query',2,30,@review_parent,'review','ep:checked','haiyu/review/index','HaiyuReview'
WHERE @review_parent IS NOT NULL AND NOT EXISTS(SELECT 1 FROM system_menu WHERE deleted=0 AND permission='haiyu:review:query');
SET @review_menu=(SELECT MIN(id) FROM system_menu WHERE permission='haiyu:review:query' AND deleted=0);
INSERT INTO system_menu(name,permission,type,sort,parent_id)
SELECT ops.title,CONCAT('haiyu:review:',ops.code),3,ops.seq,@review_menu FROM (
 SELECT '履约稽核' title,'operate' code,1 seq UNION ALL SELECT '退款初审','first',2
 UNION ALL SELECT '财务复核','finance',3 UNION ALL SELECT '费率及模板','configure',4
 UNION ALL SELECT '渠道任务处置','dispatch',5
) ops WHERE @review_menu IS NOT NULL AND NOT EXISTS(
 SELECT 1 FROM system_menu WHERE deleted=0 AND permission=CONCAT('haiyu:review:',ops.code));
SET @review_parent=NULL,@review_menu=NULL;
