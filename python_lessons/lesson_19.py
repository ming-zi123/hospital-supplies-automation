r"""第 19 课　看懂程序怎样启动别的程序

为什么自动化里既有 Python 进程，又有 Java 和浏览器进程？
练习前先预测输出，再右键运行此文件。
回到项目　hospital_qa.py 第 80-90 行

动手试试
把固定表达式 5 - 2 改成 83 + 5。输出和退出码都会改变吗？
"""

import subprocess
import sys

base = {"LANG": "zh", "MODE": "demo"}
selected = {k: v for k, v in base.items() if k != "MODE"}
print({**selected, "MODE": "practice"})

args = [sys.executable, "-c", "print(5 - 2)"]
result = subprocess.run(args, capture_output=True, text=True, check=True)
print("退出码", result.returncode)
print("输出", result.stdout.strip())
