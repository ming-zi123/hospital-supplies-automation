r"""第 07 课　字典、集合与接口响应

body["data"][0]["itemCode"] 中，每一步分别取的是什么？
练习前先预测输出，再右键运行此文件。
回到项目　tests/test_09_catalog_edges.py 第 24-30 行

动手试试
把 data 的下标 0 改成 1。若把 itemCode 拼成 itemcode 会怎样？
"""

import json

text = '{"code":0,"data":[{"itemCode":"ALC_01"},{"itemCode":"ALC-02"}]}'
body = json.loads(text)
items = body["data"]
print(type(body), type(items))
print(items[0]["itemCode"])
print(body.get("message", "没有提示"))
roles = {"admin": "ADMIN", "gk_user": "DEPT"}
print(roles["gk_user"], "admin" in roles)
names = {"session", "session", "theme"}
print(len(names), "session" in names)
