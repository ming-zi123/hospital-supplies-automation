r"""第 20 课　从数据到断言，自己完成一次排错

综合使用函数、条件、字典、循环、格式化和断言。先不运行，手算一下每组输入的正确结果。
练习前先预测输出，再右键运行此文件。
回到项目　tests/test_07_consumption.py 第 34-42 行

动手试试
只在这个练习文件中把 used > stock 换成 used >= stock。预测哪组失败，运行后看最后一行报错，再撤销这一处修改。
"""

def settle(stock, used):
    if used <= 0 or used > stock:
        return {"ok": False, "left": stock, "fee": None}
    cents = used * 250
    return {"ok": True, "left": stock - used, "fee": f"{cents / 100:.2f}"}


cases = [(2, (True, 3, "5.00")), (6, (False, 5, None)), (5, (True, 0, "12.50"))]
for qty, expected in cases:
    data = settle(5, qty)
    actual = (data["ok"], data["left"], data["fee"])
    print("输入", qty, "实际", actual)
    assert actual == expected, f"使用 {qty} 件时，预期为 {expected}"
print("三组规则核对完成")
