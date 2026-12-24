"""PyCharm 配置 12 的入口。只运行同目录下的三个离线练习。"""
from pathlib import Path
from tempfile import TemporaryDirectory

import pytest


def main():
    target = Path(__file__).resolve().with_name("mini_cases.py")
    # 临时存放 Playwright 练习产物，不读写课设的 Allure 报告目录。
    with TemporaryDirectory(prefix="python-lesson-") as folder:
        args = [
            str(target), "-v", "-s", "--tb=short", "-p", "no:cacheprovider",
            "--browser-channel=msedge", f"--output={folder}",
        ]
        return int(pytest.main(args))


if __name__ == "__main__":
    raise SystemExit(main())
