-- 在原生模块表和业务表初始化后执行。扩展引用保留存量档案。

SET NAMES utf8mb4;

SET @commerce_ddl = IF(EXISTS(SELECT 1 FROM information_schema.columns
    WHERE table_schema=DATABASE() AND table_name='fleet_car_model' AND column_name='spu_id'),
    'SELECT 1', 'ALTER TABLE fleet_car_model ADD COLUMN `spu_id` BIGINT NULL COMMENT ''原生车型商品 product_spu.id'', ADD UNIQUE KEY uk_tenant_spu_id (tenant_id, spu_id)');
PREPARE commerce_stmt FROM @commerce_ddl;
EXECUTE commerce_stmt;
DEALLOCATE PREPARE commerce_stmt;

SET @commerce_ddl = IF(EXISTS(SELECT 1 FROM information_schema.columns
    WHERE table_schema=DATABASE() AND table_name='cust_customer' AND column_name='member_user_id'),
    'SELECT 1', 'ALTER TABLE cust_customer ADD COLUMN `member_user_id` BIGINT NULL COMMENT ''原生会员 member_user.id'', ADD UNIQUE KEY uk_tenant_member_user_id (tenant_id, member_user_id)');
PREPARE commerce_stmt FROM @commerce_ddl;
EXECUTE commerce_stmt;
DEALLOCATE PREPARE commerce_stmt;

SET @commerce_ddl = IF(EXISTS(SELECT 1 FROM information_schema.columns
    WHERE table_schema=DATABASE() AND table_name='fin_payment' AND column_name='pay_order_id'),
    'SELECT 1', 'ALTER TABLE fin_payment ADD COLUMN `pay_order_id` BIGINT NULL COMMENT ''原生渠道支付 pay_order.id'', ADD UNIQUE KEY uk_tenant_pay_order_id (tenant_id, pay_order_id)');
PREPARE commerce_stmt FROM @commerce_ddl;
EXECUTE commerce_stmt;
DEALLOCATE PREPARE commerce_stmt;

SET @commerce_ddl = IF(EXISTS(SELECT 1 FROM information_schema.columns
    WHERE table_schema=DATABASE() AND table_name='fin_refund' AND column_name='pay_refund_id'),
    'SELECT 1', 'ALTER TABLE fin_refund ADD COLUMN `pay_refund_id` BIGINT NULL COMMENT ''原生渠道退款 pay_refund.id'', ADD UNIQUE KEY uk_tenant_pay_refund_id (tenant_id, pay_refund_id)');
PREPARE commerce_stmt FROM @commerce_ddl;
EXECUTE commerce_stmt;
DEALLOCATE PREPARE commerce_stmt;

SET @commerce_ddl = IF(EXISTS(SELECT 1 FROM information_schema.columns
    WHERE table_schema=DATABASE() AND table_name='rent_rental_order' AND column_name='quote_id'),
    'SELECT 1', 'ALTER TABLE rent_rental_order ADD COLUMN `quote_id` BIGINT UNSIGNED NULL COMMENT ''锁价报价 rent_quote.id，重复提交返回原订单'', ADD UNIQUE KEY uk_tenant_quote_id (tenant_id, quote_id)');
PREPARE commerce_stmt FROM @commerce_ddl;
EXECUTE commerce_stmt;
DEALLOCATE PREPARE commerce_stmt;

-- 只退役已确认全部为空的旧表。任何一张有数据均中止，禁止将存量数据视作空库。
DROP PROCEDURE IF EXISTS migrate_empty_commerce_tables;
DELIMITER //
CREATE PROCEDURE migrate_empty_commerce_tables()
BEGIN
    IF (SELECT COUNT(*) FROM information_schema.tables WHERE table_schema=DATABASE()
        AND table_name IN ('member_user','member_level','member_point_record','member_tag','promotion_coupon','promotion_coupon_template')) <> 6 THEN
        SIGNAL SQLSTATE '45000' SET MESSAGE_TEXT='请先初始化原生会员和优惠券表';
    END IF;

    IF EXISTS (SELECT 1 FROM information_schema.tables WHERE table_schema=DATABASE() AND table_name='cust_tag_link') THEN
        IF EXISTS (SELECT 1 FROM cust_tag_link LIMIT 1) THEN
            SIGNAL SQLSTATE '45000' SET MESSAGE_TEXT='发现 cust_tag_link 存量引用，请先迁移';
        END IF;
    END IF;

    IF EXISTS (SELECT 1 FROM information_schema.tables WHERE table_schema=DATABASE() AND table_name='cust_tag') THEN
        IF EXISTS (SELECT 1 FROM cust_tag LIMIT 1) THEN
            SIGNAL SQLSTATE '45000' SET MESSAGE_TEXT='发现 cust_tag 存量引用，请先迁移';
        END IF;
    END IF;

    IF EXISTS (SELECT 1 FROM information_schema.tables WHERE table_schema=DATABASE() AND table_name='svc_member_point') THEN
        IF EXISTS (SELECT 1 FROM svc_member_point LIMIT 1) THEN
            SIGNAL SQLSTATE '45000' SET MESSAGE_TEXT='发现 svc_member_point 存量引用，请先迁移';
        END IF;
    END IF;

    IF EXISTS (SELECT 1 FROM information_schema.tables WHERE table_schema=DATABASE() AND table_name='svc_member') THEN
        IF EXISTS (SELECT 1 FROM svc_member LIMIT 1) THEN
            SIGNAL SQLSTATE '45000' SET MESSAGE_TEXT='发现 svc_member 存量引用，请先迁移';
        END IF;
    END IF;

    IF EXISTS (SELECT 1 FROM information_schema.tables WHERE table_schema=DATABASE() AND table_name='svc_member_level') THEN
        IF EXISTS (SELECT 1 FROM svc_member_level LIMIT 1) THEN
            SIGNAL SQLSTATE '45000' SET MESSAGE_TEXT='发现 svc_member_level 存量引用，请先迁移';
        END IF;
    END IF;

    IF EXISTS (SELECT 1 FROM information_schema.tables WHERE table_schema=DATABASE() AND table_name='mkt_coupon') THEN
        IF EXISTS (SELECT 1 FROM mkt_coupon LIMIT 1) THEN
            SIGNAL SQLSTATE '45000' SET MESSAGE_TEXT='发现 mkt_coupon 存量引用，请先迁移';
        END IF;
    END IF;

    IF EXISTS (SELECT 1 FROM information_schema.tables WHERE table_schema=DATABASE() AND table_name='mkt_coupon_template') THEN
        IF EXISTS (SELECT 1 FROM mkt_coupon_template LIMIT 1) THEN
            SIGNAL SQLSTATE '45000' SET MESSAGE_TEXT='发现 mkt_coupon_template 存量引用，请先迁移';
        END IF;
    END IF;

    IF EXISTS (SELECT 1 FROM information_schema.tables WHERE table_schema=DATABASE()
        AND table_name IN ('mkt_coupon','mkt_coupon_template')) THEN
        IF EXISTS (SELECT 1 FROM information_schema.tables WHERE table_schema=DATABASE() AND table_name='mkt_coupon_scope') THEN
            IF EXISTS (SELECT 1 FROM mkt_coupon_scope LIMIT 1) THEN
                SIGNAL SQLSTATE '45000' SET MESSAGE_TEXT='发现 mkt_coupon_scope 存量引用，请先迁移';
            END IF;
        END IF;

        IF EXISTS (SELECT 1 FROM information_schema.tables WHERE table_schema=DATABASE() AND table_name='mkt_coupon_log') THEN
            IF EXISTS (SELECT 1 FROM mkt_coupon_log LIMIT 1) THEN
                SIGNAL SQLSTATE '45000' SET MESSAGE_TEXT='发现 mkt_coupon_log 存量引用，请先迁移';
            END IF;
        END IF;

        IF EXISTS (SELECT 1 FROM information_schema.tables WHERE table_schema=DATABASE() AND table_name='rent_order_item') THEN
            IF EXISTS (SELECT 1 FROM rent_order_item WHERE coupon_id IS NOT NULL LIMIT 1) THEN
                SIGNAL SQLSTATE '45000' SET MESSAGE_TEXT='发现 rent_order_item 存量引用，请先迁移';
            END IF;
        END IF;
    END IF;

    DROP TABLE IF EXISTS cust_tag_link, cust_tag, svc_member_point, svc_member, svc_member_level, mkt_coupon, mkt_coupon_template;
END//
DELIMITER ;
CALL migrate_empty_commerce_tables();
DROP PROCEDURE migrate_empty_commerce_tables;
SET @commerce_ddl=NULL;
