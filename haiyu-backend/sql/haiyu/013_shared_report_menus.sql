-- 在芋道系统菜单和 009 之后执行。原有菜单 ID、角色绑定、日报记录不变。
START TRANSACTION;
SET @report_root = (SELECT id FROM system_menu WHERE parent_id=0 AND path='/report' AND deleted=0);
SET @daily_menu = (SELECT id FROM system_menu WHERE permission='haiyu:report:query' AND deleted=0);
-- 父菜单缺失时终止，避免产生不可见的孤立菜单。
CREATE TEMPORARY TABLE report_migration_check (id BIGINT NOT NULL PRIMARY KEY);
INSERT INTO report_migration_check VALUES (@report_root);
UPDATE system_menu SET name='企业运营'
WHERE parent_id=0 AND path='/haiyu' AND name='海域运营' AND deleted=0;
UPDATE system_menu SET name='经营日报',parent_id=@report_root
WHERE id=@daily_menu AND component='haiyu/report/index';
UPDATE system_menu SET permission='report:jimu:query'
WHERE parent_id=@report_root AND component='report/jmreport/index' AND deleted=0;
UPDATE system_menu SET permission='report:jimu-bi:query'
WHERE parent_id=@report_root AND component='report/jmreport/bi' AND deleted=0;

-- 为曾明确获授权经营日报的套餐和角色补齐父级目录，不授予新的报表子模块。
UPDATE system_tenant_package
SET menu_ids=JSON_ARRAY_APPEND(menu_ids,'$',CAST(@report_root AS UNSIGNED))
WHERE deleted=0 AND JSON_CONTAINS(menu_ids,CAST(@daily_menu AS JSON))
  AND NOT JSON_CONTAINS(menu_ids,CAST(@report_root AS JSON));
INSERT INTO system_role_menu(role_id,menu_id,tenant_id)
SELECT DISTINCT child.role_id,@report_root,child.tenant_id FROM system_role_menu child
WHERE child.menu_id=@daily_menu AND child.deleted=0 AND NOT EXISTS (
    SELECT 1 FROM system_role_menu parent
    WHERE parent.role_id=child.role_id AND parent.tenant_id=child.tenant_id
      AND parent.menu_id=@report_root AND parent.deleted=0
);
DROP TEMPORARY TABLE report_migration_check;
COMMIT;
