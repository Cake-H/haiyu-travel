"""Disposable preview with Spring Boot, MySQL, Redis, and two real member sessions."""
import base64
import hashlib
import hmac
import json
import os
import secrets
import socket
import subprocess
import sys
import tempfile
import time
import urllib.request
import zipfile
from datetime import date, timedelta
from pathlib import Path

from test_mysql import ROOT, run

JAR = ROOT / "haiyu-backend/yudao-server/target/yudao-server.jar"
HOST = "127.0.0.1"
JAVA = str(Path(os.environ["JAVA_HOME"]) / "bin" / "java")


def free_port():
    with socket.socket() as sock:
        sock.bind((HOST, 0))
        return sock.getsockname()[1]


def encode_password(directory, password):
    with zipfile.ZipFile(JAR) as archive:
        libs = [archive.extract(n, directory) for n in archive.namelist()
                if n.startswith(("BOOT-INF/lib/spring-security-crypto-", "BOOT-INF/lib/spring-jcl-"))]
    source = directory / "Fixture.java"
    source.write_text("""
        import org.springframework.security.crypto.bcrypt.BCrypt;
        class Fixture {
            public static void main(String[] args) {
                System.out.print(BCrypt.hashpw(System.getenv("PREVIEW_MEMBER"), BCrypt.gensalt()));
            }
        }
    """, encoding="ascii")
    return subprocess.check_output([JAVA, "-cp", os.pathsep.join(libs), str(source)],
                                   env=dict(os.environ, PREVIEW_MEMBER=password)).decode().strip()


def populate(directory, args, env, password):
    folder = ROOT / "haiyu-backend/sql"
    app = folder / "haiyu"
    sql = "CREATE DATABASE haiyu_dev DEFAULT CHARSET utf8mb4; USE haiyu_dev;\n"
    files = [folder / "mysql/ruoyi-vue-pro.sql", folder / "mysql/quartz.sql", app / "001_store.sql",
             ROOT / "haiyu_travel_init.sql"]
    files.extend(sorted(p for p in app.glob("*.sql") if int(p.name[:3]) in (2, 3, 4, 5, 6, 7, 9, 11, 12, 13, 14, 15, 16)))
    files.append(ROOT / "haiyu-backend/yudao-module-haiyu-mini/sql/018_mini.sql")
    files.append(ROOT / "haiyu-backend/yudao-module-haiyu-mini/sql/019_mini_services.sql")
    files.append(ROOT / "haiyu-backend/yudao-module-haiyu-mini/sql/020_integrations.sql")
    files.extend(ROOT / "haiyu-backend/yudao-module-haiyu-mini/sql" / name for name in ["021_receipt.sql","022_review_menu.sql"])
    sql += "\n".join(p.read_text(encoding="utf-8-sig") for p in files)
    hashed = encode_password(directory, password)
    sql += f"""
    SET NAMES utf8mb4;
    INSERT INTO system_tenant(id,name,contact_name,status,package_id,expire_time,account_count)
        VALUES(173,'海域临时联调','测试',0,0,DATE_ADD(NOW(),INTERVAL 1 YEAR),10);
    INSERT INTO system_dept(id,name,status,tenant_id) VALUES(909001,'机场店',0,173);
    INSERT INTO system_users(id,username,nickname,password,dept_id,status,tenant_id)
        VALUES(909001,'previewstaff','测试员工','{hashed}',909001,0,173);
    INSERT INTO sys_provider_grant(tenant_id,provider_code,is_enabled,daily_limit,operator_id)
        VALUES(173,'TENCENT',1,40,909001),(173,'WECHAT',1,40,909001);
    INSERT INTO system_role(id,name,code,sort,data_scope,status,type,tenant_id)
        VALUES(909001,'测试门店','mini_fixture',1,3,0,2,173);
    INSERT INTO system_user_role(user_id,role_id,tenant_id) VALUES(909001,909001,173);
    INSERT INTO system_role_menu(role_id,menu_id,tenant_id)
        SELECT 909001,id,173 FROM system_menu
        WHERE permission IN ('haiyu:operations:order','haiyu:operations:fleet','haiyu:provider:query',
            'haiyu:provider:create','haiyu:provider:update','haiyu:review:query','haiyu:review:configure') AND deleted=0;
    INSERT INTO member_user(id,mobile,password,nickname,tenant_id)
        VALUES(909001,'13800000001','{hashed}','试驾会员',173),(909002,'13800000002','{hashed}','门店员工',173);
    INSERT INTO org_mini_staff(tenant_id,member_user_id,staff_id,is_enabled,is_dispatcher)
        VALUES(173,909002,909001,1,1);
    INSERT INTO org_store(id,tenant_id,org_id,store_code,store_name,city_code,address,latitude,longitude)
        VALUES(1,173,909001,'DEMO','天府国际机场2号航站楼','510100','机场店（演示）',30.31,104.44);
    INSERT INTO rent_service_option(tenant_id,store_id,option_code,option_name,fee_type,unit_price_cent,description)
        VALUES(173,1,'SEAT','儿童座椅',2,2000,'按计费天数收取');
    INSERT INTO cust_customer(id,tenant_id,member_user_id,home_store_id,customer_no) VALUES(1,173,909001,1,'DEMO');
    INSERT INTO cust_identity_auth(tenant_id,customer_id,legal_name_cipher,id_no_cipher,id_no_suffix,verify_status)
        VALUES(173,1,0x11,0x12,'0000',2);
    INSERT INTO cust_driver_license(tenant_id,customer_id,license_no_cipher,holder_name_cipher,license_class,
        start_date,expire_date,verify_status) VALUES(173,1,0x11,0x12,'C1',CURRENT_DATE,DATE_ADD(NOW(),INTERVAL 1 YEAR),2);
    """
    for i, (name, image, seats, price) in enumerate([
        ("宾利 · 欧陆 GT", "continental", 4, 388800), ("保时捷 · 911", "carrera", 4, 268800),
        ("路虎 · 揽胜", "rangerover", 5, 198800), ("奔驰 · G 63", "g63", 5, 298800)], 1):
        sql += f"""
        INSERT INTO product_spu(id,tenant_id,name,status,pic_url) VALUES({i},173,'{name}',1,'/assets/{image}.webp');
        INSERT INTO fleet_car_model(id,tenant_id,spu_id,model_code,brand_name,series_name,model_name,seat_count,
            gearbox_type,energy_type,license_class,status)
            VALUES({i},173,{i},'M{i}','{name.split()[0]}','GT','{name}',{seats},2,1,'C2',2);
        INSERT INTO fleet_vehicle(id,tenant_id,store_id,model_id,vehicle_code,plate_no,vin,is_rentable)
            VALUES({i},173,1,{i},'CAR{i}','演示0{i}','TESTVIN000000000{i}',1);
        INSERT INTO rent_price_plan(tenant_id,store_id,model_id,plan_code,revision_no,base_daily_cent,
            service_fee_cent,rental_deposit_cent,violation_deposit_cent,effective_at,rules_snapshot,status)
            VALUES(173,1,{i},'DEMO{i}',1,{price},5000,1000000,200000,UTC_TIMESTAMP(3),
            JSON_OBJECT('minDays',0,'freeDays',0),2);
        INSERT INTO rent_stock_calendar(tenant_id,store_id,model_id,vehicle_id,stock_date)
            WITH RECURSIVE d AS (SELECT 0 n UNION ALL SELECT n+1 FROM d WHERE n<60)
            SELECT 173,1,{i},{i},DATE_ADD(CURRENT_DATE,INTERVAL n DAY) FROM d;
        INSERT INTO rent_price_calendar(tenant_id,store_id,model_id,plan_id,price_date,daily_price_cent)
            SELECT 173,1,{i},{i},stock_date,{price} FROM rent_stock_calendar WHERE tenant_id=173 AND vehicle_id={i};
        """
    subprocess.run(["mysql", *args, "--default-character-set=utf8mb4"], env=env,
                   input=sql.encode("utf8"), stdout=subprocess.DEVNULL, check=True)


def verify(port, password, proc, args, env):
    def call(path, body=None, token="", expected=0, admin=False, method=None):
        prefix = "admin-api" if admin else "app-api"
        request = urllib.request.Request(f"http://{HOST}:{port}/{prefix}/" + path, method=method,
            data=json.dumps(body).encode() if body is not None else None,
            headers={"tenant-id": "173", "terminal": "10", "Content-Type": "application/json",
                     "Authorization": "Bearer " + token if token else ""})
        with urllib.request.urlopen(request, timeout=10) as response:
            result = json.load(response)
        if result["code"] != expected:
            raise RuntimeError((path, result["code"], result.get("msg")))
        return result.get("data")

    base = "haiyu/mini/"
    for _ in range(150):
        if proc.poll() is not None:
            raise RuntimeError("Service failed to start")
        try:
            stores = call(base + "stores")
            break
        except (OSError, urllib.error.URLError):
            time.sleep(1)
    else:
        raise RuntimeError("Service did not become ready")
    assert len(stores) == 1
    if "--check" in sys.argv:
        auth = call("system/auth/login", {"username":"previewstaff","password":password}, admin=True)["accessToken"]
        def provider(path, body=None, method=None):
            return call("haiyu/provider/"+path, body, auth, admin=True, method=method)
        assert {item["type"] for item in provider("catalog")} >= {"MINI","OCR","PAY","SIGN","INVOICE","SMS"}
        provider("create", {"serviceType":"OCR","provider":"TENCENT","accountCode":"preview"})
        account = provider("page?pageNo=1&pageSize=10")["list"][0]
        suffix = "?id=" + str(account["id"])
        secret = secrets.token_hex(24)
        provider("credential"+suffix+"&version=0", {"apiKey":"temporary","apiSecret":secret}, "PUT")
        assert provider("verify"+suffix, method="POST") == "VALIDATED"
        provider("status"+suffix+"&enabled=true", method="PUT")
        page = provider("page?pageNo=1&pageSize=10")
        assert page["list"][0]["enabled"] and page["list"][0]["version"] == 1
        assert secret not in str(page) and secret not in str(provider("audit"+suffix))
        provider("credential"+suffix+"&version=1", {"apiKey":"temporary","apiSecret":secrets.token_hex(24)}, "PUT")
        rotated = provider("page?pageNo=1&pageSize=10")["list"][0]
        assert rotated["enabled"] and rotated["version"] == 2
        provider("status"+suffix+"&enabled=false", method="PUT")
        for kind in ["HANDOVER","INCIDENT","CHANGE","INVOICE","REFUND"]:
            assert call("haiyu/review/list?storeId=1&kind="+kind,token=auth,admin=True) == []
        assert call("haiyu/review/rates",dict(storeId=1,hourly=30,cap=100,energy=1,includedKm=300,excessKm=1),auth,admin=True)
        assert call("haiyu/review/cancellation",dict(storeId=1,tiers=[dict(hours=0,basisPoints=100)]),auth,admin=True)
        config = call("haiyu/review/configuration?storeId=1",token=auth,admin=True)
        assert len(config["models"]) == 4 and json.loads(config["rates"])["cap"] == 100
        assert json.loads(config["tiers"])[0]["basisPoints"] == 100
        print("HTTP PASS: review queues, scoped rates, cancellation, models, active rotation",flush=True)
        print("HTTP PASS: admin catalog, create, rotate, validate, status, audit",flush=True)
    tokens = [call("member/auth/login", {"mobile": "1380000000" + str(i), "password": password})["accessToken"]
              for i in (1, 2)]
    member, staff = tokens
    assert call("member/user/get", token=member)["nickname"]
    assert not call(base + "me", token=member)["branches"]
    assert len(call(base + "me", token=staff)["branches"]) == 1
    call(base + "work/orders?storeId=1", token=member, expected=403)
    call(base + "work/orders?storeId=2", token=staff, expected=403)
    start, end = [str(date.today() + timedelta(days=i)) + "T10:00:00" for i in (1, 3)]
    cars = call(base + f"cars?storeId=1&start={start}&end={end}")
    assert len(cars) == 4
    call(base + "coupons", token=member)
    assert call(base + "options?storeId=1", token=member)[0]["price"] == 2000
    assert call(base + "channel/notices", token=member) == {"template": "", "sms": False}
    assert call(base + "channel/description?storeId=1&item=1&type=MODEL", token=member) == ""
    assert call(base + "provider/overview", token=member)["expiry"]
    assert call(base + "care/customer", {"storeId":1, "phone":"13800000001"}, staff)["qualified"]
    assert call(base + "fleet/pending?storeId=1", token=staff) == []
    assert call("promotion/coupon-template/list?count=50", token=member) == []
    assert call("promotion/coupon/page?status=1&pageNo=1&pageSize=50", token=member)["list"] == []
    quote = call(base + "quote", {"vehicleId": 1, "storeId": 1, "start": start, "end": end, "options":[1]}, member)
    assert quote["extras"][0]["amount"] == 4000
    order = call(base + "book", {"quoteId": quote["quoteId"], "terms": quote["terms"]}, member)
    for _ in range(2):
        assert call(base+"channel/send",dict(number=order,sms=True,subscribe=True),member) is False
    assert call(base+"channel/delivery?number="+order,token=member) == {}
    assert call(base + "work/orders?storeId=1", token=staff)[0]["number"] == order
    assert call(base + "work/search", {"storeId":1,"page":1,"filter":"13800000001","period":0}, staff)[0]["number"] == order
    assert call(base + "center/queue?storeId=1", token=staff) == []
    assert call(base + "center/campaigns?storeId=1", token=member) == []
    assert call(base + "center/notices", token=member) == []
    assert call(base + "help/ask", {"storeId":1,"text":"example"}, member)["human"]
    assert call(base + "media?storeId=1&vehicleId=1") == []
    assert call(base + "fleet/faults?storeId=1&vehicleId=1", token=staff) == []
    assert call(base + "order?number=" + order, token=member)["order"]["status"] == 1
    assert call(base + "settlement/summary?number=" + order, token=member)["status"] == 0
    assert call(base + "change/preview", {"number": order, "action":"CANCEL"}, member)["penalty"] == 0
    ticket = call(base + "care/create", {"number":order,"storeId":1,"text":"test","type":1}, member)
    assert call(base + "care/tickets?storeId=1", token=staff)[0]["id"] == ticket
    call(base + "care/reply", {"ticketId":ticket, "storeId":1, "text":"done","action":4}, staff)
    assert len(call(base + "care/history?ticketId=" + str(ticket), token=member)) == 1
    if "--check" in sys.argv:
        # 模拟消息已提交。不会发送任何消息，凭据、订单和回执只在临时环境使用。
        app = "wx" + secrets.token_hex(8)
        key = secrets.token_hex(32)
        notice = dict(apiKey=app,templateId="fixture",options=dict(orderField="thing1",receiptSecret=key))
        for kind,cred in [("MINI",dict(apiKey=app,apiSecret=secrets.token_hex(24))),("NOTICE",notice)]:
            provider("create",dict(serviceType=kind,provider="WECHAT",accountCode=kind.lower()))
            accounts=provider("page?pageNo=1&pageSize=10")["list"]
            account=next(row["id"] for row in accounts if row["serviceType"]==kind)
            suffix="?id="+str(account)
            provider("credential"+suffix+"&version=0",cred,"PUT")
            provider("status"+suffix+"&enabled=true",method="PUT")
        for _ in range(2):
            assert call(base+"channel/notices",token=member)["template"]=="fixture"
        assert next(row["usedToday"] for row in provider("page?pageNo=1&pageSize=10")["list"]
                    if row["serviceType"]=="NOTICE")==0
        sql="""INSERT INTO sys_channel_receipt(tenant_id,job_key,service_type,account_id,version_ref,action_code,state)
               SELECT a.tenant_id,CONCAT('NOTICE:',o.order_no),'NOTICE',a.id,a.secret_ref,'MESSAGE','WAIT'
               FROM sys_provider_account a JOIN rent_rental_order o ON o.tenant_id=a.tenant_id
               WHERE a.tenant_id=173 AND a.service_type='NOTICE' AND o.status=1"""
        subprocess.run(["mysql",*args,"haiyu_dev","-e",sql],env=env,check=True)
        notice["options"]["receiptSecret"]=secrets.token_hex(32)
        provider("credential"+suffix+"&version=1",notice,"PUT")
        def receipt(secret,status="DELIVERED"):
            body=json.dumps(dict(tenant=173,account=account,action="MESSAGE",service="NOTICE",request="NOTICE:"+order,
                                 status="SUCCESS",reference="fixture",delivery=status)).encode()
            stamp=str(int(time.time()))
            signed=("callback\n"+stamp+"\n"+hashlib.sha256(body).hexdigest()).encode()
            signature=hmac.new(secret.encode(),signed,hashlib.sha256).hexdigest()
            request=urllib.request.Request(f"http://{HOST}:{port}/app-api/haiyu/mini/channel/receipt",data=body,
                headers={"tenant-id":"173","X-Time":stamp,"X-Signature":signature,"Content-Type":"application/json"})
            with urllib.request.urlopen(request,timeout=10) as response:
                return json.load(response)["code"]
        assert receipt(notice["options"]["receiptSecret"])==400
        assert receipt(key,"ACCEPTED")==400
        assert call(base+"channel/delivery?number="+order,token=member)=={"NOTICE":"WAIT"}
        assert receipt(key)==0 and receipt(key)==0
        assert call(base+"channel/delivery?number="+order,token=member)=={"NOTICE":"SUCCESS"}
        assert call(base+"channel/delivery?number="+order,token=staff)=={}
        print("HTTP PASS: signed delivery, stale key binding, duplicate, scope, quota",flush=True)
    call(base + "cancel", {"number": order, "reason": "preview"}, member)
    print("HTTP PASS: login, scope, availability, coupons, quote, booking, detail, change, fleet, profile, service options, tickets, cancellation", flush=True)


def preview(args, env):
    with tempfile.TemporaryDirectory(prefix="haiyu-web-") as temp:
        directory = Path(temp)
        password = secrets.token_hex(7)
        populate(directory, args, env, password)
        redis = free_port()
        port = free_port() if "--check" in sys.argv else 48080
        with socket.socket() as test:
            test.bind((HOST, port))
        cache_key = secrets.token_hex(24)
        cache = subprocess.Popen(["redis-server", "--port", str(redis), "--bind", HOST, "--requirepass", cache_key,
                                  "--save", "", "--appendonly", "no"], cwd=directory)
        url = f"jdbc:mysql://{HOST}:{env['MINI_MYSQL_TEST_PORT']}/haiyu_dev?useSSL=false&allowPublicKeyRetrieval=true"
        master = directory / "provider.key"
        master.write_bytes(secrets.token_bytes(32))
        config = dict(os.environ, HAIYU_PROVIDER_KEY_FILE=str(master), SERVER_ADDRESS=HOST, SERVER_PORT=str(port), SPRING_DATA_REDIS_PORT=str(redis),
                      HAIYU_PAY_TRANSACTIONS_ENABLED="false", HAIYU_PAY_MERCHANT_CONFIGURATION_ENABLED="false",
                      SPRING_DATA_REDIS_PASSWORD=cache_key, SPRING_BOOT_ADMIN_CLIENT_ENABLED="false",
                      LOGGING_FILE_NAME="preview.log",
                      HAIYU_MINI_PRIVACYKEY=base64.b64encode(secrets.token_bytes(32)).decode(),
                      HAIYU_MINI_EVIDENCEKEY=base64.b64encode(secrets.token_bytes(32)).decode(),
                      HAIYU_MINI_EVIDENCEDIR=str(directory / "evidence"),
                      HAIYU_MINI_DELIVERYKEY=base64.b64encode(secrets.token_bytes(32)).decode())
        for role in ["MASTER", "SLAVE"]:
            key = "SPRING_DATASOURCE_DYNAMIC_DATASOURCE_" + role + "_"
            config.update({key + "URL": url, key + "PASSWORD": env["MYSQL_PWD"], key + "USERNAME": "root"})
        try:
            server = subprocess.Popen([JAVA, "-jar", str(JAR), "--spring.profiles.active=local",
                                       "--yudao.pay.transactions-enabled=false", "--server.address=127.0.0.1",
                                       "--logging.level.root=WARN", "--logging.level.cn.iocoder.yudao=WARN"],
                                      cwd=directory, env=config)
            try:
                verify(port, password, server, args, env)
                if "--check" not in sys.argv:
                    print("Local only. Member 13800000001 / Store 13800000002. Temporary password:", password)
                    input("Press Enter to close the preview and remove disposable data.")
            finally:
                if server.poll() is None:
                    server.terminate()
                server.wait(timeout=30)
        finally:
            if cache.poll() is None:
                subprocess.run(["redis-cli", "-h", HOST, "-p", str(redis), "shutdown", "nosave"],
                               env=dict(os.environ, REDISCLI_AUTH=cache_key), timeout=10)
            cache.wait(timeout=10)


if __name__ == "__main__":
    if not JAR.is_file():
        raise SystemExit("Build yudao-server first")
    with tempfile.TemporaryDirectory(prefix="haiyu-db-") as db:
        run(db, preview)
