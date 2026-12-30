CREATE TABLE pay_order (tenant_id bigint, deleted int, status int, success_time timestamp, price int);
CREATE TABLE pay_refund (tenant_id bigint, deleted int, status int, success_time timestamp, refund_price int);
INSERT INTO pay_order VALUES (901,0,10,'2026-01-01',1200),(902,0,10,'2026-01-01',5600);
INSERT INTO pay_refund VALUES (901,0,10,'2026-01-01',300);
