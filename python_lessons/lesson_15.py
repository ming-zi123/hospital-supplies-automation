r"""第 15 课　装饰器和 pytest 的参数化

为什么函数定义上面有好几个 @？这些文字什么时候生效？
练习前先预测输出，再右键运行此文件。
回到项目　tests/test_01_login.py 第 20-31 行

动手试试
把判断的 <= 改成 <。哪一组会先报错？
"""

def title(text):
    def decorate(func):
        func.label = text
        return func
    return decorate


@title("检查可发数量")
def allowed(stock, used):
    return 0 < used <= stock


for qty, expected in [(0, False), (5, True), (6, False)]:
    actual = allowed(5, qty)
    assert actual == expected
    print(allowed.label, qty, actual)
