CREATE TABLE IF NOT EXISTS org_store (
    `id` BIGINT UNSIGNED NOT NULL AUTO_INCREMENT COMMENT '主键 ID',
    `tenant_id` BIGINT UNSIGNED NOT NULL COMMENT '租户 ID',
    `org_id` BIGINT UNSIGNED NOT NULL COMMENT '芋道部门 ID',
    `store_code` VARCHAR(32) CHARACTER SET ascii COLLATE ascii_bin NOT NULL COMMENT '门店编码',
    `store_name` VARCHAR(120) NOT NULL COMMENT '门店名称',
    `city_code` CHAR(6) CHARACTER SET ascii COLLATE ascii_bin NOT NULL COMMENT '行政区划编码',
    `time_zone` VARCHAR(64) CHARACTER SET ascii COLLATE ascii_bin NOT NULL DEFAULT 'Asia/Shanghai' COMMENT 'IANA 门店时区',
    `address` VARCHAR(255) NOT NULL COMMENT '门店地址',
    `telephone` VARCHAR(32) CHARACTER SET ascii COLLATE ascii_bin NULL COMMENT '对外服务电话',
    `latitude` DECIMAL(8,6) NOT NULL COMMENT '门店纬度',
    `longitude` DECIMAL(9,6) NOT NULL COMMENT '门店经度',
    `is_delivery_supported` TINYINT UNSIGNED NOT NULL DEFAULT 0 COMMENT '是否提供上门服务',
    `pickup_guide` VARCHAR(500) NULL COMMENT '到店取车指引',
    `merged_store_id` BIGINT UNSIGNED NULL COMMENT '被合并后的接收门店 ID',
    `status` TINYINT UNSIGNED NOT NULL DEFAULT 1 COMMENT '营业状态，1启用 2停用 3已合并',
    `is_deleted` TINYINT UNSIGNED NOT NULL DEFAULT 0 COMMENT '是否逻辑删除',
    `gmt_create` DATETIME(3) NOT NULL DEFAULT CURRENT_TIMESTAMP(3) COMMENT '创建时间 UTC',
    `gmt_modified` DATETIME(3) NOT NULL DEFAULT CURRENT_TIMESTAMP(3) ON UPDATE CURRENT_TIMESTAMP(3) COMMENT '修改时间 UTC',
    PRIMARY KEY (`id`),
    UNIQUE KEY uk_tenant_store_code (tenant_id, store_code(32)),
    KEY idx_tenant_city_status (tenant_id, city_code, is_deleted, status),
    KEY idx_tenant_org_id (tenant_id, org_id, is_deleted),
    CONSTRAINT ck_org_store_flags CHECK (`is_deleted` IN (0, 1) AND `is_delivery_supported` IN (0, 1)),
    CONSTRAINT ck_org_store_coordinates CHECK (latitude BETWEEN -90 AND 90 AND longitude BETWEEN -180 AND 180),
    CONSTRAINT ck_org_store_merge CHECK (status <> 3 OR NOT ISNULL(merged_store_id))
) ENGINE = InnoDB DEFAULT CHARACTER SET = utf8mb4 COLLATE = utf8mb4_0900_ai_ci
  COMMENT = '门店、营业地点及送取服务配置';
INSERT INTO org_store(id,tenant_id,org_id,store_code,store_name,city_code,address,latitude,longitude,is_deleted)
VALUES (1,10,11,'A','A','510100','a',30,104,0),(2,10,12,'B','B','510100','b',30,104,0),
       (3,20,11,'A','C','510100','a',30,104,0),(4,20,12,'B','D','510100','b',30,104,0),
       (5,10,11,'E','E','510100','e',30,104,1);
CREATE TABLE rent_rental_order (id BIGINT PRIMARY KEY,tenant_id bigint,store_id bigint,is_deleted int,
   order_no varchar(20),status int,gmt_create datetime,rent_start_at datetime,rent_end_at datetime,
   payable_cent bigint,deposit_cent bigint,quote_id bigint,vehicle_id bigint);
INSERT INTO rent_rental_order VALUES
 (1,10,1,0,'local',3,'2026-01-01 16:30','2026-01-02','2026-01-03',1005,20000,1,1),
 (2,10,1,0,'prior',4,'2026-01-01 15:59','2026-01-02','2026-01-03',1000,20000,1,2),
 (3,20,1,0,'other',3,'2026-01-01 16:30','2026-01-02','2026-01-03',9900,20000,1,1),
 (4,10,1,1,'deleted',3,'2026-01-01 16:30','2026-01-02','2026-01-03',9900,20000,1,1),
 (5,10,2,0,'other-store',3,'2026-01-01 16:30','2026-01-02','2026-01-03',9900,20000,1,1);
CREATE TABLE system_menu (id bigint PRIMARY KEY,parent_id bigint,path varchar(64),status int,deleted int);
INSERT INTO system_menu VALUES (765,0,'/mall',0,0),(777,765,'product',0,0);
CREATE TABLE svc_ticket (tenant_id bigint,store_id bigint,is_deleted int,status int);
INSERT INTO svc_ticket VALUES (10,1,0,1),(20,1,0,1),(10,2,0,1);
CREATE TABLE fleet_vehicle(tenant_id int,store_id int,is_deleted int,status int,id int,model_id int,is_rentable int);
INSERT INTO fleet_vehicle VALUES(10,1,0,1,1,1,1),(10,1,0,1,2,1,1),(10,1,0,3,3,1,0),(11,1,0,3,4,1,0);

ALTER TABLE fleet_vehicle ADD COLUMN mileage_km DECIMAL(12,3) DEFAULT 12.345,
 ADD COLUMN plate_no VARCHAR(20),ADD COLUMN vehicle_code VARCHAR(32);
CREATE TABLE rent_stock_calendar(tenant_id int,store_id int,vehicle_id int,model_id int,stock_date date,stock_status int,is_deleted int);
INSERT INTO rent_stock_calendar VALUES(10,1,1,1,DATE(UTC_TIMESTAMP() + INTERVAL 8 HOUR),1,0),(11,1,2,1,DATE(UTC_TIMESTAMP() + INTERVAL 8 HOUR),1,0);
CREATE TABLE fleet_car_model(tenant_id int,id int,status int,is_deleted int,spu_id int);
INSERT INTO fleet_car_model VALUES(10,1,2,0,1);
CREATE TABLE product_spu(tenant_id int,id int,status int,deleted int);
INSERT INTO product_spu VALUES(10,1,1,0);
CREATE TABLE rent_price_calendar(tenant_id int,store_id int,model_id int,price_date date,is_deleted int,plan_id int);
INSERT INTO rent_price_calendar VALUES(10,1,1,DATE(UTC_TIMESTAMP() + INTERVAL 8 HOUR),0,1),(10,1,1,DATE(UTC_TIMESTAMP() + INTERVAL 8 HOUR),0,2);
CREATE TABLE rent_price_plan(tenant_id int,store_id int,id int,model_id int,is_deleted int,status int,currency_code char(3),effective_at timestamp,expire_at timestamp);

ALTER TABLE rent_stock_calendar ADD COLUMN id BIGINT DEFAULT 1;
INSERT INTO rent_price_plan VALUES(10,1,1,1,0,2,'CNY',UTC_TIMESTAMP() - INTERVAL 1 DAY,UTC_TIMESTAMP() + INTERVAL 1 DAY),(10,1,2,1,0,2,'CNY',UTC_TIMESTAMP() - INTERVAL 1 DAY,UTC_TIMESTAMP() + INTERVAL 1 DAY);

CREATE TABLE pay_order (tenant_id bigint, deleted int, status int, success_time datetime(3), price int);
CREATE TABLE pay_refund (tenant_id bigint, deleted int, status int, success_time datetime(3), refund_price int);
INSERT INTO pay_order VALUES (901,0,10,'2026-01-01',1200),(902,0,10,'2026-01-01',5600);
INSERT INTO pay_refund VALUES (901,0,10,'2026-01-01',300);
CREATE TABLE IF NOT EXISTS sys_provider_grant (
    id BIGINT UNSIGNED NOT NULL AUTO_INCREMENT COMMENT '主键 ID',
    tenant_id BIGINT UNSIGNED NOT NULL COMMENT '获授权租户 ID',
    provider_code VARCHAR(32) CHARACTER SET ascii COLLATE ascii_bin NOT NULL COMMENT '供应商编码',
    is_enabled TINYINT UNSIGNED NOT NULL DEFAULT 0 COMMENT '是否授权',
    daily_limit INT UNSIGNED NOT NULL COMMENT 'UTC 每日连接验证上限',
    usage_date DATE NULL COMMENT '当前计数 UTC 日期',
    used_today INT UNSIGNED NOT NULL DEFAULT 0 COMMENT '计数日期已发起的验证次数',
    operator_id BIGINT UNSIGNED NOT NULL COMMENT '授权操作人 ID',
    gmt_create DATETIME(3) NOT NULL DEFAULT CURRENT_TIMESTAMP(3) COMMENT '创建时间 UTC',
    gmt_modified DATETIME(3) NOT NULL DEFAULT CURRENT_TIMESTAMP(3) ON UPDATE CURRENT_TIMESTAMP(3) COMMENT '修改时间 UTC',
    PRIMARY KEY (id),
    UNIQUE KEY uk_tenant_provider (tenant_id,provider_code),
    CONSTRAINT ck_sys_provider_grant CHECK (is_enabled IN (0,1) AND daily_limit BETWEEN 1 AND 10000)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_0900_ai_ci COMMENT='平台供应商授权及连接验证配额';

CREATE TABLE system_tenant (id bigint PRIMARY KEY, status int, expire_time datetime, deleted int);
INSERT INTO system_tenant VALUES (10,0,'2099-01-01',0),(20,0,'2099-01-01',0);
CREATE TABLE sys_provider_account (tenant_id bigint, provider_code varchar(32), service_type varchar(32),
    is_enabled int, is_deleted int);
INSERT INTO sys_provider_account VALUES (10,'WECHAT','MINI',1,0),(20,'WECHAT','MINI',1,0);
CREATE TABLE sys_config (id bigint PRIMARY KEY AUTO_INCREMENT, tenant_id bigint, store_id bigint,
    config_key varchar(100), config_value json, UNIQUE(tenant_id,store_id,config_key));
CREATE TABLE sys_status_dictionary (id bigint PRIMARY KEY AUTO_INCREMENT, tenant_id bigint,
    domain_code varchar(100), status_code int, status_key varchar(100), display_name varchar(100),
    sort_no int, UNIQUE(tenant_id,domain_code,status_code));

-- 门店 2 在上海跨月午夜附近的已还、完成、取消和下一日边界样本。
INSERT INTO rent_rental_order VALUES
 (6,10,2,0,'returned',5,'2026-01-31 16:00','2026-02-01','2026-02-02',100,0,1,1),
 (7,10,2,0,'done',7,'2026-02-01 03:00','2026-02-01','2026-02-02',200,0,1,1),
 (8,10,2,0,'cancel',8,'2026-02-01 15:59','2026-02-01','2026-02-02',800,0,1,1),
 (9,10,2,0,'next',1,'2026-02-01 16:00','2026-02-02','2026-02-03',500,0,1,1);

-- 上海 2 月 1 日。含扣款、次日冲正、不同币种、同租户其他店、其他租户同店号。
INSERT INTO fin_fund_ledger
(id,tenant_id,ledger_no,store_id,order_id,source_type,source_id,source_line_no,reversal_ledger_id,
 account_type,direction,amount_cent,currency_code,booked_at) VALUES
(1,10,'L1',2,6,1,1,1,NULL,1,1,10001,'CNY','2026-01-31 16:00'),
(2,10,'L2',2,6,1,1,2,NULL,3,1,20000,'CNY','2026-01-31 16:00'),
(3,10,'L3',2,6,1,1,3,NULL,4,1,5000,'CNY','2026-01-31 16:00'),
(4,10,'L4',2,6,2,2,1,NULL,1,2,213,'CNY','2026-02-01 15:59:59.999'),
(5,10,'L5',2,6,2,2,2,NULL,4,2,1000,'CNY','2026-02-01 15:59:59.999'),
(6,10,'L6',2,6,3,3,1,NULL,3,2,300,'CNY','2026-02-01 07:00'),
(7,10,'L7',2,6,3,3,2,NULL,2,1,300,'CNY','2026-02-01 07:00'),
(8,10,'L8',2,6,5,4,1,6,3,1,300,'CNY','2026-02-01 16:00'),
(9,10,'L9',2,6,5,4,2,7,2,2,300,'CNY','2026-02-01 16:00'),
(10,10,'L10',2,7,1,5,1,NULL,1,1,55,'USD','2026-02-01 08:00'),
(11,10,'L11',1,1,1,6,1,NULL,1,1,199,'CNY','2026-02-01 08:00'),
(12,20,'L12',2,6,1,1,1,NULL,1,1,99999,'CNY','2026-02-01 08:00'),
(13,10,'L13',2,6,4,7,1,NULL,5,2,201,'CNY','2026-02-01 08:00');

-- 独立反例日期，不改变既有日报和工作台样本。
ALTER TABLE rent_rental_order ADD COLUMN currency_code CHAR(3) CHARACTER SET ascii COLLATE ascii_bin NOT NULL DEFAULT 'CNY';
INSERT INTO rent_rental_order(id,tenant_id,store_id,is_deleted,status,gmt_create,payable_cent,currency_code)
VALUES (21,10,2,0,3,'2024-05-01 12:00',100,'CNY'),(22,10,2,0,3,'2024-05-01 12:00',200,'USD');
INSERT INTO fin_fund_ledger(tenant_id,ledger_no,store_id,order_id,source_type,source_id,source_line_no,
                            reversal_ledger_id,account_type,direction,amount_cent,booked_at)
VALUES (10,'INVALID_ACCOUNT',2,6,1,201,1,NULL,6,1,123,'2024-05-01 12:00'),
       (10,'INVALID_REVERSAL',2,6,5,202,1,9000,1,2,123,'2024-05-02 12:00');
INSERT INTO pay_order VALUES (903,0,10,NULL,100),(904,0,20,'2026-02-01 23:59:59.999',999);
INSERT INTO pay_refund VALUES (905,0,10,NULL,90),(904,0,10,'2026-02-02 00:00:00',222);
