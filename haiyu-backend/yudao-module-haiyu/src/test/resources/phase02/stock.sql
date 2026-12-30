CREATE TABLE rent_stock_calendar(tenant_id int,store_id int,vehicle_id int,model_id int,stock_date date,stock_status int,is_deleted int);
INSERT INTO rent_stock_calendar VALUES(10,1,1,1,CURRENT_DATE,1,0),(11,1,2,1,CURRENT_DATE,1,0);
CREATE TABLE fleet_car_model(tenant_id int,id int,status int,is_deleted int,spu_id int);
INSERT INTO fleet_car_model VALUES(10,1,2,0,1);
CREATE TABLE product_spu(tenant_id int,id int,status int,deleted int);
INSERT INTO product_spu VALUES(10,1,1,0);
CREATE TABLE rent_price_calendar(tenant_id int,store_id int,model_id int,price_date date,is_deleted int,plan_id int);
INSERT INTO rent_price_calendar VALUES(10,1,1,CURRENT_DATE,0,1),(10,1,1,CURRENT_DATE,0,2);
CREATE TABLE rent_price_plan(tenant_id int,store_id int,id int,model_id int,is_deleted int,status int,currency_code char(3),effective_at timestamp,expire_at timestamp);
