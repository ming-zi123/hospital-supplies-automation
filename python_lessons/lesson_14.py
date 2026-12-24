r"""第 14 课　模块、导入与程序入口

为什么在 PyCharm 直接运行 main.py 和导入 main 可能产生不同效果？
练习前先预测输出，再右键运行此文件。
回到项目　main.py 第 53-63 行

动手试试
把 parse_args 里面的列表改成 []，再改成 ["before"]，前两个值分别是什么？
"""

import argparse
import platform as info
from pathlib import Path


def main():
    parser = argparse.ArgumentParser()
    parser.add_argument("action", nargs="?", default="test")
    parser.add_argument("--headed", action="store_true")
    args = parser.parse_args(["test", "--headed"])
    print(args.action, args.headed)
    print(Path(__file__).name)
    print(info.python_version())


if __name__ == "__main__":
    main()
