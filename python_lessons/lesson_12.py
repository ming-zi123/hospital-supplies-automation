r"""第 12 课　lambda 与等待响应的条件

为什么有时传函数名，有时传函数名后面还跟一对括号？
练习前先预测输出，再右键运行此文件。
回到项目　tests/test_09_catalog_edges.py 第 19-29 行

动手试试
把 body 的第二项去掉再运行。为什么还要比较完整列表，不能只检查 "ALC_01" in codes？
"""

def matches(url):
    return "/api/items?" in url and "keyword=" in url


urls = ["/api/ping", "/api/items?status=ON", "/api/items?keyword=75%25"]
check = matches
print([check(url) for url in urls])
print(list(filter(lambda url: "/api/items?" in url and "keyword=" in url, urls)))
body = {"data": [{"itemCode": "ALC_01"}, {"itemCode": "ALC-02"}]}
codes = [item["itemCode"] for item in body["data"]]
print(codes, codes == ["ALC_01"])
