-- 在 009 后、025 前独立执行。返回 1 才能登记动作，禁止从重名或停用菜单中猜测父节点。
SELECT COUNT(*) = 1 AND COUNT(CASE WHEN status = 0 AND type = 2 THEN 1 END) = 1 AS ready
FROM system_menu
WHERE permission = 'haiyu:report:query' AND deleted = 0;
