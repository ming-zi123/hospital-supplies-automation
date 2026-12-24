r"""第 18 课　日期、批号与正则表达式

今天有效与昨天过期差在哪里？脚本怎么限定临时库名的格式？
练习前先预测输出，再右键运行此文件。
回到项目　tests/sandbox.py 第 15-29 行

动手试试
把第一项的 a 换成大写 A，匹配还会成功吗？
"""

from datetime import date, timedelta
import re
import secrets

day = date(2026, 12, 31)
print(day.strftime("%Y-%m"))
print((day + timedelta(days=1)).isoformat())
print((day - timedelta(days=1)).isoformat())

pattern = r"uitest[0-9a-f]{16}"
for name in ["uitest" + "a" * 16, "uitest123", "hospital_qa"]:
    print(bool(re.fullmatch(pattern, name)))
print(len(secrets.token_hex(8)))
