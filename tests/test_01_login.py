import allure
import pytest
from playwright.sync_api import expect

pytestmark = allure.feature("01 用户登录")


@allure.title("TC01 正确账号登录，退出后不能直接访问库存页")
def test_login_logout(ui):
    ui.login("admin")
    expect(ui.page.locator("header .name")).to_have_text("系统管理员")
    assert "HOSPITAL_QA_SESSION" in {c["name"] for c in ui.page.context.cookies()}
    ui.click("退出")
    expect(ui.page).to_have_url(ui.db.url + "/#/login")
    ui.page.goto(ui.db.url + "/#/stock")
    expect(ui.page.get_by_role("button", name="登录")).to_be_visible()
    expect(ui.page).to_have_url(ui.db.url + "/#/login")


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
