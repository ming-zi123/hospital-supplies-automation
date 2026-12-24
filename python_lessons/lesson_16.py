r"""第 16 课　yield、生成器与 with 的生命周期

为什么函数运行到 yield 后还能继续执行？清理到底在什么时候发生？
练习前先预测输出，再右键运行此文件。
回到项目　tests/conftest.py 第 9-22 行

动手试试
在 with 内的 print 下面再缩进相同的四个空格写 print("再核对一次")。它排在进入和离开的什么位置？
"""

from contextlib import contextmanager


def stages():
    yield "准备"
    yield "完成"


flow = stages()
print(next(flow))
print(next(flow))


@contextmanager
def sample():
    print("进入，准备本地列表")
    try:
        yield [5]
    finally:
        print("离开，执行清理逻辑")


with sample() as rows:
    print("使用数据", rows[0])
print("整个范围结束")
