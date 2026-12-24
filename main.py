"""在 PyCharm 中右键运行本文件，默认执行医院系统测试并生成报告。"""
import argparse
import os
from pathlib import Path
import subprocess
import sys
import webbrowser

import pytest

import hospital_qa as qa


def generate_report(results: Path, report: Path) -> Path:
    """直接运行 Allure 的 Java 主类。"""
    lib = qa.HOME / ".tools/node_modules/allure-commandline/dist/lib"
    if not qa.JAVA.is_file() or not list(lib.glob("allure-commandline-*.jar")):
        raise RuntimeError("找不到 JDK 17 或项目中的 Allure 依赖，请检查项目路径。")
    subprocess.run([
        qa.JAVA, "-Dfile.encoding=UTF-8", "-cp", os.pathsep.join(map(str, [lib / "*", lib / "config"])),
        "io.qameta.allure.CommandLine", "generate", results, "--single-file",
        "--lang", "zh", "--clean", "-o", report,
    ], cwd=qa.HOME, check=True, creationflags=subprocess.CREATE_NO_WINDOW)
    return report / "index.html"


def preview(report: Path, open_browser: bool):
    if not report.is_file():
        raise FileNotFoundError("还没有报告，请先运行医院测试。")
    print(f"报告文件  {report}")
    if open_browser:
        webbrowser.open(report.as_uri())


def run_tests(env_check: bool, headed: bool, open_browser: bool) -> int:
    output = qa.HOME / "env-check"
    prefix = "" if env_check else "hospital-"
    results = output / (prefix + "results")
    report = output / (prefix + "report")
    targets = ["check_env.py"] if env_check else ["tests"]
    args = [*targets, "-v", "--tb=short", "--clean-alluredir",
            f"--alluredir={results}", f"--output={output / (prefix + 'artifacts')}"]
    if headed:
        args.append("--headed")
    code = pytest.main(args)
    if code in (pytest.ExitCode.OK, pytest.ExitCode.TESTS_FAILED) and any(results.glob("*-result.json")):
        preview(generate_report(results, report), open_browser)
    elif code == pytest.ExitCode.OK:
        raise RuntimeError("没有生成本次 Allure 结果，请检查项目解释器和 pytest 插件。")
    return int(code)


def main() -> int:
    os.chdir(qa.HOME)
    parser = argparse.ArgumentParser()
    parser.add_argument("action", nargs="?", default="test",
                        choices=["test", "start", "stop", "status", "report", "env", "before", "after"])
    parser.add_argument("--headed", action="store_true")
    parser.add_argument("--no-open", action="store_true")
    args = parser.parse_args()
    print(f"Python 解释器  {sys.executable}", flush=True)
    if args.action in ("test", "env"):
        return run_tests(args.action == "env", args.headed, not args.no_open)
    if args.action == "report":
        preview(qa.HOME / "env-check/hospital-report/index.html", not args.no_open)
        return 0
    if args.action in ("before", "after"):
        preview(qa.HOME / "reports" / f"{args.action}.html", not args.no_open)
        return 0
    qa.load(args.action)
    if args.action == "start":
        qa.start()
        if not args.no_open:
            webbrowser.open(qa.URL)
    elif args.action == "stop":
        qa.stop()
    else:
        for port, name in [(13316, "测试数据库"), (18081, "医院网页")]:
            if not qa.owned(port):
                print(f"{name}未启动")
                continue
            if port == 13316:
                qa.verify_db()
                print("测试数据库运行中  hospital_qa  127.0.0.1:13316")
            else:
                qa.check_web()
                print(f"医院网页运行中  {qa.URL}")
    return 0


if __name__ == "__main__":
    sys.exit(main())
