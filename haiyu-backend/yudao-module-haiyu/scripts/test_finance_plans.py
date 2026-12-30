"""从后端根目录运行。仅在项目助手创建的临时 MySQL 执行独立验收 SQL。"""
import runpy
import subprocess
import tempfile
from pathlib import Path
import xml.etree.ElementTree as ET

helper = runpy.run_path('yudao-module-haiyu-mini/scripts/test_mysql.py')
root = Path('yudao-module-haiyu/src/main/resources/mapper')


def sql(name, statement, **params):
    doc = ET.parse(next(root.rglob(name+'.xml')))
    item = doc.find(f"*[@id='{statement}']")
    assert not list(item)
    text = item.text
    for key, value in params.items():
        text = text.replace('#{' + key + '}', str(value))
    assert '#{' not in text
    return text


def verify(args, env):
    helper['prepare'](args, env)

    def run(query):
        return subprocess.check_output(['mysql', *args, '-BN', 'haiyu_dev'],
                                       input=query.encode(), env=env).decode().splitlines()

    run("""INSERT INTO cust_customer(id,tenant_id,home_store_id,customer_no,member_user_id)
           VALUES (80001,88,1,'AUDIT',801);
           INSERT INTO rent_rental_order(id,tenant_id,order_no,customer_id,store_id,return_store_id,
                   model_id,vehicle_id,origin_type,pickup_type,return_type,rent_start_at,rent_end_at,
                   pay_expire_at,payable_cent,deposit_cent,currency_code,quote_id)
           WITH RECURSIVE seq(n) AS (SELECT 1 UNION ALL SELECT n+1 FROM seq WHERE n<102)
           SELECT n,88,CONCAT('A',n),80001,1,1,1,n,1,1,1,'2030-01-01','2030-01-02',
                   IF(n=102,UTC_TIMESTAMP()+INTERVAL 1 HOUR,'2020-01-01'),200,0,
                   IF(n=102,'USD','CNY'),n FROM seq""")

    run("INSERT INTO fin_recon_batch(tenant_id,provider_account_id,batch_no,bill_date,bill_type,source_file_id,status) "
        "VALUES (88,1,'B1','2020-01-01',1,1,3)")
    run("INSERT INTO fin_fund_ledger(tenant_id,ledger_no,store_id,order_id,provider_account_id,source_type,"
        "source_id,source_line_no,account_type,direction,amount_cent,booked_at) "
        "SELECT 88,order_no,1,id,1,1,id,1,1,1,200,'2020-01-01' FROM rent_rental_order")
    run("""SET SESSION cte_max_recursion_depth=20000;
        INSERT INTO rent_rental_order(id,tenant_id,order_no,customer_id,store_id,return_store_id,
              model_id,vehicle_id,origin_type,pickup_type,return_type,rent_start_at,rent_end_at,
              pay_expire_at,payable_cent,deposit_cent,currency_code,quote_id,status)
        WITH RECURSIVE seq(n) AS (SELECT 200 UNION ALL SELECT n+1 FROM seq WHERE n<10200)
        SELECT n,88,CONCAT('A',n),80001,1,1,1,n,1,1,1,'2030-01-01','2030-01-02',
               '2020-01-01',200,0,'CNY',n,8 FROM seq;
        INSERT INTO fin_fund_ledger(tenant_id,ledger_no,store_id,order_id,provider_account_id,source_type,
         source_id,source_line_no,account_type,direction,amount_cent,booked_at)
        SELECT 88,order_no,1,id,2,1,id,1,1,1,200,DATE_ADD('2020-02-01',INTERVAL (id MOD 30) DAY)
          FROM rent_rental_order WHERE id>=200;
        ANALYZE TABLE fin_fund_ledger, rent_rental_order""")
    run("""INSERT INTO fin_recon_batch(tenant_id,provider_account_id,batch_no,bill_date,bill_type,source_file_id,status)
           VALUES(88,9,'B2','2020-01-01',1,2,3);
           INSERT INTO fin_payment(id,tenant_id,payment_no,order_id,store_id,provider_account_id,payment_method,
                   amount_cent,pay_order_id,status,paid_at,provider_trade_no)
           VALUES (322,88,'F6',1,1,9,1,1000,992,3,'2020-01-01 10:00:00','TF6');
           INSERT INTO fin_payment_item(tenant_id,payment_id,line_no,account_type,amount_cent)
           VALUES (88,322,1,1,900)""")
    assert len(run(sql("ReconciliationMapper", "pendingBatches", tenant=88, after=0))) == 2
    # 补足同租户不同账号的主单，让执行计划能区分按租户扫描和账号日界查询。
    run("""INSERT INTO fin_payment(id,tenant_id,payment_no,order_id,store_id,provider_account_id,
                payment_method,amount_cent,paid_at,status)
           SELECT id+20000,88,order_no,id,1,2,1,200,'2020-02-01',3 FROM rent_rental_order WHERE id>=200;
           INSERT INTO fin_payment_item(tenant_id,payment_id,line_no,account_type,amount_cent)
           SELECT 88,id,1,1,200 FROM fin_payment WHERE tenant_id=88 AND id>=20200;
           INSERT INTO fin_refund(tenant_id,refund_no,payment_id,order_id,store_id,provider_account_id,
                refund_cent,refunded_at,reason,status)
           SELECT 88,payment_no,id,order_id,1,2,200,'2020-02-01','synthetic',4
           FROM fin_payment WHERE tenant_id=88 AND id>=20200;
           ANALYZE TABLE fin_payment,fin_refund,fin_payment_item""")
    checks = Path("yudao-module-haiyu/scripts/check_finance_and_expiry.sql").read_text(encoding="utf8")
    assert not run(checks)
    assert not run("SET @audit_tenant=89;"+checks)
    results = run("SET @audit_tenant=88;" + checks)
    assert len(results) == 105, len(results)
    print("audit rows", len(results))
    for name, stmt, params in [('RentalPaymentMapper', 'validAllocation', dict(tenant=88, payId=992)),
                               ('FleetOperationMapper', 'lockOccupied', dict(tenant=88, vehicle=1, day="'2030-01-01'")),
                               ('RentalExpiryMapper','selectExpired',dict(tenant=88)),
                               ('ReconciliationMapper','pendingBatches',dict(tenant=88,after=0)),
                               ('ReconciliationMapper','openEntries',dict(tenant=88,batch=1,trade="'T1'",line=1))]:
        query=sql(name,stmt,**params)
        print(stmt,len(run(query)))
        for line in run('EXPLAIN '+query):
            print(line)
with tempfile.TemporaryDirectory(prefix='haiyu-phase08-') as path:
    helper['run'](path, verify)
