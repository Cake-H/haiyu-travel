-- 可选。依赖 009 的经营日报父菜单，仅登记动作，不授予角色或套餐。
INSERT INTO system_menu (name, permission, type, sort, parent_id)
SELECT actions.title, actions.permission, 3, actions.sort_no, parent.id
FROM (SELECT MIN(id) AS id FROM system_menu WHERE deleted = 0 AND permission = 'haiyu:report:query') parent
JOIN (
    SELECT '门店资金日报' AS title, 'haiyu:report:funds' AS permission, 3 AS sort_no
    UNION ALL SELECT '门店资金日报导出', 'haiyu:report:funds-export', 4
) actions ON parent.id IS NOT NULL
WHERE NOT EXISTS (
    SELECT 1 FROM system_menu m WHERE m.permission = actions.permission AND m.deleted = 0
);
