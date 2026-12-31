-- 企业工作台只读工单数量。由平台管理员按需分配至租户套餐及角色，不自动授予任何角色。
INSERT INTO system_menu(name,permission,type,sort,parent_id,path,component,component_name,visible)
SELECT '工作台工单统计','haiyu:operations:ticket-summary',3,4,m.id,'','','',1
FROM system_menu m
WHERE m.permission='haiyu:operations:query' AND m.deleted=0
AND NOT EXISTS (SELECT 1 FROM system_menu WHERE permission='haiyu:operations:ticket-summary' AND deleted=0)
ORDER BY m.id LIMIT 1;
