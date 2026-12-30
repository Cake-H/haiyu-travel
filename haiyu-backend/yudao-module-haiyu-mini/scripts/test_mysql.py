"""Run the rental tests on a disposable, loopback-only MySQL 8 instance."""
import os
import secrets
import shutil
import socket
import subprocess
import tempfile
import time
from pathlib import Path

ROOT = Path(__file__).resolve().parents[3]


def prepare(args, env):
    port = int(env["MINI_MYSQL_TEST_PORT"])
    if port <= 1024 or port == 3306 or "-P" + str(port) not in args:
        raise RuntimeError("Refusing a non-test endpoint")
    migration = "\n".join((ROOT / "haiyu-backend/yudao-module-haiyu-mini/sql" / name).read_text(encoding="utf8")
                          for name in ["018_mini.sql", "019_mini_services.sql", "020_integrations.sql","021_receipt.sql"])
    migration += "\n" + (ROOT / "haiyu-backend/sql/haiyu/026_rental_expiry_retry.sql").read_text(encoding="utf8")
    migration += "\n" + (ROOT / "haiyu-backend/sql/haiyu/027_finance_recon_followup.sql").read_text(encoding="utf8")
    migration += "\n" + (ROOT / "haiyu-backend/sql/haiyu/028_recon_evidence_amount.sql").read_text(encoding="utf8")
    migration += "\n" + (ROOT / "haiyu-backend/sql/haiyu/029_recon_lookup_indexes.sql").read_text(encoding="utf8")
    base = (ROOT / "haiyu-backend/sql/haiyu/014_native_commerce.sql").read_text(encoding="utf8")
    spu = "CREATE TABLE IF NOT EXISTS product_spu (" + base.split(
        "CREATE TABLE IF NOT EXISTS product_spu (")[1].split(";")[0] + ";"
    member = "CREATE TABLE IF NOT EXISTS member_user (" + base.split(
        "CREATE TABLE IF NOT EXISTS member_user (")[1].split(";")[0] + ";"
    pay = (ROOT / "haiyu-backend/sql/haiyu/007_pay_schema.sql").read_text(encoding="utf8")
    sql = "\n".join([(ROOT / "haiyu_travel_init.sql").read_text(encoding="utf8"), spu,
                     member, pay, migration, migration])
    # 独立 schema 隔离渠道和订单各自的固定主键，测试执行顺序不应影响结果。
    schemas = ("haiyu_dev", "haiyu_provider_test", "haiyu_order_test", "haiyu_finance_test", "haiyu_capacity_test")
    setup = "\n".join(sql.replace("haiyu_dev", schema) for schema in schemas)
    # 财务测试手工编号小于 10000，分配退款时避免与其他用例的固定编号冲突。
    setup += "\nALTER TABLE haiyu_finance_test.fin_refund AUTO_INCREMENT=10000;"
    subprocess.run(["mysql", *args, "--default-character-set=utf8mb4"], env=env,
                   input=setup.encode("utf8"),
                   check=True)


def run(directory, action=None):
    with socket.socket() as sock:
        sock.bind(("127.0.0.1", 0))
        port = str(sock.getsockname()[1])
    server = [shutil.which("mysqld"), "--no-defaults", f"--datadir={directory}", "--console"]
    subprocess.run([*server, "--initialize-insecure"], check=True)
    password = secrets.token_hex(24)
    init = Path(directory) / "init.sql"
    init.write_text(f"ALTER USER 'root'@'localhost' IDENTIFIED BY '{password}';\n", encoding="ascii")
    proc = subprocess.Popen([*server, "--bind-address=127.0.0.1", "--mysqlx=OFF",
                             f"--port={port}", f"--init-file={init.as_posix()}"])
    args = ["--no-defaults", "-h127.0.0.1", "-P" + port, "-uroot"]
    env = dict(os.environ, MYSQL_PWD=password, MINI_MYSQL_TEST_PORT=port)
    try:
        for _ in range(100):
            if proc.poll() is not None:
                raise RuntimeError("Test MySQL stopped")
            if not subprocess.call(["mysql", *args, "-e", "SELECT 1"], env=env, stderr=subprocess.DEVNULL):
                break
            time.sleep(0.25)
        else:
            raise TimeoutError("Test MySQL not ready")
        if action is not None:
            return action(args, env)
        prepare(args, env)
        subprocess.run([shutil.which("mvn"), "-o", "-f", "haiyu-backend/pom.xml", "-pl", ":yudao-server",
                        "-am", "-DskipTests=false", "-Dtest=Mini*Test,Provider*Test,RentalPricingTest,StoreServiceTest",
                        "-Dsurefire.failIfNoSpecifiedTests=false", "package"], cwd=ROOT, env=env, check=True)
    finally:
        if proc.poll() is None:
            subprocess.run(["mysqladmin", *args, "shutdown"], env=env, timeout=30)
            proc.wait(timeout=30)


if __name__ == "__main__":
    with tempfile.TemporaryDirectory(prefix="haiyu-mini-") as temp:
        run(temp)
