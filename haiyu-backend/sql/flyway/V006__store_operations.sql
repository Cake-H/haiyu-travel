-- 按门店与权限分别查询车队、日库存和订单。
START TRANSACTION;
SET @haiyu_org_menu=(SELECT MIN(id) FROM system_menu WHERE path='/haiyu' AND parent_id=0 AND deleted=0);
INSERT INTO system_menu(name,permission,type,sort,parent_id,path,icon,component,component_name,visible)
SELECT '门店运营台账','haiyu:operations:query',2,30,@haiyu_org_menu,'operations','ep:tickets','haiyu/operations/index','HaiyuOperations',1
WHERE @haiyu_org_menu IS NOT NULL AND NOT EXISTS(SELECT 1 FROM system_menu WHERE deleted=0 AND permission='haiyu:operations:query');
SET @haiyu_ops_menu=(SELECT MIN(id) FROM system_menu WHERE permission='haiyu:operations:query' AND deleted=0);
INSERT INTO system_menu(name,permission,type,sort,parent_id)
SELECT a.title,a.perm,3,a.seq,@haiyu_ops_menu FROM (
 SELECT '车辆档案查询' AS title,'haiyu:operations:fleet' AS perm,1 AS seq UNION ALL
 SELECT '日库存查询','haiyu:operations:stock',2 UNION ALL SELECT '订单查询','haiyu:operations:order',3
) a WHERE @haiyu_ops_menu IS NOT NULL AND NOT EXISTS(SELECT 1 FROM system_menu m WHERE m.permission=a.perm AND m.deleted=0);
COMMIT;
SET @haiyu_org_menu=NULL;
SET @haiyu_ops_menu=NULL;
