-- 语义化定位租车商城菜单（消除硬编码菜单主键 209），幂等初始化租车预订入口及按钮权限。
START TRANSACTION;
SET @trade_root = (SELECT id FROM system_menu WHERE parent_id = 0 AND path = '/mall' AND deleted = 0 LIMIT 1);
SET @trade_orders = (SELECT id FROM system_menu WHERE parent_id = @trade_root AND path = 'trade' AND deleted = 0 LIMIT 1);

UPDATE system_menu SET name = '租车商城' WHERE id = @trade_root AND name = 'MALL 商城系统';
UPDATE system_menu SET name = '车型与商品' WHERE parent_id = @trade_root AND path = 'product' AND name = '商品中心' AND deleted = 0;
UPDATE system_menu SET name = '车型商品列表' WHERE component = 'mall/product/spu/index' AND name = '商品列表' AND deleted = 0;
UPDATE system_menu SET name = '商品订单' WHERE component = 'mall/trade/order/index' AND name = '订单列表' AND deleted = 0;
UPDATE system_menu SET name = '在线客服' WHERE component = 'mall/promotion/kefu/index' AND name = '客服中心' AND deleted = 0;

INSERT INTO system_menu (name, permission, type, sort, parent_id, path, icon, component, component_name, visible)
SELECT '租车预订', 'rental:booking:query', 2, 0, @trade_orders, 'rental', 'ep:calendar', 'mall/trade/rental/index', 'RentalBooking', 1
WHERE @trade_orders IS NOT NULL
  AND NOT EXISTS (SELECT 1 FROM system_menu WHERE permission = 'rental:booking:query' AND deleted = 0);

SET @booking_page = (SELECT id FROM system_menu WHERE permission = 'rental:booking:query' AND deleted = 0 LIMIT 1);

INSERT INTO system_menu (name, permission, type, sort, parent_id)
SELECT p.title, p.code, 3, p.sort_no, @booking_page
FROM (
    SELECT '车型关联与车辆入库' AS title, 'rental:fleet:create' AS code, 1 AS sort_no
    UNION ALL SELECT '发布租金与免租规则', 'rental:price:publish', 2
    UNION ALL SELECT '试算与代客预订', 'rental:booking:create', 3
    UNION ALL SELECT '取消预订', 'rental:booking:cancel', 4
    UNION ALL SELECT '门店登记会员', 'rental:member:create', 5
) p
WHERE @booking_page IS NOT NULL
  AND NOT EXISTS (SELECT 1 FROM system_menu m WHERE m.permission = p.code AND m.deleted = 0);

COMMIT;
