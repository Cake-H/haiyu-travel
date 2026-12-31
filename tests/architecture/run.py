"""Repository-level architecture checks and lint. Run with Python 3.9+."""
import argparse
import ast
import os
from pathlib import Path
import shutil
import subprocess
import sys
import tokenize
from xml.etree import ElementTree

HERE = Path(__file__).resolve().parent
ROOT = HERE.parents[1]
MODULE = ROOT / "haiyu-backend/yudao-module-haiyu"
PACKAGE = "cn.iocoder.yudao.module.haiyu.framework"


def tooling():
    """Include Python utilities in the inventory, without running their code."""
    paths = subprocess.check_output(
        ["git", "ls-files", "-z", "--cached", "--others", "--exclude-standard", "--", "haiyu-*/**/*.py"],
        cwd=ROOT
    ).decode("utf8").split("\0")
    files = imports = 0
    for name in sorted(set(paths)):
        if not name or not (ROOT / name).is_file():
            continue
        with tokenize.open(ROOT / name) as source:
            tree = ast.parse(source.read(), filename=name)
        files += 1
        imports += sum(isinstance(n, (ast.Import, ast.ImportFrom)) for n in ast.walk(tree))
    print(f"Python tooling inventory: {files} files, {imports} import statements", flush=True)


def backend(offline):
    suites = ["ArchitectureTest", "Batch2ArchitectureAndSecurityTest"]
    batch3 = MODULE / "src/test/java" / PACKAGE.replace(".", "/") / "Batch3FeatureAndSecurityTest.java"
    if batch3.is_file():
        suites.append(batch3.stem)
    reports = {s: MODULE / "target/surefire-reports" / f"TEST-{PACKAGE}.{s}.xml" for s in suites}
    previous = {p: p.stat().st_mtime_ns if p.exists() else None for p in reports.values()}

    # Same local Mockito agent as the existing isolated regression script.
    env = os.environ.copy()
    agent = Path.home() / ".m2/repository/org/mockito/mockito-core/5.17.0/mockito-core-5.17.0.jar"
    opts = env.get("JAVA_TOOL_OPTIONS", "")
    if agent.is_file() and "mockito-core" not in opts:
        env["JAVA_TOOL_OPTIONS"] = (opts + f' -javaagent:"{agent}"').strip()
    mvn = shutil.which("mvn")
    if not mvn:
        raise RuntimeError("Maven not found. See docs/guides/setup.md")
    subprocess.run([mvn, *(["-o"] if offline else []), "-B", "-ntp", "-f", "haiyu-backend/pom.xml",
                    "-pl", ":yudao-module-haiyu", "-am", "-Dtest=" + ",".join(suites),
                    "-Dsurefire.failIfNoSpecifiedTests=false", "-DskipTests=false", "test"],
                   cwd=ROOT, env=env, check=True)
    for name, path in reports.items():
        if not path.is_file() or path.stat().st_mtime_ns == previous[path]:
            raise RuntimeError(f"Missing fresh Surefire report: {path}")
        suite = ElementTree.parse(path).getroot()
        if (suite.get("name") != PACKAGE + "." + name or int(suite.attrib["tests"]) < 1
                or any(int(suite.attrib[k]) for k in ("failures", "errors", "skipped"))):
            raise RuntimeError(f"Incomplete or failed suite: {path}")
        print(f"{name}: {suite.attrib['tests']} passed")


def main():
    parser = argparse.ArgumentParser(description=__doc__)
    parser.add_argument("--static", action="store_true", help="skip Maven, no JUnit coverage")
    parser.add_argument("--offline", action="store_true", help="Maven offline mode")
    parser.add_argument("--list", action="store_true", help="show every matched source location")
    parser.add_argument("--strict-review", action="store_true", help="fail on new advisory edges")
    parser.add_argument("--lint", action="store_true", help="warn on known imports and fail on new ones")
    args = parser.parse_args()
    tooling()
    flags = ["--list"] if args.list else []
    if args.strict_review:
        flags.append("--strict-review")
    if args.lint:
        flags.append("--lint")
    checks = subprocess.run(["node", str(HERE / "boundary.cjs"), *flags], cwd=ROOT)
    if not args.static:
        backend(args.offline)
    else:
        print("Static only: Maven ArchitectureTest was NOT run.")
    return checks.returncode


if __name__ == "__main__":
    sys.exit(main())
