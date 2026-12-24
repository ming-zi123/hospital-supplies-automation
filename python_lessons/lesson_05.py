r"""第 05 课　分支、缩进与短路判断

仓库有 5 件时，使用 0 件、5 件和 6 件分别怎么处理？
练习前先预测输出，再右键运行此文件。
回到项目　tests/ui.py 第 35-40 行

动手试试
依次把 used 设为 0、5、6。再试试把 > 改成 >=，哪种情况会判断错？
"""

stock = 5
used = 5
if used <= 0:
    status = "数量无效"
elif used > stock:
    status = "库存不足"
else:
    status = "允许过账"

print(status)
print(stock - used if status == "允许过账" else stock)
user = ""
print(user or "（空）")
print(bool(user), not user)
row = None
print(row is not None and row["qty"] > 0)
