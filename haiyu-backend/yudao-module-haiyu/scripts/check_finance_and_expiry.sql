-- 独立只读验收，不随迁移执行。由授权核对人员在本连接设置 @audit_tenant，缺失时不返回业务数据。
-- 前三组可在 026、027 前获取基线。按租户逐个核对，禁止以这些结果自动出款或改账。
SELECT o.tenant_id, o.store_id, o.id AS order_id, o.status, o.currency_code, o.payable_cent, o.deposit_cent
FROM rent_rental_order o
WHERE o.tenant_id = @audit_tenant AND o.is_deleted = 0
  AND (o.currency_code IS NULL OR BINARY o.currency_code <> 'CNY');

SELECT p.tenant_id, p.store_id, p.order_id, p.id AS payment_id, p.status, p.currency_code, p.amount_cent
FROM fin_payment p
LEFT JOIN rent_rental_order o ON o.tenant_id = p.tenant_id AND o.id = p.order_id
    AND o.store_id = p.store_id AND o.is_deleted = 0
WHERE p.tenant_id = @audit_tenant AND p.is_deleted = 0
  AND (o.id IS NULL OR p.currency_code IS NULL OR BINARY p.currency_code <> 'CNY'
    OR NOT (p.currency_code <=> o.currency_code)
    OR p.amount_cent <> COALESCE((SELECT SUM(i.amount_cent) FROM fin_payment_item i
        WHERE i.tenant_id = p.tenant_id AND i.payment_id = p.id AND i.is_deleted = 0), 0));

SELECT r.tenant_id, r.store_id, r.order_id, r.id AS refund_id, r.payment_id, r.status, r.currency_code, r.refund_cent
FROM fin_refund r
LEFT JOIN fin_payment p ON p.tenant_id = r.tenant_id AND p.id = r.payment_id AND p.order_id = r.order_id
    AND p.store_id = r.store_id AND p.provider_account_id = r.provider_account_id AND p.is_deleted = 0
WHERE r.tenant_id = @audit_tenant AND r.is_deleted = 0
  AND (p.id IS NULL OR r.currency_code IS NULL OR BINARY r.currency_code <> 'CNY'
    OR NOT (r.currency_code <=> p.currency_code));

-- 以下依赖 026、027。终止自动重试后只列出仍未付款的订单。先核对渠道、合同、押金与库存。
SELECT o.tenant_id, o.store_id, o.id AS order_id, o.pay_expire_at, t.attempt_count, t.gmt_modified
FROM rent_expiry_retry t
JOIN rent_rental_order o ON o.tenant_id = t.tenant_id AND o.id = t.order_id AND o.is_deleted = 0
WHERE t.tenant_id = @audit_tenant AND t.is_deleted = 0 AND t.next_retry_at IS NULL
  AND t.attempt_count >= 8 AND o.status = 1
ORDER BY o.pay_expire_at, o.id;

-- 核对已有成功时间的台账是否在已导入批次或追加证据中出现，不能据此判断渠道已对平。
SELECT b.tenant_id, b.id AS batch_id, b.bill_date, b.bill_type, b.provider_account_id,
       l.store_id, l.order_id, l.id AS ledger_id, l.source_type, l.source_line_no, l.currency_code, l.amount_cent
FROM fin_recon_batch b
JOIN fin_fund_ledger l ON l.tenant_id = b.tenant_id AND l.provider_account_id = b.provider_account_id
    AND l.booked_at >= b.bill_date AND l.booked_at < DATE_ADD(b.bill_date, INTERVAL 1 DAY)
    AND l.source_type IN (1, 2) AND l.is_deleted = 0
WHERE b.tenant_id = @audit_tenant AND b.status IN (3, 4) AND b.is_deleted = 0
  AND NOT EXISTS (SELECT 1 FROM fin_recon_entry e WHERE e.tenant_id = b.tenant_id AND e.batch_id = b.id
      AND e.ledger_id = l.id AND e.is_deleted = 0)
  AND NOT EXISTS (SELECT 1 FROM fin_recon_followup f WHERE f.tenant_id = b.tenant_id AND f.batch_id = b.id
      AND f.ledger_id = l.id AND f.is_deleted = 0);

-- 价目、报价及历史订单来源，外币记录必须回查原版凭证，禁止直接平移为人民币。
SELECT tenant_id,store_id,id AS plan_id,revision_no,currency_code FROM rent_price_plan
WHERE tenant_id=@audit_tenant AND is_deleted=0 AND currency_code<>'CNY';
SELECT q.tenant_id,q.store_id,q.id AS quote_id,q.currency_code,o.id AS order_id,o.currency_code AS order_currency
FROM rent_quote q LEFT JOIN rent_rental_order o ON o.tenant_id=q.tenant_id AND o.quote_id=q.id AND o.is_deleted=0
WHERE q.tenant_id=@audit_tenant AND q.is_deleted=0 AND (q.currency_code<>'CNY' OR q.currency_code<>o.currency_code);

-- 退款意图超龄阈值与配置 haiyu.finance.refund-alert-minutes 对齐，默认 30 分钟。仅查证，禁止自动出款。
SELECT r.tenant_id,r.store_id,r.id AS refund_id,r.payment_id,r.refund_cent,r.gmt_modified,
       CASE WHEN pr.id IS NULL THEN 'NO_MATCH' WHEN pr.status IN (10,20) THEN 'TERMINAL' ELSE 'IN_FLIGHT' END AS evidence
FROM fin_refund r
JOIN fin_payment p ON p.tenant_id=r.tenant_id AND p.id=r.payment_id AND p.is_deleted=0
LEFT JOIN pay_refund pr ON pr.tenant_id=r.tenant_id AND pr.order_id=p.pay_order_id
    AND pr.merchant_refund_id=r.refund_no AND pr.refund_price=r.refund_cent AND pr.deleted=0
WHERE r.tenant_id=@audit_tenant AND r.status=3 AND r.is_deleted=0 AND r.pay_refund_id IS NULL
  AND r.gmt_modified < TIMESTAMPADD(MINUTE,-COALESCE(@refund_alert_minutes,30),UTC_TIMESTAMP(3))
ORDER BY r.gmt_modified,r.id;

-- 按已结批次独立核对成功支付、退款和有效分项，即使没有经营流水也须列出。
SELECT b.tenant_id,b.id AS batch_id,h.id AS source_id,h.store_id,h.amount_cent,
       COALESCE(SUM(i.amount_cent),0) AS item_cent,COUNT(i.id)-COUNT(l.id) AS missing_count
FROM fin_recon_batch b JOIN fin_payment h ON h.tenant_id=b.tenant_id AND h.provider_account_id=b.provider_account_id
    AND h.status=3 AND h.is_deleted=0 AND h.paid_at>=b.bill_date AND h.paid_at<DATE_ADD(b.bill_date,INTERVAL 1 DAY)
LEFT JOIN fin_payment_item i ON i.tenant_id=h.tenant_id AND i.payment_id=h.id AND i.is_deleted=0
LEFT JOIN fin_fund_ledger l ON l.tenant_id=h.tenant_id AND l.source_type=1 AND l.source_id=h.id
    AND l.source_line_no=i.line_no AND l.provider_account_id=h.provider_account_id AND l.is_deleted=0
    AND l.booked_at>=b.bill_date AND l.booked_at<DATE_ADD(b.bill_date,INTERVAL 1 DAY)
WHERE b.tenant_id=@audit_tenant AND b.status IN (3,4) AND b.is_deleted=0
GROUP BY b.tenant_id,b.id,h.id,h.store_id,h.amount_cent
HAVING COUNT(i.id)=0 OR missing_count<>0 OR item_cent<>h.amount_cent;

SELECT b.tenant_id,b.id AS batch_id,h.id AS source_id,h.store_id,h.refund_cent,
       COALESCE(SUM(IF(i.id IS NULL,0,f.refund_cent)),0) AS item_cent,COUNT(i.id)-COUNT(l.id) AS missing_count
FROM fin_recon_batch b JOIN fin_refund h ON h.tenant_id=b.tenant_id AND h.provider_account_id=b.provider_account_id
    AND h.status=4 AND h.is_deleted=0 AND h.refunded_at>=b.bill_date AND h.refunded_at<DATE_ADD(b.bill_date,INTERVAL 1 DAY)
LEFT JOIN fin_refund_item f ON f.tenant_id=h.tenant_id AND f.refund_id=h.id AND f.is_deleted=0
LEFT JOIN fin_payment_item i ON i.tenant_id=h.tenant_id AND i.payment_id=h.payment_id AND i.id=f.payment_item_id AND i.is_deleted=0
LEFT JOIN fin_fund_ledger l ON l.tenant_id=h.tenant_id AND l.source_type=2 AND l.source_id=h.id
    AND l.source_line_no=i.line_no AND l.provider_account_id=h.provider_account_id AND l.is_deleted=0
    AND l.booked_at>=b.bill_date AND l.booked_at<DATE_ADD(b.bill_date,INTERVAL 1 DAY)
WHERE b.tenant_id=@audit_tenant AND b.status IN (3,4) AND b.is_deleted=0
GROUP BY b.tenant_id,b.id,h.id,h.store_id,h.refund_cent
HAVING COUNT(i.id)=0 OR missing_count<>0 OR item_cent<>h.refund_cent;

