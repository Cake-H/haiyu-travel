-- 所有租户可通过原生套餐选择。仅为海域出行的独占套餐及其企业管理员追加一期授权。
START TRANSACTION;
SET @trade_root = (SELECT id FROM system_menu WHERE parent_id=0 AND path='/mall' AND deleted=0);
SET @trade_orders = (SELECT id FROM system_menu WHERE parent_id=@trade_root AND path='trade' AND deleted=0);
CREATE TEMPORARY TABLE commerce_guard (ok INT NOT NULL PRIMARY KEY);
INSERT INTO commerce_guard VALUES (@trade_orders);
UPDATE system_menu SET name='租车商城' WHERE id=@trade_root AND name='MALL 商城系统';
UPDATE system_menu SET name='车型与商品' WHERE id=209 AND parent_id=@trade_root AND name='商品中心';
UPDATE system_menu SET name='车型商品列表' WHERE component='mall/product/spu/index' AND name='商品列表';
UPDATE system_menu SET name='商品订单' WHERE component='mall/trade/order/index' AND name='订单列表';
UPDATE system_menu SET name='在线客服' WHERE component='mall/promotion/kefu/index' AND name='客服中心';

INSERT INTO system_menu(name, permission, type, sort, parent_id, path, icon, component, component_name, visible)
SELECT '租车预订','rental:booking:query',2,0,@trade_orders,'rental','ep:calendar','mall/trade/rental/index','RentalBooking',1
WHERE NOT EXISTS(SELECT 1 FROM system_menu WHERE permission='rental:booking:query' AND deleted=0);
SET @booking_page = (SELECT id FROM system_menu WHERE permission='rental:booking:query' AND deleted=0);
INSERT INTO system_menu(name,permission,type,sort,parent_id)
SELECT p.title,p.code,3,p.sort_no,@booking_page FROM (
    SELECT '车型关联与车辆入库' title,'rental:fleet:create' code,1 sort_no
    UNION ALL SELECT '发布租金与免租规则','rental:price:publish',2
    UNION ALL SELECT '试算与代客预订','rental:booking:create',3
    UNION ALL SELECT '取消预订','rental:booking:cancel',4
    UNION ALL SELECT '门店登记会员','rental:member:create',5
) p WHERE NOT EXISTS(SELECT 1 FROM system_menu m WHERE m.permission=p.code AND m.deleted=0);
DROP TEMPORARY TABLE commerce_guard;
COMMIT;
