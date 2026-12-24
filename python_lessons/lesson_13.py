r"""第 13 课　断言、异常与清理

脚本打印了错误提示，pytest 就一定会把这个用例判为失败吗？
练习前先预测输出，再右键运行此文件。
回到项目　tests/conftest.py 第 25-34 行

动手试试
把输入列表改成 [3, 3]。收尾会打印几次？为什么？
"""

def check(actual, expected):
    if actual is None:
        raise ValueError("没有读取到数值")
    assert actual == expected, f"实际 {actual}，预期 {expected}"


for value in [3, 5, None]:
    try:
        check(value, 3)
        print("符合预期")
    except (AssertionError, ValueError) as exc:
        print(type(exc).__name__, str(exc))
    finally:
        print("收尾")
