from datetime import date

import allure
import pytest
from playwright.sync_api import expect

pytestmark = allure.feature("08 关账与结算")


def month():
    return date.today().strftime("%Y-%m")


def close(ui):
    ui.action(month(), "关闭账期")
    ui.confirm("确认关闭")


def prepare(ui):
    with allure.step("骨科先过账 2 件，再由财务进入当月账期"):
        ui.login("gk_user", "消耗登记")
        ui.action("QA-XH-002", "过账")
        ui.confirm("确认过账")
        expect(ui.row("QA-XH-002")).to_contain_text("已过账")
        ui.click("退出")
        expect(ui.page.get_by_role("button", name="登录")).to_be_visible()
        ui.login("finance", "账期与结算")


@allure.title("TC41 存在待确认消耗时，当月不能关账")
def test_blocked(ui):
    ui.login("finance", "账期与结算")
    close(ui)
    ui.message("当月仍有 1 张待确认的消耗单")
    expect(ui.row(month())).to_contain_text("开放")
    ui.check("SELECT status FROM settlement_period WHERE id=2", "OPEN")


@allure.title("TC42 消耗已处理，关账后允许结算且不自动生成凭证")
def test_close(ui):
    prepare(ui)
    close(ui)
    expect(ui.row(month())).to_contain_text("已关闭")
    expect(ui.row(month()).get_by_role("button", name="确认结算")).to_be_visible()
    ui.check("SELECT status FROM settlement_period WHERE id=2", "CLOSED")
    ui.check("SELECT COUNT(*) FROM settlement WHERE period_id=2", 0)


@allure.title("TC43 旧页面重复关账被拒绝")
def test_double_close(ui):
    prepare(ui)
    other = ui.second_tab()
    expect(ui.row(month())).to_contain_text("开放")
    close(other)
    expect(other.row(month())).to_contain_text("已关闭")
    other.page.close()
    close(ui)
    ui.message("账期已关闭，无需重复关闭")
    ui.check("SELECT status FROM settlement_period WHERE id=2", "CLOSED")


@allure.title("TC44 关账后作废当月消耗失败，保持原过账数量")
def test_frozen(ui):
    prepare(ui)
    close(ui)
    expect(ui.row(month())).to_contain_text("已关闭")
    ui.menu("消耗登记")
    ui.action("QA-XH-002", "作废")
    ui.confirm("确认作废", "核对关账冻结规则")
    ui.message("账期已关闭，消耗数据已冻结")
    ui.check("SELECT status FROM consumption WHERE id=2", "POSTED")
    ui.stock(83, 3)


@allure.title("TC45 关账后确认结算，5 元凭证可追溯到原消耗单")
def test_settle(ui):
    prepare(ui)
    close(ui)
    expect(ui.row(month())).to_contain_text("已关闭")
    ui.action(month(), "对账预览")
    preview = ui.page.locator(".el-drawer:visible")
    expect(preview).to_contain_text("QA-XH-002")
    expect(preview).to_contain_text("5.00")
    allure.attach(ui.page.screenshot(animations="disabled"), "结算前的原始消耗单", allure.attachment_type.PNG)
    ui.page.keyboard.press("Escape")
    expect(preview).to_have_count(0)
    ui.action(month(), "确认结算")
    expect(ui.box).to_contain_text("合计 5.00 元")
    ui.confirm("确认结算")
    expect(ui.row(month())).to_contain_text("5.00")
    ui.action(month(), "结算明细")
    drawer = ui.page.locator(".el-drawer:visible")
    expect(drawer).to_contain_text("QA-SYR-01")
    expect(drawer).to_contain_text("骨科")
    expect(drawer).to_contain_text("5.00")
    ui.check("SELECT s.total_amount,c.consumption_no FROM settlement s "
             "JOIN settlement_line sl ON sl.settlement_id=s.id "
             "JOIN consumption_line cl ON sl.consumption_line_id=cl.id "
             "JOIN consumption c ON c.id=cl.consumption_id "
             "WHERE s.period_id=2", "5.00\tQA-XH-002")
