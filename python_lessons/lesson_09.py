r"""第 09 课　从普通循环读懂推导式

sum(q for _, q in values) 里面的下划线是什么？为什么能求出 5？
练习前先预测输出，再右键运行此文件。
回到项目　tests/test_04_stock.py 第 45-56 行

动手试试
把数量 -3 改为 -2。列表、总和、第一笔负数和类型数量分别发生什么变化？
"""

values = [("调入", 12), ("调入", 8), ("消耗", -12), ("退回", -3)]
quantities = []
for kind, qty in values:
    quantities.append(qty)
print(quantities)
print([q for _, q in values])
print(sum(q for _, q in values))
print(sorted(q for _, q in values if q > 0))
print(len({kind for kind, _ in values}))
print({name: qty for name, qty in [("中心库", 83), ("骨科", 5)]})
print(any(q < 0 for q in quantities), all(q >= 0 for q in quantities))
print(next((q for q in quantities if q < 0), None))
print(",".join(map(str, quantities)))
