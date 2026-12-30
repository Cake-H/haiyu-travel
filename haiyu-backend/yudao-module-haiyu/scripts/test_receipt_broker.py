"""Run after test_refactor.py with JDK 17 and Docker. Uses only synthetic events."""
import os
import secrets
import socket
import subprocess
import tempfile
import time
import xml.etree.ElementTree as ET
from pathlib import Path

HERE = Path(__file__).resolve().parent
IMAGE = "apache/rocketmq:5.3.2"


def free_port():
    with socket.socket() as sock:
        sock.bind(("127.0.0.1", 0))
        return sock.getsockname()[1]


def docker(*args):
    return subprocess.check_output(["docker", *args], text=True, timeout=35).strip()


def wait_for(container, path):
    for _ in range(45):
        result = docker("exec", container, "cat", path)
        if "boot success" in result:
            return
        time.sleep(1)
    raise RuntimeError(result[-800:])


def run(work):
    report = next((HERE.parent / "target/surefire-reports").glob("TEST-*ArchitectureTest.xml"))
    cp = ET.parse(report).find('.//property[@name="java.class.path"]').get("value")
    args = work / "classpath.args"
    args.write_text('-cp "' + cp.replace("\\", "/") + '"', encoding="utf8")
    ns, broker = free_port(), free_port()
    assert ns != broker
    name = "haiyu-probe-" + secrets.token_hex(6)
    # 不挂载宿主机目录，不发布到局域网，测试结束只清理本次启动的容器。
    cid = docker("run", "-d", "--rm", "--name", name, "--memory", "1500m", "--cpus", "2",
                 "-e", "JAVA_OPT_EXT=-Xms256m -Xmx256m -Xmn96m -XX:MaxDirectMemorySize=256m",
                 "-p", f"127.0.0.1:{ns}:9876", "-p", f"127.0.0.1:{broker}:{broker}",
                 IMAGE, "sh", "-c", "sh mqnamesrv >/tmp/ns.log 2>&1")
    proc = None
    try:
        wait_for(cid, "/tmp/ns.log")
        java = str(Path(os.environ["JAVA_HOME"]) / "bin" / "java") if os.getenv("JAVA_HOME") else "java"
        proc = subprocess.Popen([java, "-Dfile.encoding=UTF-8", "-Duser.home=" + str(work), "@" + str(args),
                                 str(HERE / "ReceiptBrokerProbe.java"), str(ns)],
                                cwd=work, stdin=subprocess.PIPE, stdout=subprocess.PIPE,
                                stderr=subprocess.STDOUT, text=True, errors="replace")
        failed_id = None
        for line in proc.stdout:
            print(line.rstrip(), flush=True)
            if line.startswith("NO_ACK "):
                failed_id = line.strip().split()[1]
            if line.strip() == "START_BROKER":
                break
        else:
            raise RuntimeError("probe failed before broker startup")

        config = f"brokerIP1=127.0.0.1\nlistenPort={broker}\nmapedFileSizeCommitLog=16777216\n"
        docker("exec", "-d", cid, "sh", "-c",
               "printf '%s' '" + config + "' >/tmp/probe.conf && "
               "sh mqbroker -n 127.0.0.1:9876 -c /tmp/probe.conf >/tmp/broker.log 2>&1")
        wait_for(cid, "/tmp/broker.log")
        # 新容器不预置业务主题，显式创建并等待路由同步，禁止依赖自动建主题。
        result = docker("exec", cid, "sh", "mqadmin", "updateTopic", "-n", "127.0.0.1:9876",
               "-b", f"127.0.0.1:{broker}", "-t", "HaiyuProbe", "-r", "1", "-w", "1")
        print(result[-300:], flush=True)
        for _ in range(6):
            route = docker("exec", cid, "sh", "mqadmin", "topicRoute", "-n", "127.0.0.1:9876", "-t", "HaiyuProbe")
            if f"127.0.0.1:{broker}" in route:
                print("ROUTE_READY", flush=True)
                break
            time.sleep(4)
        else:
            raise RuntimeError("Broker route missing: " + route[-500:])
        output = proc.communicate("Y\n", timeout=45)[0]
        print(output)
        if proc.returncode or not failed_id or f"ACK {failed_id}" not in output.splitlines():
            raise RuntimeError("missing broker confirmation")
    finally:
        if proc and proc.poll() is None:
            proc.kill()
            proc.wait()
        docker("stop", "-t", "2", cid)


if __name__ == "__main__":
    with tempfile.TemporaryDirectory(prefix="haiyu-broker-") as tmp:
        run(Path(tmp))
