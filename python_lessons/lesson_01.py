r"""第 01 课　变量、赋值与第一次输出

预测一下。如果骨科在库 5 件，过账 2 件，程序打印什么？原来的 5 会自动变成 3 吗？
练习前先预测输出，再右键运行此文件。
回到项目　tests/test_07_consumption.py 第 5-6 行

动手试试
把 used 从 2 改成 5，再改成 6。为什么第二次会算出负数？
"""

# 只在内存里算一次，打印不会修改数据库。
stock = 5
used = 2
left = stock - used

print("当前库存", stock)
print("本次使用", used)
print("预计剩余", left)
print("每件金额", 5 / 2)
