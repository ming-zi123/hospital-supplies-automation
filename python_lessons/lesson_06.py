r"""第 06 课　列表、元组、循环和拆包

为什么一行 for 能同时给 warehouse 和 qty 两个变量赋值？
练习前先预测输出，再右键运行此文件。
回到项目　tests/test_04_stock.py 第 8-13 行

动手试试
把 rows 增加一项 ("心内科", "4")，第一段中的同一条 print 会执行几次？
"""

rows = [("中心库", "83"), ("骨科", "5")]
values = []
for warehouse, qty in rows:
    print(warehouse, qty)
    values.append(int(qty))
print("全院", sum(values))

for i in range(5):
    if i == 0:
        continue
    if i == 3:
        break
    print("本轮", i)
