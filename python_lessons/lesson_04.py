r"""第 04 课　读客户端返回的多行文字

两行仓库记录是一整段字符串。怎样单独拿到第二行的 5？
练习前先预测输出，再右键运行此文件。
回到项目　hospital_qa.py 第 70-77 行

动手试试
把 rows[1] 改成 rows[0]，再想一下为什么 rows[2] 会失败。
"""

text = "中心库\t83\r\n骨科\t5\r\n"
rows = text.strip().splitlines()
print(rows)
print(rows[1].split("\t")[1])
print(" / ".join(rows).replace("\t", " "))
code = "HC-0002"
print(code[:3], code[3:], code.startswith("HC-"), code.endswith("02"))
print("server-uuid=demo".partition("=")[2])
