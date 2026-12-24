# 医院耗材自动化测试 · Python 零基础补习

先打开 lesson_01.py，找到 left = stock - used。在运行之前写下预期结果。然后右键文件选运行，在 PyCharm 下方对照答案。把 used = 2 改成 used = 5，重新运行后按 Ctrl + Z 恢复。前 20 节可以各自打开和运行。第 21 节请在顶部选 12 离线网页练习。

配置 11 打开配套交互讲义，支持查语法、展开参考输出并对照项目源码。前 7 课掌握数据和控制流程，8–13 课读函数与断言，14–16 课读 pytest，17–19 课读工程辅助代码，20–21 课综合练习。

英文引号、括号、冒号请切换到英文输入法输入。需要时在行号旁打断点，选择调试，F8 走到下一行，F7 进入自定义函数，F9 恢复执行。练习只改 python_lessons 下的文件，保持 tests 下的正式用例不变。参考输出和项目摘录只对应编写时的版本。

- 01　[变量、赋值与第一次输出](lesson_01.py)
- 02　[数字、文本、布尔值与 None](lesson_02.py)
- 03　[字符串、转义符和 f-string](lesson_03.py)
- 04　[读客户端返回的多行文字](lesson_04.py)
- 05　[分支、缩进与短路判断](lesson_05.py)
- 06　[列表、元组、循环和拆包](lesson_06.py)
- 07　[字典、集合与接口响应](lesson_07.py)
- 08　[函数、参数、作用域与返回值](lesson_08.py)
- 09　[从普通循环读懂推导式](lesson_09.py)
- 10　[类、对象与 self](lesson_10.py)
- 11　[星号、拆开参数与多条件筛选](lesson_11.py)
- 12　[lambda 与等待响应的条件](lesson_12.py)
- 13　[断言、异常与清理](lesson_13.py)
- 14　[模块、导入与程序入口](lesson_14.py)
- 15　[装饰器和 pytest 的参数化](lesson_15.py)
- 16　[yield、生成器与 with 的生命周期](lesson_16.py)
- 17　[文件路径、编码与 JSON](lesson_17.py)
- 18　[日期、批号与正则表达式](lesson_18.py)
- 19　[看懂程序怎样启动别的程序](lesson_19.py)
- 20　[从数据到断言，自己完成一次排错](lesson_20.py)
- 21　[让 pytest 驱动浏览器做三次检索](mini_cases.py)

## 按项目文件或用例编号回查

| 用例范围 | 文件 | 读代码时重点看 | 对应课程 |
|---|---|---|---|
| 工程文件 | [main.py](../main.py) | 运行入口、参数展开、路径、外部命令与退出码 | [08](lesson_08.py)、[11](lesson_11.py)、[14](lesson_14.py)、[17](lesson_17.py)、[19](lesson_19.py) |
| 工程文件 | [hospital_qa.py](../hospital_qa.py) | 配置、字典合并、正则、文件读写和进程 | [07](lesson_07.py)、[08](lesson_08.py)、[11](lesson_11.py)、[17](lesson_17.py)、[18](lesson_18.py)、[19](lesson_19.py) |
| 工程文件 | [tests/conftest.py](../tests/conftest.py) | fixture 传值、截图钩子、异常处理与 yield | [10](lesson_10.py)、[13](lesson_13.py)、[15](lesson_15.py)、[16](lesson_16.py) |
| 工程文件 | [tests/ui.py](../tests/ui.py) | 类、self、可变参数、条件表达式和断言 | [02](lesson_02.py)、[05](lesson_05.py)、[08](lesson_08.py)、[10](lesson_10.py)、[11](lesson_11.py)、[13](lesson_13.py) |
| 工程文件 | [tests/sandbox.py](../tests/sandbox.py) | 生成器、上下文管理、样例重置与 finally | [09](lesson_09.py)、[13](lesson_13.py)、[16](lesson_16.py)、[17](lesson_17.py)、[18](lesson_18.py)、[19](lesson_19.py) |
| TC01–05 登录 | [tests/test_01_login.py](../tests/test_01_login.py) | 集合推导式检查 Cookie，参数化四类拒绝登录 | [05](lesson_05.py)、[07](lesson_07.py)、[09](lesson_09.py)、[15](lesson_15.py)、[21](mini_cases.py) |
| TC06–11 耗材管理 | [tests/test_02_catalog.py](../tests/test_02_catalog.py) | 准备函数、拆包填写多项、搜索框定位 | [06](lesson_06.py)、[08](lesson_08.py)、[15](lesson_15.py)、[21](mini_cases.py) |
| TC12–17 入库 | [tests/test_03_receipts.py](../tests/test_03_receipts.py) | 可选参数、真假判断、相对有效期、两列结果 | [03](lesson_03.py)、[05](lesson_05.py)、[08](lesson_08.py)、[18](lesson_18.py) |
| TC18–22 库存 | [tests/test_04_stock.py](../tests/test_04_stock.py) | 元组循环、转整数、列表推导、排序与求和 | [02](lesson_02.py)、[06](lesson_06.py)、[09](lesson_09.py) |
| TC23–28 请领 | [tests/test_05_requests.py](../tests/test_05_requests.py) | 同一审批函数接收不同核准量，切换账号 | [05](lesson_05.py)、[06](lesson_06.py)、[15](lesson_15.py) |
| TC29–35 调拨 | [tests/test_06_transfers.py](../tests/test_06_transfers.py) | 辅助函数、默认筛选、两个页面对象复用 | [06](lesson_06.py)、[08](lesson_08.py)、[10](lesson_10.py)、[21](mini_cases.py) |
| TC36–40 消耗 | [tests/test_07_consumption.py](../tests/test_07_consumption.py) | 默认单号、返回新单号、明细字符串核对 | [02](lesson_02.py)、[03](lesson_03.py)、[08](lesson_08.py)、[13](lesson_13.py)、[20](lesson_20.py) |
| TC41–45 结算 | [tests/test_08_periods.py](../tests/test_08_periods.py) | 当前年月、步骤范围、关联查询字符串拼接 | [03](lesson_03.py)、[08](lesson_08.py)、[16](lesson_16.py)、[18](lesson_18.py) |
| TC46–50 目录边界 | [tests/test_09_catalog_edges.py](../tests/test_09_catalog_edges.py) | 监听响应、字典取值、列表推导、精确比较 | [07](lesson_07.py)、[09](lesson_09.py)、[12](lesson_12.py)、[13](lesson_13.py)、[21](mini_cases.py) |
| TC51–56 入库边界 | [tests/test_10_receipt_edges.py](../tests/test_10_receipt_edges.py) | 批号重复拼接、金额文本、参数化取值 | [02](lesson_02.py)、[03](lesson_03.py)、[08](lesson_08.py)、[15](lesson_15.py) |
| TC57–60 过账边界 | [tests/test_11_posting_edges.py](../tests/test_11_posting_edges.py) | 下标循环、对象引用、标签页和重复提交 | [05](lesson_05.py)、[06](lesson_06.py)、[10](lesson_10.py)、[13](lesson_13.py) |
| 工程文件 | [check_env.py](../check_env.py) | 三引号多行文本、类型提示、离线页面与步骤 | [03](lesson_03.py)、[08](lesson_08.py)、[15](lesson_15.py)、[21](mini_cases.py) |
| 工程文件 | [check_hospital.py](../check_hospital.py) | 自动准备、角色数据参数化与可选检查项 | [05](lesson_05.py)、[07](lesson_07.py)、[15](lesson_15.py)、[16](lesson_16.py)、[21](mini_cases.py) |

# 01　变量、赋值与第一次输出

**先想一想**　预测一下。如果骨科在库 5 件，过账 2 件，程序打印什么？原来的 5 会自动变成 3 吗？

在 PyCharm 打开本节对应的文件。右键编辑区空白处，选“运行”。窗口下面出现的文字就是输出。第一行三个引号包起来的是这份练习的说明，运行时不会自动打印。

等号右边先求值，再让左边的名字指向结果。Python 直接写 stock = 5 就能使用整数，不用像 Java 那样在前面写 int。加减乘除写成 + - * /，其中 / 得到的是浮点结果。每行结尾通常不写分号。

print 是把信息显示到运行窗口的函数。英文小括号表示调用，逗号分隔不同参数。带引号的“库存”是原样显示的文字，不带引号的 stock 要先查变量的值。# 后是单行注释。ORDER 用大写表示约定不去改的量，写成 order 会成为另一个名字。

**练习文件**　[lesson_01.py](lesson_01.py)

```python
# 只在内存里算一次，打印不会修改数据库。
stock = 5
used = 2
left = stock - used

print("当前库存", stock)
print("本次使用", used)
print("预计剩余", left)
print("每件金额", 5 / 2)
```

**原始练习的参考输出**

```text
当前库存 5
本次使用 2
预计剩余 3
每件金额 2.5
```

**动手试试**　把 used 从 2 改成 5，再改成 6。为什么第二次会算出负数？

**对照答案**　剩余依次是 0 和 -1。减法只负责计算，还得写条件判断才能阻止超量过账。项目里的 TC38 就会检查超量是否被拒绝。

**回到项目**　[tests/test_07_consumption.py](../tests/test_07_consumption.py) 第 5-6 行

```python
pytestmark = allure.feature("07 科室消耗")
ORDER = "QA-XH-002"
```

# 02　数字、文本、布尔值与 None

**先想一想**　控制台看起来同为 5，程序为什么可能认为它们不相等？

引号内的 "5" 是 str 字符串，5 是 int 整数，2.5 是 float 浮点数。True 和 False 是 bool 布尔值，用于表达条件是否成立。None 表示这里没有值。Python 的大小写很重要，空值写 None。

type(x) 查看类型。== 比较值。str(5) 把数字转成文本，int("5") 则反过来。int("5.00") 会报 ValueError，不能把任意字符直接当作整数。加号对文本做拼接，对数字做加法。

项目的 mysql 客户端把查询结果交给 Python 时是文本，所以 ui.check 会把预期值转成 str。TC36 的待确认金额尚未生成，TC54 的单价是确定的零。没有金额和金额为零在业务上不同。

**练习文件**　[lesson_02.py](lesson_02.py)

```python
actual = "5"
expected = 5
print(type(actual), type(expected))
print(actual == expected)
print(actual == str(expected))
print(actual + "2", int(actual) + 2)
print(type(2.50), type(False))
amount = None
print(amount is None, amount == 0)
```

**原始练习的参考输出**

```text
<class 'str'> <class 'int'>
False
True
52 7
<class 'float'> <class 'bool'>
True False
```

**动手试试**　把 actual 改成 "05"，比较 actual == str(expected) 和 int(actual) == expected。

**对照答案**　前者是 False，后者是 True。验证数量可以按数字比较，验证编码时可能必须保留前导零。

**回到项目**　[tests/ui.py](../tests/ui.py) 第 92-96 行

```python
    def check(self, sql, expected):
        with allure.step(f"核对数据库，预期值为 {expected}"):
            value = self.db.sql(sql)
            allure.attach(f"{sql}\n\n实际结果  {value}", "数据库核对", allure.attachment_type.TEXT)
            assert value == str(expected), f"{sql}，实际为 {value}，预期为 {expected}"
```

# 03　字符串、转义符和 f-string

**先想一想**　为什么一行数据库结果会写成 "2.5000\t5.00"？为什么金额会有两个零？

单引号和双引号都能定义字符串。外面用双引号时里面可直接放 SQL 的单引号。反斜杠加 t 表示一个制表符，反斜杠加 n 表示换行。repr 会把看不见的字符显示出来，特别适合排查断言。

字符串前面的 f 让大括号内的 Python 表达式先求值。冒号后的 .2f 表示用两位小数展示。它只影响这次输出的格式。金额示例选了可以准确表示的 2.5，实际项目核对金额时使用明确的小数文本。

两个相邻的字符串字面量可以自动连起来。项目会把很长的 SQL 放进括号分两行写，要记得在单词之间保留空格。TC51 用重复和拼接构造长度恰好的批号。

**练习文件**　[lesson_03.py](lesson_03.py)

```python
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
```

**原始练习的参考输出**

```text
2 件合计 5.00 元
2.5000	5.00
'2.5000\t5.00'
SELECT unit FROM item WHERE item_code='HC-0002'
64 Z
```

**动手试试**　把 .2f 换成 .4f，再把 "B" * 63 改成 "B" * 64。

**对照答案**　金额显示 5.0000，批号长度变成 65。保留末尾 Z 可以发现保存时是否被截断。

**回到项目**　[tests/ui.py](../tests/ui.py) 第 94-103 行

```python
            value = self.db.sql(sql)
            allure.attach(f"{sql}\n\n实际结果  {value}", "数据库核对", allure.attachment_type.TEXT)
            assert value == str(expected), f"{sql}，实际为 {value}，预期为 {expected}"

    def stock(self, central, dept):
        self.check("SELECT GROUP_CONCAT(on_hand_qty ORDER BY warehouse_id) "
                   "FROM stock_balance WHERE lot_id=1", f"{central},{dept}")
        self.check("SELECT GROUP_CONCAT(q ORDER BY warehouse_id) FROM "
                   "(SELECT warehouse_id,SUM(delta_qty) q FROM stock_movement "
                   "WHERE lot_id=1 GROUP BY warehouse_id) AS movements", f"{central},{dept}")
```

# 04　读客户端返回的多行文字

**先想一想**　两行仓库记录是一整段字符串。怎样单独拿到第二行的 5？

序号从 0 开始。rows[0] 取第一行，rows[-1] 取最后一行。text[:3] 从开头取到下标 3 之前，text[3:] 取剩余部分。切片包括左端，不包括右端。

strip 去掉首尾空白，splitlines 按换行拆分，split 按指定符号拆分，join 用分隔符重新连接。字符串方法返回新内容，原字符串不会被就地改写。partition 总是给三段，按第一次出现的分隔符拆开，索引 2 是第三段。

在 hospital_qa.py 里读服务器标识时，先找以 server-uuid= 开头的行，取等号后面那一段。这里只处理虚构文本。不要打开本机真实凭据文件做练习。

**练习文件**　[lesson_04.py](lesson_04.py)

```python
text = "中心库\t83\r\n骨科\t5\r\n"
rows = text.strip().splitlines()
print(rows)
print(rows[1].split("\t")[1])
print(" / ".join(rows).replace("\t", " "))
code = "HC-0002"
print(code[:3], code[3:], code.startswith("HC-"), code.endswith("02"))
print("server-uuid=demo".partition("=")[2])
```

**原始练习的参考输出**

```text
['中心库\t83', '骨科\t5']
5
中心库 83 / 骨科 5
HC- 0002 True True
demo
```

**动手试试**　把 rows[1] 改成 rows[0]，再想一下为什么 rows[2] 会失败。

**对照答案**　第一行数量是 83。只有两行，可用的非负下标为 0、1。访问 2 会触发 IndexError。

**回到项目**　[hospital_qa.py](../hospital_qa.py) 第 70-77 行

```python
def verify_db():
    require(owned(13316), "测试数据库未启动")
    uid = next(x.partition("=")[2].strip() for x in (DATA/"auto.cnf").read_text().splitlines()
               if x.startswith("server-uuid="))
    port, actual, folder = query("SELECT @@port,@@server_uuid,@@datadir;").split("\t")
    require(port == "13316" and uid == actual and Path(folder).samefile(DATA)
            and actual == conf.get("uuid", uid), "实例标识或目录不符，已拒绝操作")
    return uid
```

# 05　分支、缩进与短路判断

**先想一想**　仓库有 5 件时，使用 0 件、5 件和 6 件分别怎么处理？

if 后写条件和英文冒号。下一行向右缩进四个空格，表示它属于这个分支。elif 是前面不成立时再判断，else 处理剩下的情况。缩进退回去表示这个分支结束。Java 的花括号在这里由缩进承担大部分作用。

and 要求两边同时成立，or 允许其中一边成立，not 取反。前面已经足以决定答案时就不再算后面，称为短路。None、0、空字符串和空容器在条件中都被视为假。比较是否为 None 时用 is None，比较具体数值或文字用 ==。

a if 条件 else b 叫条件表达式，它会选一个结果。ui.click 用它选择在哪个区域找按钮。or 也能返回操作数本身，所以 user or "（空）" 能给空账号提供显示文字。用例里的空账号仍是空串。

**练习文件**　[lesson_05.py](lesson_05.py)

```python
stock = 5
used = 5
if used <= 0:
    status = "数量无效"
elif used > stock:
    status = "库存不足"
else:
    status = "允许过账"

print(status)
print(stock - used if status == "允许过账" else stock)
user = ""
print(user or "（空）")
print(bool(user), not user)
row = None
print(row is not None and row["qty"] > 0)
```

**原始练习的参考输出**

```text
允许过账
0
（空）
False True
False
```

**动手试试**　依次把 used 设为 0、5、6。再试试把 > 改成 >=，哪种情况会判断错？

**对照答案**　正常结果依次是无效保留 5、允许剩 0、不足保留 5。改成 >= 会把恰好用完误判为超量。最后一行会跳过对 None 的取值操作。

**回到项目**　[tests/ui.py](../tests/ui.py) 第 35-40 行

```python
    @allure.step("打开菜单「{name}」")
    def menu(self, name):
        if name != "库存查询" or not self.page.url.endswith("/stock"):
            self.page.get_by_role("menuitem", name=name, exact=True).click()
        expect(self.page.locator("header.el-header .title")).to_have_text(name)
        self.rows.first.wait_for(state="visible")
```

# 06　列表、元组、循环和拆包

**先想一想**　为什么一行 for 能同时给 warehouse 和 qty 两个变量赋值？

列表用方括号把多个元素排在一起，可以 append 追加。元组常写成由逗号分隔的一组值，适合表示一对相关信息。这里列表里面有两个元组，每个元组恰好两个值，循环每次把它们依次分给两个名字，叫拆包。

range(3) 产生 0、1、2，不含结尾 3。continue 跳过当轮剩余代码，break 退出整个循环。项目等待临时服务时会略过不符合条件的端口，并在进程已经退出时结束等待。

把 list 赋给另一个名字不会复制列表。两个名字可能指向同一份数据。列表本身内容改变后两边都能看到。只需浅复制时可用 rows.copy()。append 就地修改并返回 None，不要写成 rows = rows.append(...)。

**练习文件**　[lesson_06.py](lesson_06.py)

```python
rows = [("中心库", "83"), ("骨科", "5")]
values = []
for warehouse, qty in rows:
    print(warehouse, qty)
    values.append(int(qty))
print("全院", sum(values))

for i in range(5):
    if i == 0:
        continue
    if i == 3:
        break
    print("本轮", i)
```

**原始练习的参考输出**

```text
中心库 83
骨科 5
全院 88
本轮 1
本轮 2
```

**动手试试**　把 rows 增加一项 ("心内科", "4")，第一段中的同一条 print 会执行几次？

**对照答案**　会打印三个仓库，总数为 92。第二个循环只打印 1、2。一次用例内循环多次，仍只生成一个用例结果。

**回到项目**　[tests/test_04_stock.py](../tests/test_04_stock.py) 第 8-13 行

```python
@allure.title("TC18 注射器分仓余额为中心库 83 件、骨科 5 件")
def test_balance(ui):
    ui.login("admin")
    for warehouse, qty in [("中心库", "83"), ("骨科二级库", "5")]:
        expect(ui.row(warehouse, "QA-SYR-01").locator("td").nth(6)).to_have_text(qty)
    ui.stock(83, 5)
```

# 07　字典、集合与接口响应

**先想一想**　body["data"][0]["itemCode"] 中，每一步分别取的是什么？

字典按键取值，列表按位置取值。先拿到 data 这个列表，再取下标 0 对应的第一条字典，最后按 itemCode 得到编码。若 data 是空列表，必须先检查长度再取第一项。

JSON 是一种数据文本格式。json.loads 把 JSON 文本转成 Python 数据，json.dumps 做反方向转换。JSON 的 true、false、null 对应 Python 的 True、False、None。项目中 resp.value.json() 已经完成解析，不必再对字典调用 loads。

字典的 get 可以在缺少键时给默认值。集合只保留不同元素，适合问某名字是否存在。若需要查重复条数，不要提前转集合。TC01 判断 Cookie 名存在才适合使用集合。

**练习文件**　[lesson_07.py](lesson_07.py)

```python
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
```

**原始练习的参考输出**

```text
<class 'dict'> <class 'list'>
ALC_01
没有提示
DEPT True
2 True
```

**动手试试**　把 data 的下标 0 改成 1。若把 itemCode 拼成 itemcode 会怎样？

**对照答案**　第二条是 ALC-02。字典键区分大小写，直接访问不存在的键会报 KeyError。对必填字段直接读取可以尽早暴露响应结构异常。

**回到项目**　[tests/test_09_catalog_edges.py](../tests/test_09_catalog_edges.py) 第 24-30 行

```python
        body = resp.value.json()
        assert body["code"] == 0
        codes = [item["itemCode"] for item in body["data"]]
        expect(ui.rows).to_have_count(len(codes))
        expect(ui.row(expected)).to_be_visible()
        allure.attach(", ".join(codes), "检索返回的耗材编码", allure.attachment_type.TEXT)
        assert codes == [expected], f"关键词 {keyword} 应仅命中 {expected}，实际返回 {codes}"
```

# 08　函数、参数、作用域与返回值

**先想一想**　为什么 register 要写 return number，而点击按钮的 post 没有写 return？

def 给一组操作取名。运行到 def 先定义函数，调用时才执行缩进的函数体。定义时括号里的名字叫形参，调用时传进去的实际内容叫实参。位置参数按顺序对应，关键字参数按名字对应。没有提供某个可选参数时才会使用默认值。

return 把结果交回调用位置并立即结束本次函数。函数没有显式返回值时，结果是 None。print 只输出内容，不能替代 return。TC38 必须取到新单号，才能将它交给 post。否则 post(ui) 会操作默认的 QA-XH-002。

函数内新赋值的名字通常是局部变量，不会自动替换外面的同名变量。hospital_qa.load 用 global 告诉 Python 其中两个名字要绑定到模块级。这里的数量示例通过返回值传递变化。参数后的 : int 和 -> int 是给读者和编辑器看的类型提示，不会强行转类型。

**练习文件**　[lesson_08.py](lesson_08.py)

```python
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
```

**原始练习的参考输出**

```text
3
5
4
外层的 stock 5
```

**动手试试**　把最后一行前面加上 stock = remaining(stock)。最后会打印多少？

**对照答案**　会打印 3。调用函数先返回 3，这次用赋值语句把外面的 stock 重新绑定到了 3。只调用而不接收返回值时，外面的整数不会变化。

**回到项目**　[tests/test_07_consumption.py](../tests/test_07_consumption.py) 第 9-23 行

```python
def register(ui, qty):
    ui.click("登记消耗")
    ui.choose(ui.dialog, "QA-SYR-01")
    ui.number(qty)
    ui.click("保存", ui.dialog)
    ui.message("消耗单已建")
    number = ui.db.sql("SELECT consumption_no FROM consumption WHERE id>2")
    assert number.startswith("XH")
    expect(ui.row(number)).to_contain_text("待确认")
    return number


def post(ui, number=ORDER):
    ui.action(number, "过账")
    ui.confirm("确认过账")
```

# 09　从普通循环读懂推导式

**先想一想**　sum(q for _, q in values) 里面的下划线是什么？为什么能求出 5？

先读 for 后面，从 values 依次取每个二元组。第一个位置放入 _，第二个放入 q。下划线在这里是普通变量名，约定表示后续不关心该值。左边的 q 决定每次交出去的内容。

带方括号的是列表推导式。花括号中只有值是集合推导式，键和值用冒号分开则是字典推导式。不先建完整列表，按需要逐个交付的写法叫生成器表达式。sum、any、all、next 都能接收它。

sorted 返回新列表，比较排序结果可忽略显示顺序、保留重复项。any 只要找到一项为真即可，all 要求全部为真。空集合时 any 为 False，all 为 True。next 找下一项，没有匹配时可以传默认值。map(str, ...) 逐个转换成文本。

**练习文件**　[lesson_09.py](lesson_09.py)

```python
values = [("调入", 12), ("调入", 8), ("消耗", -12), ("退回", -3)]
quantities = []
for kind, qty in values:
    quantities.append(qty)
print(quantities)
print([q for _, q in values])
print(sum(q for _, q in values))
print(sorted(q for _, q in values if q > 0))
print(len({kind for kind, _ in values}))
print({name: qty for name, qty in [("中心库", 83), ("骨科", 5)]})
print(any(q < 0 for q in quantities), all(q >= 0 for q in quantities))
print(next((q for q in quantities if q < 0), None))
print(",".join(map(str, quantities)))
```

**原始练习的参考输出**

```text
[12, 8, -12, -3]
[12, 8, -12, -3]
5
[8, 12]
3
{'中心库': 83, '骨科': 5}
True False
-12
12,8,-12,-3
```

**动手试试**　把数量 -3 改为 -2。列表、总和、第一笔负数和类型数量分别发生什么变化？

**对照答案**　列表末项变为 -2，总和从 5 变为 6，第一笔负数仍为 -12，类型仍为三种。不要用业务类型作唯一字典键存所有流水，两条调入会相互覆盖。

**回到项目**　[tests/test_04_stock.py](../tests/test_04_stock.py) 第 45-56 行

```python
@allure.title("TC22 骨科流水包含两次调入、一次消耗和一次退回，合计 5 件")
def test_movements(ui):
    ui.login("gk_user")
    expect(ui.rows).to_have_count(1)
    ui.row("骨科二级库", "QA-SYR-01").click()
    rows = ui.page.locator(".el-drawer:visible .el-table__body tbody tr")
    expect(rows).to_have_count(4)
    values = [(r.locator("td").nth(0).inner_text(), int(r.locator("td").nth(1).inner_text()))
              for r in rows.all()]
    assert sorted(values) == sorted([("ISSUE_IN", 12), ("ISSUE_IN", 8),
                                     ("CONSUMPTION", -12), ("RETURN_OUT", -3)])
    assert sum(q for _, q in values) == 5
```

# 10　类、对象与 self

**先想一想**　在 ui.login("admin") 里，Python 怎样知道应该操作哪一张网页？

类给对象规定了可以做的事。调用类名创建实例时，__init__ 保存初始状态。方法定义中的第一个参数 self 代表这次正在使用的对象，类似 Java 的 this。写 a.issue(2) 时 Python 会自动把 a 交给 self，因此你只传一个数量。

self.qty 是当前对象的一项属性，qty 是传入的局部参数。两个仓库可以使用同一套方法而保存不同数量。项目的 Hospital 保存 page 和 db。second_tab 会创建另一个 Hospital，共用同一数据库工具，操作另一个页面。

点号后接属性时读已有值，方法名后面的括号则让方法执行。a.issue 只是取得方法，a.issue(2) 才会调用。getattr(obj, "name", 默认值) 可按名字读取属性，没有时给默认值，截图钩子正用这种方式取当前页面。

**练习文件**　[lesson_10.py](lesson_10.py)

```python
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
```

**原始练习的参考输出**

```text
True
83 3
False
未设置单价
```

**动手试试**　在第一次调用 issue 前增加 other = dept，再打印 other.qty。两次调用后它会是多少？

**对照答案**　other 和 dept 指向同一个对象。先扣 2 成功，随后扣 6 被拒绝，所以最后通过 other 读到的也是 3。若希望数据独立，要另建 Warehouse 实例。

**回到项目**　[tests/ui.py](../tests/ui.py) 第 10-17 行

```python
class Hospital:
    def __init__(self, page, db):
        self.page = page
        self.db = db
        self.main = page.locator("main")
        self.rows = self.main.locator(".el-table__body:visible tbody tr")
        self.dialog = page.locator(".el-dialog:visible")
        self.box = page.locator(".el-message-box:visible")
```

# 11　星号、拆开参数与多条件筛选

**先想一想**　为什么 ui.row("骨科", "QA-SYR-01") 可以填两个参数，也可以只填一个？

定义函数时 *texts 把额外的位置参数收成一个元组。调用时 *words 把列表拆成独立的位置参数。**options 可在调用时把字典拆成按名字给的参数，在定义中则能收集额外的关键字参数。

列表内 [*targets, "-v"] 将已有项目逐项放进去。字典内 {**base, **extra} 合并两组键值，同名时保留后写的值。这是 main.py 组装参数和测试进程配置时的常用写法。

下面用 Python 字符串模拟网页筛选。每次 filter 都基于上次结果继续过滤，因此最终要同时满足各个条件。真实 ui.row 返回的是 Playwright 定位器，这里的简化函数返回列表。

**练习文件**　[lesson_11.py](lesson_11.py)

```python
def row(*texts):
    result = ["中心库 QA-SYR-01", "骨科 QA-SYR-01", "骨科 QA-OTHER"]
    for text in texts:
        result = [r for r in result if text in r]
    return result


words = ["骨科", "QA-SYR-01"]
print(row("骨科"))
print(row(*words))
print([*words, "已过账"])
options = {"sep": " / "}
print(*words, **options)
print({**{"qty": 5}, **{"qty": 3}})
```

**原始练习的参考输出**

```text
['骨科 QA-SYR-01', '骨科 QA-OTHER']
['骨科 QA-SYR-01']
['骨科', 'QA-SYR-01', '已过账']
骨科 / QA-SYR-01
{'qty': 3}
```

**动手试试**　把 print(row(*words)) 换成 print(row())。没有任何条件时会返回什么？

**对照答案**　会返回全部三条。texts 是空元组，for 一次也不会执行。若传 row(words)，收到的是一个列表参数，不能把它直接当文字来做字符串包含判断。

**回到项目**　[tests/ui.py](../tests/ui.py) 第 50-59 行

```python
    def row(self, *texts):
        result = self.rows
        for text in texts:
            result = result.filter(has_text=text)
        return result

    def click(self, label, area=None):
        with allure.step(f"点击「{label}」"):
            (area if area is not None else self.page).get_by_role(
                "button", name=label, exact=True).click()
```

# 12　lambda 与等待响应的条件

**先想一想**　为什么有时传函数名，有时传函数名后面还跟一对括号？

把函数名交给别人，表示让对方在合适的时候调用。直接写函数名加括号表示现在就执行，把结果传出去。lambda 参数: 表达式 会创建一个短函数，执行时自动返回表达式的结果。只需要一个简单判断时很方便。

TC46 里的 r 是 Playwright 交给判断函数的一个响应对象。它必须有匹配的地址和 keyword 参数。with 先准备监听，Enter 再触发查询，离开这段范围后再从 resp.value 取已经匹配的响应。

本节用内存中的地址字符串做演示，函数直接拿字符串判断。两条写法先分别展示，再根据筛选结果提取编码。lambda 只负责描述判断规则，真正监听网页的是 Playwright。

**练习文件**　[lesson_12.py](lesson_12.py)

```python
def matches(url):
    return "/api/items?" in url and "keyword=" in url


urls = ["/api/ping", "/api/items?status=ON", "/api/items?keyword=75%25"]
check = matches
print([check(url) for url in urls])
print(list(filter(lambda url: "/api/items?" in url and "keyword=" in url, urls)))
body = {"data": [{"itemCode": "ALC_01"}, {"itemCode": "ALC-02"}]}
codes = [item["itemCode"] for item in body["data"]]
print(codes, codes == ["ALC_01"])
```

**原始练习的参考输出**

```text
[False, False, True]
['/api/items?keyword=75%25']
['ALC_01', 'ALC-02'] False
```

**动手试试**　把 body 的第二项去掉再运行。为什么还要比较完整列表，不能只检查 "ALC_01" in codes？

**对照答案**　去掉第二项后列表相等为 True。两条都存在时 in 也为 True，会漏掉多查出一条的错误。

**回到项目**　[tests/test_09_catalog_edges.py](../tests/test_09_catalog_edges.py) 第 19-29 行

```python
    with allure.step(f"检索 {keyword}，核对页面返回的完整编码列表"):
        field = ui.page.get_by_placeholder("编码或名称")
        field.fill(keyword)
        with ui.page.expect_response(lambda r: "/api/items?" in r.url and "keyword=" in r.url) as resp:
            field.press("Enter")
        body = resp.value.json()
        assert body["code"] == 0
        codes = [item["itemCode"] for item in body["data"]]
        expect(ui.rows).to_have_count(len(codes))
        expect(ui.row(expected)).to_be_visible()
        allure.attach(", ".join(codes), "检索返回的耗材编码", allure.attachment_type.TEXT)
```

# 13　断言、异常与清理

**先想一想**　脚本打印了错误提示，pytest 就一定会把这个用例判为失败吗？

print 只负责显示。assert 条件, 提示 在条件为假时抛出 AssertionError。raise 则主动抛出指定异常。异常会沿函数调用向外传递，除非被捕获。项目的 require 用明确的 RuntimeError 阻止环境错误时继续操作。

try 中某行抛错后，会跳过余下语句并寻找匹配的 except。as exc 把异常对象取名为 exc。finally 用于离开这段代码时应当做的清理。pass 是空操作占位符，不代表通过测试。

本节故意捕获一次断言失败，让你读清信息。正式测试的关键断言要让 pytest 看到，随手写 except 然后 pass 会掩盖错误。项目只在截图失败时保存异常说明，业务判断仍由断言决定。

**练习文件**　[lesson_13.py](lesson_13.py)

```python
def check(actual, expected):
    if actual is None:
        raise ValueError("没有读取到数值")
    assert actual == expected, f"实际 {actual}，预期 {expected}"


for value in [3, 5, None]:
    try:
        check(value, 3)
        print("符合预期")
    except (AssertionError, ValueError) as exc:
        print(type(exc).__name__, str(exc))
    finally:
        print("收尾")
```

**原始练习的参考输出**

```text
符合预期
收尾
AssertionError 实际 5，预期 3
收尾
ValueError 没有读取到数值
收尾
```

**动手试试**　把输入列表改成 [3, 3]。收尾会打印几次？为什么？

**对照答案**　两次。每次都进入一个独立的 try 范围。想观察 PyCharm 的红字，可以在本练习末尾另起一行顶格写 check(5, 3)，看完再撤销。

**回到项目**　[tests/conftest.py](../tests/conftest.py) 第 25-34 行

```python
@pytest.hookimpl(hookwrapper=True, tryfirst=True)
def pytest_runtest_makereport(item, call):
    result = (yield).get_result()
    page = getattr(item, "evidence_page", None)
    if result.when == "call" and page and not page.is_closed():
        try:
            allure.attach(page.screenshot(animations="disabled", timeout=4000),
                          "失败现场" if result.failed else "页面结果", allure.attachment_type.PNG)
        except Exception as exc:
            allure.attach(str(exc), "截图异常", allure.attachment_type.TEXT)
```

# 14　模块、导入与程序入口

**先想一想**　为什么在 PyCharm 直接运行 main.py 和导入 main 可能产生不同效果？

一个 .py 文件常常就是一个模块。多个模块可以放进同一个包，项目的 tests 目录有 __init__.py。import 引入模块，as 给它取短名字，from X import Y 取其中某个名字。标准库随 Python 一起提供，pytest 和 Playwright 是安装到项目解释器的第三方包，tests.ui 是项目自己的模块。

Python 首次导入一个模块时会执行它顶层的代码，包括变量赋值和函数定义。函数体要等调用才执行。直接运行当前文件时 __name__ 为 "__main__"。把执行入口放在 if 判断里可以避免被导入时就自动跑测试。

sys.argv 是进程收到的命令行参数。PyCharm 顶部已把参数配好。main 里 argparse 把 test 和 --headed 解析成两个值。下面用列表模拟这些参数，不会启动真正的测试。sys.exit(main()) 会把 main 返回的数字交给 IDE 作为退出码。

**练习文件**　[lesson_14.py](lesson_14.py)

```python
import argparse
import platform as info
from pathlib import Path


def main():
    parser = argparse.ArgumentParser()
    parser.add_argument("action", nargs="?", default="test")
    parser.add_argument("--headed", action="store_true")
    args = parser.parse_args(["test", "--headed"])
    print(args.action, args.headed)
    print(Path(__file__).name)
    print(info.python_version())


if __name__ == "__main__":
    main()
```

**原始练习的参考输出**

```text
test True
lesson_14.py
3.13.17
```

**动手试试**　把 parse_args 里面的列表改成 []，再改成 ["before"]，前两个值分别是什么？

**对照答案**　空列表得到 test False，只传 before 得到 before False。项目 08 配置用 before 分支打开归档报告。Python 的实际版本以你所选解释器为准。

**回到项目**　[main.py](../main.py) 第 53-63 行

```python
def main() -> int:
    os.chdir(qa.HOME)
    parser = argparse.ArgumentParser()
    parser.add_argument("action", nargs="?", default="test",
                        choices=["test", "start", "stop", "status", "report", "env", "before", "after"])
    parser.add_argument("--headed", action="store_true")
    parser.add_argument("--no-open", action="store_true")
    args = parser.parse_args()
    print(f"Python 解释器  {sys.executable}", flush=True)
    if args.action in ("test", "env"):
        return run_tests(args.action == "env", args.headed, not args.no_open)
```

# 15　装饰器和 pytest 的参数化

**先想一想**　为什么函数定义上面有好几个 @？这些文字什么时候生效？

装饰器接收原来的函数，并返回供以后使用的对象。简化来看，@title("名字") 写在 check 定义上面，效果像是在定义后写 check = title("名字")(check)。下面的 title 先返回一个接收函数的内部函数，再给原函数加上一个标题属性。

在项目中 @allure.title 给报告提供标题，@pytest.fixture 注册准备函数，@pytest.mark.parametrize 记录多组数据。pytest 负责收集和调用测试。参数 case、user 等来自每行数据，ui 等由 fixture 供应。ids 让 PyCharm 能区分不同数据行。

先读下面的普通循环，理解同一段逻辑如何配不同输入。这里仍是普通 Python 进程，产生的是三行输出。最后的独立网页练习才会通过 pytest 真正生成三条结果。

**练习文件**　[lesson_15.py](lesson_15.py)

```python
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
```

**原始练习的参考输出**

```text
检查可发数量 0 False
检查可发数量 5 True
检查可发数量 6 False
```

**动手试试**　把判断的 <= 改成 <。哪一组会先报错？

**对照答案**　第一组 0 仍被拒绝，第二组 5 应当允许却得到 False，断言会中断普通循环。真正的 pytest 参数化能把不同数据组作为独立用例执行。

**回到项目**　[tests/test_01_login.py](../tests/test_01_login.py) 第 20-31 行

```python
@pytest.mark.parametrize("case,user,password,warning", [
    ("TC02 密码错误", "admin", "WrongDemo", "账号或口令错误"),
    ("TC03 账号为空", "", None, "账号或口令错误"),
    ("TC04 密码为空", "gk_user", "", "账号或口令错误"),
    ("TC05 账号已停用", "qa_disabled", None, "账号已停用"),
], ids=["TC02", "TC03", "TC04", "TC05"])
@allure.title("{case}，拒绝进入系统")
def test_denied(ui, case, user, password, warning):
    ui.sign_in(user, password)
    ui.message(warning)
    expect(ui.page).to_have_url(ui.db.url + "/#/login")
    expect(ui.page.get_by_role("menuitem")).to_have_count(0)
```

# 16　yield、生成器与 with 的生命周期

**先想一想**　为什么函数运行到 yield 后还能继续执行？清理到底在什么时候发生？

普通函数 return 交回结果就结束。含 yield 的函数调用后通常得到生成器。向它请求下一个值时才开始执行，走到 yield 暂停，下一次恢复时保留局部变量并接着往后走。下面先亲眼观察两次 next。

@contextmanager 让一个恰好 yield 一次的生成器可配合 with 使用。进入时准备，yield 出来的对象交给 as 后的名字，离开 with 时恢复。配合 finally，块内即使抛出异常也有机会收尾。

conftest.py 的 sandbox 是 session 范围，pytest 让它在一轮需要这个环境的测试之间共享。ui 没写 scope，默认每个用例准备一次。另一个 (yield).get_result() 位于 pytest 的钩子包装器，由插件机制把结果送回来，与这里给 fixture 使用者交付数据的用途有区别。

**练习文件**　[lesson_16.py](lesson_16.py)

```python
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
```

**原始练习的参考输出**

```text
准备
完成
进入，准备本地列表
使用数据 5
离开，执行清理逻辑
整个范围结束
```

**动手试试**　在 with 内的 print 下面再缩进相同的四个空格写 print("再核对一次")。它排在进入和离开的什么位置？

**对照答案**　它会出现在进入之后、离开之前。若改为顶格，就会在离开之后运行。这里演示顺序，没有建立真实测试库。

**回到项目**　[tests/conftest.py](../tests/conftest.py) 第 9-22 行

```python
@pytest.fixture(scope="session")
def sandbox():
    with isolated_app() as app:
        yield app


@pytest.fixture
def ui(sandbox, page, request):
    with allure.step("恢复独立测试库中的初始单据和库存"):
        sandbox.reset()
    page.set_default_timeout(6500)
    page.set_viewport_size({"width": 1480, "height": 900})
    request.node.evidence_page = page
    return Hospital(page, sandbox)
```

# 17　文件路径、编码与 JSON

**先想一想**　在 PyCharm 用不同配置启动，怎样总能找到同一个项目里的文件？

Path(__file__) 表示当前源文件所在的路径。resolve 得到完整路径，parent 取上一级目录。Path 对象之间的 / 用来拼路径。r 开头的原始字符串适合写 Windows 路径，避免把反斜杠和 n 当成换行。项目用 os.chdir 统一工作目录，用 is_file 判断目标文件是否存在，用 as_uri 得到浏览器能打开的本地文件地址。

read_text 读出字符串，write_text 写入文本并覆盖同名文件。with path.open(...) as f 能在离开作用域时关闭文件。模式 r 读、w 覆盖写、x 仅新建、a 追加、b 按二进制处理。encode 把文字变成字节，decode 反过来。utf-8-sig 读取时能处理开头的 BOM。

json.dumps 与 loads 处理字符串，少一个 s 的 dump 与 load 面向文件对象。实操只在系统的临时目录新建一个示例文件，离开后自动清理。不要把路径换成本机的配置或原报告。

**练习文件**　[lesson_17.py](lesson_17.py)

```python
import json
from pathlib import Path
from tempfile import TemporaryDirectory

print(Path(__file__).name)
with TemporaryDirectory() as folder:
    path = Path(folder) / "sample.json"
    data = {"科室": "骨科", "数量": 5}
    text = json.dumps(data, ensure_ascii=False)
    path.write_text(text, encoding="utf-8")
    print(path.is_file(), any(path.parent.glob("*.json")))
    print(json.loads(path.read_text(encoding="utf-8"))["数量"])
    print("骨科".encode("utf-8").decode("utf-8"))
print(path.exists())
```

**原始练习的参考输出**

```text
lesson_17.py
True True
5
骨科
False
```

**动手试试**　把数量改成 8，并观察最后一行为什么仍然是 False。

**对照答案**　文件内容能读回 8。离开临时目录的 with 后，临时文件已随目录被清理，path 仍然可以表示那个位置。

**回到项目**　[hospital_qa.py](../hospital_qa.py) 第 14-25 行

```python
HOME = Path(__file__).resolve().parent
RUN = HOME / ".hospital-run"
RUN.mkdir(exist_ok=True)
STATE = RUN / "instance.json"
SQL = HOME / "hospital/database"
JAR = HOME / "hospital/backend/target/hospital-supplies-1.0.0.jar"
JAVA = (Path(os.environ["JAVA_HOME"]) / "bin/java.exe" if os.getenv("JAVA_HOME")
        else Path(shutil.which("java.exe") or "java.exe")).resolve()
BASE = Path(os.getenv("MYSQL_HOME") or Path(os.environ["ProgramFiles"]) / "MySQL/MySQL Server 8.4").resolve()
BIN = BASE / "bin"
STORE = Path(os.environ["LOCALAPPDATA"]) / "HospitalSuppliesAutomationQA"
URL = "http://127.0.0.1:18081"
```

# 18　日期、批号与正则表达式

**先想一想**　今天有效与昨天过期差在哪里？脚本怎么限定临时库名的格式？

date.today() 取得本机今天的日期。timedelta(days=90) 是时间间隔。isoformat 生成日期文本，strftime("%Y-%m") 生成四位年份和两位月份。TC21 和 TC45 依赖日期，所以项目使用相对日期。教学示例固定起点，避免隔天对答案不一致。

正则表达式用来描述一类文本。uitest 是固定前缀，[0-9a-f] 表示一个数字或小写 a 到 f，{16} 表示刚好出现 16 次。re.fullmatch 要整个字符串都满足，成功返回匹配对象，失败返回 None。SQL 的 LIKE 与 Python 正则的符号有各自的含义。

项目 secrets.token_hex(8) 产生 8 个随机字节对应的 16 个十六进制字符。名称检查只是保护的一环，还有实例标识、目录和进程核对。下面用虚构的字符串观察格式，不连接任何数据库。

**练习文件**　[lesson_18.py](lesson_18.py)

```python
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
```

**原始练习的参考输出**

```text
2026-12
2027-01-01
2026-12-30
True
False
False
16
```

**动手试试**　把第一项的 a 换成大写 A，匹配还会成功吗？

**对照答案**　不会。这个字符范围只写了小写 a 到 f。项目还会单独验证实例身份，满足格式不能证明这是正确的数据库。

**回到项目**　[tests/sandbox.py](../tests/sandbox.py) 第 15-29 行

```python
    def __init__(self):
        self.name = "uitest" + secrets.token_hex(8)
        self.uid = qa.verify_db()
        self.url = ""
        self.reset_sql = ""

    def guard(self):
        if not re.fullmatch(r"uitest[0-9a-f]{16}", self.name) or qa.verify_db() != self.uid:
            raise RuntimeError("测试实例校验失败，停止操作")

    def script(self, path):
        sql = (qa.SQL / path).read_text(encoding="utf-8-sig")
        if "hospital_supplies" in sql:
            raise RuntimeError("脚本引用原库，拒绝执行")
        return sql.replace("hospital_qa", self.name).replace("'qa_web'", f"'{self.name}'")
```

# 19　看懂程序怎样启动别的程序

**先想一想**　为什么自动化里既有 Python 进程，又有 Java 和浏览器进程？

进程就是正在运行的一份程序。subprocess.run 通常等子程序结束才返回，适合生成报告。Popen 启动后可以继续做别的事，适合让 Java 提供网页的同时继续运行测试。poll 返回 None 表示仍在运行，返回整数表示已退出，wait 等待结束。

参数列表中的第一项是要运行的程序，其余是分开传递的参数。cwd 指工作目录，env 指传给子进程的环境，stdout 收集正常输出，stderr 收集错误输出，check=True 会让非零退出码引起异常。sys.executable 是当前 Python 解释器路径。

项目用 psutil 检查进程和监听端口，time.sleep 在多次启动探测之间短暂停顿，urllib 的 opener 访问本机网页确认测试标识。PID 是进程编号，端口是网络服务接收请求的位置。不要混淆服务可连接和页面已完成渲染。

下面只让同一个本地 Python 解释器计算 5 减 2，使用固定的演示参数。不会启动 Java，不读系统环境里的真实凭据，也不会停止现有进程。

**练习文件**　[lesson_19.py](lesson_19.py)

```python
import subprocess
import sys

base = {"LANG": "zh", "MODE": "demo"}
selected = {k: v for k, v in base.items() if k != "MODE"}
print({**selected, "MODE": "practice"})

args = [sys.executable, "-c", "print(5 - 2)"]
result = subprocess.run(args, capture_output=True, text=True, check=True)
print("退出码", result.returncode)
print("输出", result.stdout.strip())
```

**原始练习的参考输出**

```text
{'LANG': 'zh', 'MODE': 'practice'}
退出码 0
输出 3
```

**动手试试**　把固定表达式 5 - 2 改成 83 + 5。输出和退出码都会改变吗？

**对照答案**　输出变为 88。只要子程序正常结束，退出码仍为 0。父进程得到的是一段文本，不能直接当数字参与加法。

**回到项目**　[hospital_qa.py](../hospital_qa.py) 第 80-90 行

```python
def launch(args, logname, port, extra=None):
    with (RUN/logname).open("ab") as f:
        p = sp.Popen(args, cwd=RUN, env={**ENV, **(extra or {})}, stdin=sp.DEVNULL,
                     stdout=f, stderr=sp.STDOUT, creationflags=sp.CREATE_NO_WINDOW)
    for _ in range(100):
        require(p.poll() is None, f"启动失败，请查看 .hospital-run/{logname}")
        proc = owned(port)
        if proc:
            return
        time.sleep(.4)
    raise RuntimeError(f"启动超时，请查看 .hospital-run/{logname}")
```

# 20　从数据到断言，自己完成一次排错

**先想一想**　综合使用函数、条件、字典、循环、格式化和断言。先不运行，手算一下每组输入的正确结果。

本节用整数“分”计算练习金额，最后格式化成“元”。项目的业务计算由 Java 系统负责，测试脚本会核对网页与数据库。本练习把规则缩成一个内存函数，方便你单独学习 Python。练习结果不计入原来的 60 条。

第一组是 5 件中消耗 2 件，第二组尝试消耗 6 件，第三组是为学习增加的“刚好用完”。每轮重新调用函数，数据相互独立。元组中的预期是事先手算好的，不能直接复制函数算出的结果来当标准。

在 actual = 那一行左边打断点，右键选择调试。F7 进入函数，F8 一行一行走，F9 恢复到下次断点。在变量区观察 qty、expected、actual。停在一行时，该行一般还未执行。

**练习文件**　[lesson_20.py](lesson_20.py)

```python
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
```

**原始练习的参考输出**

```text
输入 2 实际 (True, 3, '5.00')
输入 6 实际 (False, 5, None)
输入 5 实际 (True, 0, '12.50')
三组规则核对完成
```

**动手试试**　只在这个练习文件中把 used > stock 换成 used >= stock。预测哪组失败，运行后看最后一行报错，再撤销这一处修改。

**对照答案**　第三组会失败。原因是恰好用完时也被挡住了。用 Ctrl + Z 恢复 > 再运行，三组都应通过。这里特意练习读错，不能登记成医院系统新发现的缺陷。

**回到项目**　[tests/test_07_consumption.py](../tests/test_07_consumption.py) 第 34-42 行

```python
@allure.title("TC37 确认消耗 2 件，扣减骨科库存并计费 5 元")
def test_post(ui):
    ui.login("gk_user", "消耗登记")
    post(ui)
    expect(ui.row(ORDER)).to_contain_text("已过账")
    expect(ui.row(ORDER)).to_contain_text("5.00")
    ui.check("SELECT unit_price_snapshot,line_amount FROM consumption_line WHERE consumption_id=2",
             "2.5000\t5.00")
    ui.stock(83, 3)
```

# 21　让 pytest 驱动浏览器做三次检索

**先想一想**　把前面学过的列表、函数、装饰器和断言放在一起。你能预测 75、75% 和 ALC_ 各返回几行吗？

在 PyCharm 选 12 离线网页练习。入口 run_lab.py 调用 pytest，只执行 mini_cases.py。它会在后台运行 Edge，你可以在运行窗口看到三次输入、实际和预期。下面是小网页的完整源文件，第一遍从 @pytest.fixture 开始读。HTML 三引号里的内容只负责提供练习网页。

page 参数来自 pytest-playwright。catalog 用 page.set_content 载入写在文件里的两行样例，禁用该网页的网络访问，再把页面对象交给测试。正式 TC10 的 catalog 返回 Hospital 对象，所以那里要写 catalog.page。这里直接返回 page，故能直接用 catalog.get_by_placeholder。

参数化按位置把每行数据分别交给 keyword 和 expected。pytest 会把三行参数各当作一次测试。在一个调用内，fill 填词，click 按查询。get_by_role 用角色和名称定位按钮。tbody tr:visible 表示可见的表格正文行，td:first-child 只选每行第一列。它们都是定位条件。

先用 expect 等到编码数量正确，随后 all_text_contents 一次读取文字列表。assert 立即比较列表的顺序、内容及数量。with allure.step 给操作命名，@allure.title 给用例命名。正式项目的 allure.attach 还可以记录证据。12 只向运行窗口输出练习结果，没有配置 Allure 结果目录。

这张小网页按普通文字检索，练的是 Python 和浏览器控制。它没有经过 Java 或 MySQL，无法重现旧版 SQL 故障。要看当时的失败编号，打开 08 的 TC46、TC47。

**练习文件**　[mini_cases.py](mini_cases.py)

```python
"""第 21 课。请从 PyCharm 配置 12 启动，学习 pytest 的参数化、页面操作和报告标记。"""
import allure
import pytest
from playwright.sync_api import expect


# 这是练习网页的 HTML。页面上的小段 JavaScript 按输入的文字显示匹配行。
# 不使用任何网站、医院服务、数据库或外部资源。
HTML = """
<label>耗材关键词 <input placeholder="编码或名称"></label>
<button>查询</button>
<table><tbody>
    <tr><td>ALC_01</td><td>75%乙醇消毒液</td></tr>
    <tr><td>ALC-02</td><td>75毫升消毒液</td></tr>
</tbody></table>
<script>
document.querySelector('button').onclick = () => {
    const word = document.querySelector('input').value;
    for (const row of document.querySelectorAll('tr')) {
        row.hidden = !row.textContent.includes(word);
    }
};
</script>
"""


@pytest.fixture
def catalog(page):
    # pytest-playwright 提供 page。每组参数都先得到内容相同的新页面。
    page.context.set_offline(True)
    page.set_content(HTML)
    return page


@pytest.mark.parametrize("keyword, expected", [
    ("75", ["ALC_01", "ALC-02"]),
    ("75%", ["ALC_01"]),
    ("ALC_", ["ALC_01"]),
], ids=["ordinary", "percent", "underscore"])
@allure.title("离线练习，检索 {keyword}")
def test_search(catalog, keyword, expected):
    with allure.step("先填写关键词，再点击查询"):
        catalog.get_by_placeholder("编码或名称").fill(keyword)
        catalog.get_by_role("button", name="查询").click()

    with allure.step("等待列表更新，比较所有可见行的编码"):
        codes = catalog.locator("tbody tr:visible td:first-child")
        expect(codes).to_have_count(len(expected))
        actual = codes.all_text_contents()
        print("输入", keyword, "预期", expected, "实际", actual)
        assert actual == expected, f"显示的编码不符，实际为 {actual}"
```

**原始练习的参考输出**

```text
75     →  ALC_01、ALC-02
75%    →  ALC_01
ALC_   →  ALC_01

完成后留意控制台最后的 3 passed。
```

**动手试试**　先找到“75” 对应的输入行，把预期列表的两个编码交换顺序。只改这一行，运行 12。哪一步会失败？请在试完后用 Ctrl + Z 恢复。

**对照答案**　行数仍是 2，expect 通过。列表顺序变了，assert 会失败。其余两组独立运行，通常看到 1 failed、2 passed。撤销后再运行，应恢复 3 passed。

**回到项目**　[tests/test_02_catalog.py](../tests/test_02_catalog.py) 第 55-61 行

```python
@allure.title("TC10 关键词查询只返回匹配的耗材")
def test_search(catalog):
    field = catalog.page.get_by_placeholder("编码或名称")
    field.fill("棉签")
    field.press("Enter")
    expect(catalog.rows).to_have_count(1)
    expect(catalog.rows).to_contain_text("HC-0002")
```
