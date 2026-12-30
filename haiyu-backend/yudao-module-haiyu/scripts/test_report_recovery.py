"""Replay a synthetic store snapshot and the following MySQL binlog on a second disposable instance."""
import runpy
import subprocess
import tempfile
import time
from pathlib import Path

STORE = runpy.run_path(str(Path(__file__).with_name("test_store.py")))
MYSQL = runpy.run_path(str(STORE["HELPER"]))
SCHEMA = "haiyu_store_test"
ROOT = STORE["ROOT"]


def query(args, env, sql):
    return subprocess.check_output(["mysql", *args, "-BN", "--default-character-set=utf8mb4", SCHEMA],
                                   env=env, input=sql.encode("utf8"))


def fingerprint(args, env):
    tables = query(args, env, "SHOW TABLES").decode().splitlines()
    statements = []
    for table in tables:
        if not table.replace("_", "").isalnum():
            raise ValueError("Invalid test table")
        statements.extend([f"SHOW CREATE TABLE {table}", f"SELECT COUNT(*) FROM {table}", f"CHECKSUM TABLE {table}"])
    statements.append("SELECT tenant_id,store_id,currency_code,account_type,direction,SUM(amount_cent) "
                      "FROM fin_fund_ledger GROUP BY 1,2,3,4,5 ORDER BY 1,2,3,4,5")
    return query(args, env, ";".join(statements))


def drill(args, env):
    STORE["prepare"](args, env)
    native = (ROOT / "sql/mysql/ruoyi-vue-pro.sql").read_text(encoding="utf8")
    start = native.index("CREATE TABLE `system_menu`")
    query(args, env, "RENAME TABLE system_menu TO fixture_menu")
    query(args, env, native[start:native.index(";", start) + 1])
    migration = (ROOT / "sql/haiyu/025_store_fund_report.sql").read_text(encoding="utf8")
    check_parent = Path(__file__).with_name("check_report_menu.sql").read_text(encoding="utf8")
    assert query(args, env, check_parent).strip() == b"0"
    query(args, env, migration)
    assert query(args, env, "SELECT COUNT(*) FROM system_menu").strip() == b"0"
    query(args, env, "INSERT INTO system_menu(name,permission,type,sort,parent_id) "
                     "VALUES ('test','haiyu:report:query',2,1,0)")
    assert query(args, env, check_parent).strip() == b"1"
    query(args, env, "INSERT INTO system_menu(name,permission,type,sort,parent_id) "
                     "VALUES ('duplicate','haiyu:report:query',2,1,0)")
    assert query(args, env, check_parent).strip() == b"0"
    query(args, env, "UPDATE system_menu SET deleted=1 WHERE name='duplicate'")
    assert query(args, env, check_parent).strip() == b"1"
    query(args, env, migration)
    query(args, env, migration)
    assert query(args, env, "SELECT COUNT(*) FROM system_menu WHERE deleted=0").strip() == b"3"
    # 仅在两台一次性实例中验证增量表的重复部署、租约及补账证据恢复。
    schema = (ROOT.parent / "haiyu_travel_init.sql").read_text(encoding="utf8")
    for table in ("fin_payment", "fin_refund"):
        start = schema.index("CREATE TABLE IF NOT EXISTS " + table + " (")
        query(args, env, schema[start:schema.index(";", start) + 1])
    for name in ("026_rental_expiry_retry.sql", "027_finance_recon_followup.sql",
                 "028_recon_evidence_amount.sql", "029_recon_lookup_indexes.sql"):
        ddl = (ROOT / "sql/haiyu" / name).read_text(encoding="utf8")
        query(args, env, ddl)
        query(args, env, ddl)
    query(args, env, "INSERT INTO rent_expiry_retry(tenant_id,order_id,attempt_count,next_retry_at) "
                     "VALUES(10,6,2,'2026-02-01 11:01:00')")
    # Single writer. Rotate after the consistent dump and retain only the subsequent log.
    snapshot = subprocess.check_output(["mysqldump", *args, "--single-transaction", "--no-tablespaces",
                                        "--set-gtid-purged=OFF", "--databases", SCHEMA], env=env)
    original = fingerprint(args, env)
    query(args, env, "FLUSH BINARY LOGS")
    log = query(args, env, "SHOW MASTER STATUS").decode().split()[0]
    file = Path(query(args, env, "SELECT @@datadir").decode().strip()) / log
    query(args, env, "INSERT INTO fin_recon_followup(tenant_id,batch_id,entry_id,ledger_id,source_line_no,evidence_key) "
                     "VALUES(10,1,1,99,1,'L99')")
    query(args, env, "INSERT INTO fin_recon_followup(tenant_id,batch_id,entry_id,source_file_id,source_line_no,"
                     "evidence_key,provider_cent,bank_cent,currency_code,source_order_no) "
                     "VALUES(10,1,1,501,1,'S501',10000,9900,'CNY','ORDER-1')")
    query(args, env, "UPDATE rent_expiry_retry SET attempt_count=3 WHERE tenant_id=10 AND order_id=6")
    query(args, env, "INSERT INTO fin_fund_ledger(tenant_id,ledger_no,store_id,order_id,source_type,"
                     "source_id,source_line_no,account_type,direction,amount_cent,booked_at) "
                     "VALUES(10,'AFTER_FULL',2,6,2,99,1,1,2,9,'2026-02-01 11:00:00')")
    query(args, env, "FLUSH BINARY LOGS")
    delta = subprocess.check_output(["mysqlbinlog", "--no-defaults", str(file)], env=env)
    expected = fingerprint(args, env)
    assert expected != original
    begin = time.monotonic()

    def restore(target, credentials):
        assert target != args
        subprocess.run(["mysql", *target], env=credentials, input=snapshot, check=True)
        assert fingerprint(target, credentials) == original
        subprocess.run(["mysql", *target, "--binary-mode"], env=credentials, input=delta, check=True)
        assert fingerprint(target, credentials) == expected
        print("RESTORED", len(snapshot), "full bytes", len(delta), "binlog bytes",
              round(time.monotonic() - begin, 3), "seconds", flush=True)

    with tempfile.TemporaryDirectory(prefix="haiyu-restored-") as directory:
        MYSQL["run"](directory, restore)


if __name__ == "__main__":
    with tempfile.TemporaryDirectory(prefix="haiyu-snapshot-") as source:
        MYSQL["run"](source, drill)
