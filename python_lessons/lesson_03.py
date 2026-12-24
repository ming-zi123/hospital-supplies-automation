r"""第 03 课　字符串、转义符和 f-string

为什么一行数据库结果会写成 "2.5000\t5.00"？为什么金额会有两个零？
练习前先预测输出，再右键运行此文件。
回到项目　tests/ui.py 第 94-103 行

动手试试
把 .2f 换成 .4f，再把 "B" * 63 改成 "B" * 64。
"""

qty = 2
price = 2.5
print(f"{qty} 件合计 {qty * price:.2f} 元")
result = "2.5000\t5.00"
print(result)
print(repr(result))
sql = ("SELECT unit "
       "FROM item WHERE item_code='HC-0002'")
print(sql)
batch = "B" * 63 + "Z"
print(len(batch), batch[-1])
