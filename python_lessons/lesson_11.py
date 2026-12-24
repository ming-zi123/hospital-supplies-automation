r"""第 11 课　星号、拆开参数与多条件筛选

为什么 ui.row("骨科", "QA-SYR-01") 可以填两个参数，也可以只填一个？
练习前先预测输出，再右键运行此文件。
回到项目　tests/ui.py 第 50-59 行

动手试试
把 print(row(*words)) 换成 print(row())。没有任何条件时会返回什么？
"""

def row(*texts):
    result = ["中心库 QA-SYR-01", "骨科 QA-SYR-01", "骨科 QA-OTHER"]
    for text in texts:
        result = [r for r in result if text in r]
    return result


words = ["骨科", "QA-SYR-01"]
print(row("骨科"))
print(row(*words))
print([*words, "已过账"])
options = {"sep": " / "}
print(*words, **options)
print({**{"qty": 5}, **{"qty": 3}})
