"""Package the full reactor and run Haiyu and selected native tests against disposable dependencies."""
import os
import runpy
import secrets
import socket
import time
import shutil
import subprocess
import tempfile
import xml.etree.ElementTree as ET
from pathlib import Path

ROOT = Path(__file__).resolve().parents[2]
MINI = runpy.run_path(str(ROOT / "yudao-module-haiyu-mini/scripts/test_mysql.py"))
STORE = runpy.run_path(str(ROOT / "yudao-module-haiyu/scripts/test_store.py"))


def verify(args, env, action=None):
    executable = shutil.which("redis-server")
    if not executable:
        raise RuntimeError("Redis 7+ is required for the file grant tests")
    with tempfile.TemporaryDirectory(prefix="haiyu-file-redis-") as tmp:
        with socket.socket() as sock:
            sock.bind(("127.0.0.1", 0))
            port = sock.getsockname()[1]
        password = secrets.token_hex(24)
        env.update(HAIYU_FILE_REDIS_PORT=str(port), HAIYU_FILE_REDIS_PASSWORD=password)
        config = Path(tmp) / "redis.conf"
        config.write_text(f'bind 127.0.0.1\nport {port}\nrequirepass {password}\nsave ""\nappendonly no\n',
                          encoding="ascii")
        server = subprocess.Popen([executable, config.name], cwd=tmp, stdout=subprocess.DEVNULL,
                                  stderr=subprocess.DEVNULL, creationflags=getattr(subprocess, "CREATE_NO_WINDOW", 0))
        try:
            for _ in range(100):
                if server.poll() is not None:
                    raise RuntimeError("Disposable Redis failed to start")
                try:
                    with socket.create_connection(("127.0.0.1", port), timeout=0.2):
                        break
                except OSError:
                    time.sleep(0.1)
            else:
                raise RuntimeError("Disposable Redis not ready")
            (action or run_suites)(args, env)
        finally:
            if server.poll() is None:
                server.terminate()
                server.wait(timeout=15)


def verify_persistence_calls():
    """Inspect actual invocation targets. A test may construct a legacy service but may not execute SQL itself."""
    java_home = os.environ.get("JAVA_HOME")
    javap = shutil.which("javap", path=str(Path(java_home) / "bin") if java_home else None)
    if not javap:
        raise RuntimeError("JDK 17 javap is required for persistence checks")
    legacy = ROOT / "yudao-module-haiyu/src/test/resources/phase02/legacy-calls.properties"
    allowed = {row.split("\\:", 1)[0] for row in legacy.read_text(encoding="utf-8").splitlines()
               if row and not row.startswith("#")}
    owners = ("org/springframework/jdbc/core/JdbcTemplate", "org/springframework/jdbc/core/JdbcOperations",
              "org/springframework/jdbc/core/namedparam/", "org/springframework/jdbc/core/simple/JdbcClient",
              "java/sql/Connection", "java/sql/DriverManager", "java/sql/Statement", "java/sql/PreparedStatement",
              "java/sql/ResultSet", "javax/sql/DataSource.getConnection")
    seen = set()
    for module in ("yudao-module-haiyu", "yudao-module-haiyu-mini"):
        for target, scope in (("classes", "main"), ("test-classes", "test")):
            classes = ROOT / module / "target" / target
            candidates = []
            for path in classes.rglob("*.class"):
                content = path.read_bytes()
                if any(name.split(".")[0].encode("ascii") in content for name in owners):
                    candidates.append(path.relative_to(classes).with_suffix("").as_posix().replace("/", "."))
            for name in candidates:
                source = f"{module}/src/{scope}/java/{name.split('$')[0].replace('.', '/')}.java"
                code = subprocess.check_output([javap, "-c", "-p", "-classpath", str(classes), name],
                                               text=True, errors="replace")
                for line in code.splitlines():
                    if "invoke" not in line or "//" not in line:
                        continue
                    called = line.split("//", 1)[1].split(":", 1)[0]
                    if any(owner in called for owner in owners):
                        if scope == "test" or source not in allowed:
                            raise RuntimeError(f"Unapproved persistence invocation in {name}: {called}")
                        seen.add(source)
    if seen != allowed:
        raise RuntimeError(f"Stale persistence allowances: {allowed - seen}")
    print(f"Verified compiled persistence boundaries: {len(seen)} remaining production classes, zero tests")


def run_suites(args, env):
    MINI["prepare"](args, env)
    STORE["prepare"](args, env)
    env["HAIYU_STORE_TEST_PORT"] = env["MINI_MYSQL_TEST_PORT"]
    reports = {}
    for module in ("yudao-module-haiyu", "yudao-module-haiyu-mini"):
        sources = ROOT / module / "src/test/java"
        for source in sources.rglob("*Test.java"):
            name = ".".join(source.relative_to(sources).with_suffix("").parts)
            report = ROOT / module / "target/surefire-reports" / f"TEST-{name}.xml"
            reports[report] = report.stat().st_mtime_ns if report.is_file() else None
    # 原生回归只选择本地测试。AJ 原生 MySQL 用例在本次临时实例的独立库运行。
    subprocess.run(["mysql", *args, "-e", "CREATE DATABASE aj_it"], env=env, check=True)
    env.update(AJ_IT_MYSQL_URL=f"jdbc:mysql://127.0.0.1:{env['MINI_MYSQL_TEST_PORT']}/aj_it"
                               "?useSSL=false&allowPublicKeyRetrieval=true",
               AJ_IT_MYSQL_USER="root", AJ_IT_MYSQL_PASSWORD=env["MYSQL_PWD"])
    with socket.socket() as sock:
        sock.bind(("127.0.0.1", 0))
        env["SPRING_DATA_REDIS_PORT"] = str(sock.getsockname()[1])
    native = {
        "yudao-framework/yudao-spring-boot-starter-biz-data-permission": ("DataPermissionAnnotationInterceptorTest",
                "DataPermissionContextHolderTest",
                "DataPermissionRuleHandlerTest",
                "DataPermissionRuleFactoryImplTest",
                "DataPermissionUtilsTest",
                "DeptDataPermissionRuleTest",),
        "yudao-framework/yudao-spring-boot-starter-biz-tenant": ("TenantUtilsTest",),
        "yudao-framework/yudao-spring-boot-starter-web": ("ApiAccessLogSanitizeTest", "GlobalExceptionHandlerTest"),
        "yudao-module-pay": ("PayChannelServiceTest", "PayNotifyServiceTest", "PayWalletRechargeServiceImplUnitTest",
                             "PayOrderApiImplTest", "PayChannelControllerTest", "PayWalletRechargeControllerSecurityTest",
                             "AbstractWxPayClientTest", "PayNotifyServiceImplUnitTest", "PayOrderServiceTest",
                             "PayRefundServiceTest", "PayEndpointConfigurationTest"),
        "yudao-module-system": ("TenantPackageServiceImplTest",
                             "AdminAuthServiceImplTest", "AuthTenantBrandingTest", "PermissionServiceTest",
                                "MenuServiceImplTest", "SmsChannelServiceTest", "SocialUserServiceImplTest",
                                "SocialClientServiceImplTest", "TenantServiceImplTest",
                                "PermissionRevocationTest"),
        "yudao-module-member": ("MemberUserServiceImplTest", "MemberUserServiceImplStatusTest",
                             "MemberAuthServiceTest", "MemberAuthServiceImplStatusTest"),
        "yudao-module-bpm": ("BpmModelServiceImplTest", "BpmModelPermissionTest"),
        "yudao-module-report": ("AjReportAccessScopeTest", "AjShareAccessServiceImplTest", "AjShareAccessControllerTest",
                             "AjDataSetServiceImplTest", "JmReportTokenServiceImplTest", "UReport2SecurityFilterTest",
                                "ReportDataAccessConfigurationTest"),
    }
    for module, names in native.items():
        sources = ROOT / module / "src/test/java"
        for name in names:
            source, = sources.rglob(name + ".java")
            qualified = ".".join(source.relative_to(sources).with_suffix("").parts)
            report = ROOT / module / "target/surefire-reports" / f"TEST-{qualified}.xml"
            reports[report] = report.stat().st_mtime_ns if report.is_file() else None
    tests = sorted(path.stem.removeprefix("TEST-") for path in reports)
    # Surefire 独立输出嵌套用例，必须检查本轮时间戳，防止漏掉原生 MySQL 组。
    aj = next(path for path in reports if path.name.endswith(".AjDataSetServiceImplTest.xml"))
    for nested in ("MysqlIntegrationTest", "ProTest"):
        report = aj.with_name(f"{aj.stem}${nested}.xml")
        reports[report] = report.stat().st_mtime_ns if report.is_file() else None
    share = next(path for path in reports if path.name.endswith(".AjShareAccessServiceImplTest.xml"))
    report = share.with_name(f"{share.stem}$TenantTest.xml")
    reports[report] = report.stat().st_mtime_ns if report.is_file() else None
    if not tests:
        raise RuntimeError("No Haiyu tests found")
    agent = Path.home() / ".m2/repository/org/mockito/mockito-core/5.17.0/mockito-core-5.17.0.jar"
    if agent.is_file() and "mockito-core" not in env.get("JAVA_TOOL_OPTIONS", ""):
        env["JAVA_TOOL_OPTIONS"] = env.get("JAVA_TOOL_OPTIONS", "") + f' -javaagent:"{agent}"'
    env["MAVEN_ARGS"] = env.get("MAVEN_ARGS", "") + " -DskipTests=false"
    subprocess.run([shutil.which("mvn"), "-o", "-fae", "package",
                    "-Dtest=" + ",".join(tests), "-Dsurefire.failIfNoSpecifiedTests=false",
                    "-DskipTests=false"], cwd=ROOT, env=env, check=True)
    # Require fresh results for every selected suite, including AJ nested tests.
    total = 0
    for path, previous in reports.items():
        if not path.is_file() or path.stat().st_mtime_ns == previous:
            raise RuntimeError(f"No fresh result for {path.name}")
        suite = ET.parse(path).getroot()
        count = int(suite.attrib["tests"])
        if not count or any(int(suite.attrib[key]) for key in ("failures", "errors", "skipped")):
            raise RuntimeError(f"Incomplete regression suite: {path.name}")
        total += count
    verify_persistence_calls()
    print(f"Haiyu and native verified {len(reports)} suites, {total} tests, no skips")


if __name__ == "__main__":
    with tempfile.TemporaryDirectory(prefix="haiyu-isolation-") as directory:
        MINI["run"](directory, verify)
