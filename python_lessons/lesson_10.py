r"""第 10 课　类、对象与 self

在 ui.login("admin") 里，Python 怎样知道应该操作哪一张网页？
练习前先预测输出，再右键运行此文件。
回到项目　tests/ui.py 第 10-17 行

动手试试
在第一次调用 issue 前增加 other = dept，再打印 other.qty。两次调用后它会是多少？
"""

class Warehouse:
    def __init__(self, name, qty):
        self.name = name
        self.qty = qty

    def issue(self, amount):
        if amount <= 0 or amount > self.qty:
            return False
        self.qty = self.qty - amount
        return True


central = Warehouse("中心库", 83)
dept = Warehouse("骨科", 5)
print(dept.issue(2))
print(central.qty, dept.qty)
print(dept.issue(6))
print(getattr(dept, "price", "未设置单价"))
