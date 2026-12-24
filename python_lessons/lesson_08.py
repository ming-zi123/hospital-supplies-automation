r"""第 08 课　函数、参数、作用域与返回值

为什么 register 要写 return number，而点击按钮的 post 没有写 return？
练习前先预测输出，再右键运行此文件。
回到项目　tests/test_07_consumption.py 第 9-23 行

动手试试
把最后一行前面加上 stock = remaining(stock)。最后会打印多少？
"""

def remaining(stock: int, used: int = 2) -> int:
    if used <= 0 or used > stock:
        return stock
    stock = stock - used
    return stock


stock = 5
print(remaining(stock))
print(remaining(stock, 6))
print(remaining(used=1, stock=stock))
print("外层的 stock", stock)
