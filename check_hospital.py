"""独立测试版首次启动验收。只登录、查询和退出，不修改业务单据。"""
import allure
import pytest
from playwright.sync_api import expect
import hospital_qa as qa


@pytest.fixture(scope="session", autouse=True)
def isolated_target():
    qa.load("start")
    qa.start()


def login(page, account):
    with allure.step("确认测试版标记并登录"):
        page.goto(qa.URL + "/#/login")
        expect(page.get_by_text("软件测试课设 · 独立测试库")).to_be_visible()
        page.locator('input[autocomplete="username"]').fill(account)
        page.locator('input[type="password"]').fill(qa.conf["demo"])
        page.get_by_role("button", name="登录").click()


@pytest.mark.parametrize("account,role,menu,expected,excluded", [
    ("admin", "ADMIN", "库存查询", "QA-EXPIRED", "QA-PENDING"),
    ("ck_admin", "CENTRAL", "中心库入库", "QA-RK-003", None),
    ("gk_user", "DEPT", "请领与发放", "QA-SQ-003", "QA-SQ-005"),
    ("xnk_user", "DEPT", "请领与发放", "QA-SQ-005", "QA-SQ-003"),
    ("finance", "FINANCE", "账期与结算", "30.00", None),
], ids=["admin-stock", "central-receipts", "orthopedics-requests", "cardiology-requests", "finance-periods"])
@allure.title("{account} 登录并查看{menu}")
def test_role(page, account, role, menu, expected, excluded):
    login(page, account)
    with allure.step("检查当前角色和独立会话"):
        expect(page.locator("header.el-header .user .el-tag")).to_have_text(role)
        assert "HOSPITAL_QA_SESSION" in {item["name"] for item in page.context.cookies()}
    with allure.step("核对可见数据"):
        page.get_by_role("menuitem", name=menu).click()
        table = page.locator("main .el-table__body").first
        expect(table).to_contain_text(expected)
        if excluded:
            expect(table).not_to_contain_text(excluded)
        if account == "admin":
            expect(table.locator("tr").filter(has_text="QA-EXPIRED")).to_contain_text("不可用")
        allure.attach(page.screenshot(full_page=True), menu, allure.attachment_type.PNG)
    with allure.step("退出当前测试会话"):
        page.get_by_role("button", name="退出").click()
        expect(page.get_by_text("软件测试课设 · 独立测试库")).to_be_visible()


@allure.title("已停用的测试用户无法登录")
def test_disabled(page):
    login(page, "qa_disabled")
    expect(page.get_by_text("账号已停用")).to_be_visible()
    expect(page).to_have_url(qa.URL + "/#/login")
    allure.attach(page.screenshot(), "停用提示", allure.attachment_type.PNG)
