# 医院耗材管理系统 · Web 自动化测试

用 Python、pytest 和 Playwright 驱动 Edge 操作医院耗材管理系统。Vue 页面和 Java 服务随仓库提供，MySQL 使用可重建的演示数据。关键业务同时检查页面、数据库余额和流水。适合在 Windows 上用 PyCharm 学习 Web 测试、复现业务场景和生成 Allure 中文报告。

| 模块 | 覆盖内容 |
| --- | --- |
| 登录与目录 | 正常登录、异常输入、目录增改、审计、特殊字符检索 |
| 入库与库存 | 批号长度、数量边界、单价精度、有效期、分仓库存与流水 |
| 请领与调拨 | 科室隔离、审批、发放占用、退回与验收 |
| 消耗与账期 | 消耗计费、冲回、关账冻结、结算追溯、旧页面重复提交 |

## 运行结果

历史记录中，60 条初测有 56 条通过、4 条失败。两条检索失败源于同一处查询逻辑，连同规格保护和单价精度问题共记录 3 项缺陷。修复后 60 条通过。通过率反映这些场景的检查结果，不代表代码覆盖率。

- [60 条用例清单](测试用例清单.md) · [缺陷复现与定位](缺陷分析与记录.md) · [修复差异](reports/修复差异.patch)
- [修复前结果清单](reports/before.json) · [修复后结果清单](reports/after.json)
- [Python 基础练习](python_lessons/Python基础课.md)含 20 个独立示例和 1 个离线网页练习。

仓库中的结果摘要只保留用例标题和结果。08 和 09 打开对应的本地 HTML 摘要。原始 Allure 附件、截图、日志和本机运行配置不随仓库发布。运行 01 即可在自己的电脑上生成完整的新报告。

## 在 PyCharm 运行

1. 在 Windows 上安装 Python 3.13、Microsoft Edge、JDK 17、Maven 3.9、Node.js 22.12+（含 npm）和 MySQL 8.4 的完整程序文件。设置 `JAVA_HOME` 为 JDK 目录，确保 PATH 中能找到 Maven、Node 和 npm。若 MySQL 不在默认安装位置，设置 `MYSQL_HOME` 指向包含 `bin` 的 MySQL 安装目录。无需创建业务库或启动原有 MySQL 服务。
2. 克隆本仓库，在 PyCharm 打开仓库根目录，创建项目虚拟环境 `.venv`，按 IDE 提示安装 [requirements.txt](requirements.txt) 中的依赖。共享配置使用 `.venv/Scripts/python.exe`。环境变量有变动时重启 IDE。
3. 运行 **00 构建测试应用**，安装项目内的 Allure 与前端依赖，随后将 Vue 静态资源打入 Spring Boot JAR。首次构建需要访问 npm 和 Maven 软件源。修改前端或 Java 代码后需重新构建，请先关闭正在运行的本项目服务。
4. 运行 **01 医院测试并生成报告**。程序准备测试实例，为本轮创建独立库和 Java 服务，逐条恢复样例，在后台运行 Edge，结束后自动打开报告。首次创建 MySQL 数据目录会多用一些时间。
5. 要看浏览器操作过程，选择 **06 显示浏览器运行测试**。两个配置共用最新报告目录，依次运行即可。运行结束后可以用 **03 停止医院测试版** 关闭本项目的服务。

只想先学习 Python，可以完成第 2 步后运行 **11 Python 零基础补习**。安装 Edge 后还可用 **12 离线网页练习** 运行三组检索。它们使用独立页面，不需要 MySQL 或 Java 服务，不计入正式的 60 条。

| 其他入口 | 用途 |
| --- | --- |
| 02 | 启动手动演示网页，浏览器访问 http://127.0.0.1:18081 |
| 04 | 查看常驻测试实例和演示网页状态 |
| 05 | 打开上一次 01 或 06 生成的本地完整报告 |
| 07 | 用离线表单自检 pytest、Edge 与 Allure |

如果 PyCharm 没有显示共享配置，可右键运行 `prepare.py` 构建，再运行 `main.py` 执行全套测试。Python 练习入口分别为 `python_lessons/open_course.py` 和 `python_lessons/run_lab.py`。

## 数据与隐私

- 仅供本机教学。默认使用回环地址，测试 MySQL 端口为 `13316`，手动演示库为 `hospital_qa`。自动化网页使用临时端口，测试库以 `uitest` 开头。每轮结束时清理其专用账号和临时库，手动演示数据保留。
- 数据目录位于当前用户的 `%LOCALAPPDATA%/HospitalSuppliesAutomationQA/` 下。进程、端口、实例标识和目录必须匹配。若端口已被占用，请先确认运行的是哪个项目，不要绕过实例校验。不要把种子脚本手动导入已有数据库。
- 首次启动在本机生成随机口令。自动化测试自动读取。手动演示时，登录账号可选 `admin`、`ck_admin`、`gk_user`、`xnk_user`、`finance`，网页演示口令取自本机 `.hospital-run/instance.json` 的 `demo` 字段。该文件还包含本机数据库凭据，请勿上传或分享。
- 仅使用合成样例，不使用真实患者或医院业务数据。应用沿用教学版认证逻辑，不适合作为公网服务或处理真实医疗业务。不要将临时数据目录、测试日志、截图、虚拟环境或新生成的报告提交到仓库。

## 代码入口

- [main.py](main.py) 选择运行任务并生成 Allure 报告。
- [tests/conftest.py](tests/conftest.py) 准备每条用例并记录现场，[tests/ui.py](tests/ui.py) 封装页面操作和数据库断言。
- [tests/sandbox.py](tests/sandbox.py) 管理单次运行的服务，[hospital_qa.py](hospital_qa.py) 管理隔离测试实例。
- [hospital](hospital) 包含前端、后端和数据库脚本。生成的静态资源和 JAR 均不纳入版本控制。
