r"""第 02 课　数字、文本、布尔值与 None

控制台看起来同为 5，程序为什么可能认为它们不相等？
练习前先预测输出，再右键运行此文件。
回到项目　tests/ui.py 第 92-96 行

动手试试
把 actual 改成 "05"，比较 actual == str(expected) 和 int(actual) == expected。
"""

actual = "5"
expected = 5
print(type(actual), type(expected))
print(actual == expected)
print(actual == str(expected))
print(actual + "2", int(actual) + 2)
print(type(2.50), type(False))
amount = None
print(amount is None, amount == 0)
