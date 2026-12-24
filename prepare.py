"""在 PyCharm 构建测试用的前端、Java 程序和本地 Allure 工具。"""
import os
from pathlib import Path
import shutil
import subprocess

ROOT = Path(__file__).resolve().parent


def command(name):
    result = shutil.which(name)
    if not result:
        raise RuntimeError(f"请先安装 {name} 并加入 PATH")
    return result


def main():
    node = command("node.exe")
    npm = command("npm.cmd")
    mvn = command("mvn.cmd")
    if not os.getenv("JAVA_HOME"):
        raise RuntimeError("请把 JAVA_HOME 设为 JDK 17 安装目录")
    frontend = ROOT / "hospital/frontend"
    backend = ROOT / "hospital/backend"
    for path in (ROOT / ".tools", frontend):
        subprocess.run([npm, "ci", "--no-audit", "--no-fund"], cwd=path, check=True)
    subprocess.run([node, "node_modules/vite/bin/vite.js", "build",
                    "--outDir", "../backend/src/main/resources/static"],
                   cwd=frontend, check=True)
    subprocess.run([mvn, "-B", "clean", "package"], cwd=backend, check=True)
    print("构建完成。请选择 01 运行医院测试。")


if __name__ == "__main__":
    main()
