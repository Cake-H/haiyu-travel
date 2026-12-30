"""Start the packaged server on loopback with disposable MySQL/Redis and verify anonymous access is denied."""
import http.client
import json
import os
import re
import shutil
import subprocess
import tempfile
import time
from pathlib import Path

import test_refactor as suite


def prepare(args, env):
    suite.MINI["prepare"](args, env)
    ddl = ["SET FOREIGN_KEY_CHECKS=0;"]
    for name in ("ruoyi-vue-pro", "quartz"):
        src = (suite.ROOT / "sql/mysql" / f"{name}.sql").read_text(encoding="utf8")
        for line in re.findall(r"^CREATE TABLE .*?^\).*?;", src, re.S | re.M):
            ddl.append(line.replace("CREATE TABLE ", "CREATE TABLE IF NOT EXISTS ", 1))
    ddl.append("INSERT INTO system_tenant(id,name,contact_name,status,websites,package_id,expire_time,account_count) "
               "VALUES(10,'report-test','fixture',0,'[]',10,'2099-01-01',1);")
    subprocess.run(["mysql", *args, "--default-character-set=utf8mb4", "haiyu_dev"],
                   input="\n".join(ddl).encode(), env=env, check=True)


def configuration(env, tmp):
    props = {
        "server.address": "127.0.0.1", "server.port": 0, "spring.boot.admin.client.enabled": False,
        "spring.quartz.auto-startup": False, "spring.cloud.discovery.enabled": False,
        "flowable.async-executor-activate": False, "logging.file.name": str(tmp / "boot.log"),
        "spring.data.redis.host": "127.0.0.1", "spring.data.redis.port": int(env["HAIYU_FILE_REDIS_PORT"]),
        "spring.data.redis.password": env["HAIYU_FILE_REDIS_PASSWORD"], "spring.data.redis.database": 0,
        "yudao.pay.transactions-enabled": False, "yudao.pay.history-reconciliation-enabled": False,
        "yudao.pay.history-notifications-enabled": False, "spring.datasource.dynamic.primary": "master",
        "yudao.security.mock-enable": False
    }
    for db in ("master", "slave"):
        key = "spring.datasource.dynamic.datasource." + db + "."
        props[key + "url"] = (f"jdbc:mysql://127.0.0.1:{env['MINI_MYSQL_TEST_PORT']}/haiyu_dev"
                              "?useSSL=false&allowPublicKeyRetrieval=true&serverTimezone=UTC&characterEncoding=UTF-8")
        props[key + "username"] = "root"
        props[key + "password"] = env["MYSQL_PWD"]
    return props


def verify_anonymous(port):
    # 补充证据和原导入入口都必须先鉴权，匿名请求不能触发文件处理。
    for action in ("import", "supplement"):
        client = http.client.HTTPConnection("127.0.0.1", port, timeout=10)
        try:
            client.request("POST", "/admin-api/haiyu/finance/reconciliation/" + action,
                           body=b"--test--\r\n",
                           headers={"tenant-id": "10", "Content-Type": "multipart/form-data; boundary=test"})
            response = client.getresponse()
            body = response.read()
            code = response.status if response.status != 200 else json.loads(body)["code"]
            if code not in (401, 403):
                raise RuntimeError(f"Unexpected anonymous result for {action}: {code}")
            print("Anonymous reconciliation", action, code, flush=True)
        finally:
            client.close()
    client = http.client.HTTPConnection("127.0.0.1", port, timeout=10)
    try:
        client.request("POST", "/admin-api/haiyu/review/refund/inspect",
                       body=b"{}", headers={"tenant-id": "10", "Content-Type": "application/json"})
        response = client.getresponse()
        body = response.read()
        code = response.status if response.status != 200 else json.loads(body)["code"]
        if code not in (401, 403):
            raise RuntimeError(f"Unexpected anonymous refund inspection: {code}")
        print("Anonymous refund inspection", code, flush=True)
    finally:
        client.close()
    for route in ("orders", "orders/export", "payments", "payments/export", "funds", "funds/export"):
        client = http.client.HTTPConnection("127.0.0.1", port, timeout=10)
        try:
            client.request("GET", "/admin-api/haiyu/reports/" + route +
                           "?storeId=1&start=2026-02-01&end=2026-02-01", headers={"tenant-id": "10"})
            response = client.getresponse()
            body = response.read()
            code = response.status if response.status != 200 else json.loads(body)["code"]
            if code not in (401, 403) or body.startswith(b"PK"):
                raise RuntimeError(f"Unexpected anonymous result for {route}: {code}")
            print("Anonymous", route, code, flush=True)
        finally:
            client.close()


def boot(args, env):
    prepare(args, env)
    jar = suite.ROOT / "yudao-server/target/yudao-server.jar"
    with tempfile.TemporaryDirectory(prefix="haiyu-server-") as directory:
        tmp = Path(directory)
        child = {k: v for k, v in env.items() if not k.upper().startswith(("SPRING_", "HAIYU_", "MYSQL_", "REDIS_"))}
        child["SPRING_APPLICATION_JSON"] = json.dumps(configuration(env, tmp))
        log = tmp / "run.log"
        with log.open("wb") as stream:
            proc = subprocess.Popen([shutil.which("java", path=str(Path(env["JAVA_HOME"]) / "bin")), "-Dfile.encoding=UTF-8", "-Duser.home=" + directory,
                                     "-jar", str(jar)], env=child, cwd=tmp, stdout=stream, stderr=subprocess.STDOUT,
                                    creationflags=getattr(subprocess, "CREATE_NO_WINDOW", 0))
            try:
                for _ in range(180):
                    time.sleep(1)
                    output = log.read_text(encoding="utf8", errors="replace")
                    ok = re.search(r"Started YudaoServerApplication in .*?seconds", output)
                    port = re.search(r"Tomcat started on port (\d+)", output)
                    if ok and not port:
                        raise RuntimeError("No Tomcat listener in the startup log")
                    if ok and port:
                        print(ok[0], flush=True)
                        verify_anonymous(int(port[1]))
                        return
                    if proc.poll() is not None or "APPLICATION FAILED TO START" in output:
                        break
                raise RuntimeError("Server startup failed or no Tomcat port found")
            finally:
                if proc.poll() is None:
                    proc.terminate()
                    proc.wait(timeout=20)


if __name__ == "__main__":
    with tempfile.TemporaryDirectory(prefix="haiyu-server-mysql-") as db:
        suite.MINI["run"](db, lambda args, env: suite.verify(args, env, boot))
