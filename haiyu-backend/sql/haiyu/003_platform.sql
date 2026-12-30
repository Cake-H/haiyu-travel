-- 平台运营总览只由平台所有者访问，企业套餐不分配该权限。
INSERT INTO system_menu (name,permission,type,sort,parent_id,path,icon,component,component_name,visible)
SELECT '平台运营总览','haiyu:platform:query',2,1,m.id,'platform','ep:monitor',
       'haiyu/platform/index','HaiyuPlatform',b'1'
FROM system_menu m WHERE m.parent_id=0 AND m.path='/haiyu' AND m.deleted=0
AND NOT EXISTS (SELECT 1 FROM system_menu e WHERE e.permission='haiyu:platform:query' AND e.deleted=0);

INSERT INTO system_menu (name,permission,type,sort,parent_id,path,icon,component,component_name,visible)
SELECT '平台配置与授权变更','haiyu:platform:update',3,1,m.id,'','','','',b'1'
FROM system_menu m WHERE m.permission='haiyu:platform:query' AND m.deleted=0
AND NOT EXISTS (SELECT 1 FROM system_menu e WHERE e.permission='haiyu:platform:update' AND e.deleted=0);
