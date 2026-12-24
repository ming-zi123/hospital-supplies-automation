import allure
import pytest
from playwright.sync_api import expect

pytestmark = allure.feature("06 调拨与验收")
PENDING = "QA-DB-004"
REQUEST = "QA-SQ-004"


def check_processed(ui, number, status):
    # 页面默认只显示待处理单，处理成功后应从该列表消失。
    expect(ui.row(number)).to_have_count(0)
    ui.choose(ui.main, status)
    expect(ui.row(number)).to_contain_text(status)


def open_issue(ui):
    ui.action(REQUEST, "发放")
    expect(ui.dialog).to_contain_text("10 / 0 / 4 / 6")
    ui.choose(ui.dialog, "QA-SYR-01")
    ui.number(6)


def return_goods(ui):
    ui.login("gk_user", "请领与发放")
    ui.click("退回未用耗材")
    ui.number(2)
    ui.click("建退回单")
    ui.message("已提交，请中心库")
    return ui.db.sql("SELECT transfer_no FROM transfer WHERE transfer_type='RETURN' AND status='PENDING'")


@allure.title("TC29 待处理占用 4 件后仍可创建 6 件发放单，暂不扣库存")
def test_reserve(ui):
    ui.login("ck_admin", "请领与发放")
    open_issue(ui)
    ui.click("建发放单")
    ui.confirm("稍后在调拨与验收处理")
    ui.message("已保留为待处理")
    ui.check("SELECT SUM(quantity) FROM transfer_line WHERE request_line_id=4", 10)
    ui.stock(83, 5)


@allure.title("TC30 发放过账同时更新两库，全院数量不变")
def test_issue(ui):
    ui.login("ck_admin", "调拨与验收")
    ui.action(PENDING, "查看明细")
    ui.click("确认发放", ui.dialog)
    ui.confirm("确认过账")
    check_processed(ui, PENDING, "已过账")
    ui.stock(79, 9)
    ui.check("SELECT status FROM request_order WHERE id=4", "PARTIALLY_ISSUED")


@allure.title("TC31 取消待处理发放单，释放 4 件占用量")
def test_cancel_issue(ui):
    ui.login("ck_admin", "调拨与验收")
    ui.action(PENDING, "查看明细")
    ui.click("取消调拨", ui.dialog)
    ui.confirm("确认取消")
    check_processed(ui, PENDING, "已取消")
    ui.menu("请领与发放")
    ui.action(REQUEST, "发放")
    expect(ui.dialog).to_contain_text("10 / 0 / 0 / 10")
    ui.stock(83, 5)


@allure.title("TC32 两个页面争用剩余 6 件额度，后提交的超量发放被拒绝")
def test_over_issue(ui):
    ui.login("ck_admin", "请领与发放")
    other = ui.second_tab()
    open_issue(ui)
    open_issue(other)
    other.click("建发放单")
    other.confirm("稍后在调拨与验收处理")
    other.message("已保留为待处理")
    other.page.close()
    ui.click("建发放单")
    ui.message("发放量超过核准量")
    ui.check("SELECT SUM(quantity) FROM transfer_line WHERE request_line_id=4", 10)
    ui.stock(83, 5)


@allure.title("TC33 发放选择批次但数量为零，拒绝建单")
def test_zero(ui):
    ui.login("ck_admin", "请领与发放")
    ui.action(REQUEST, "发放")
    ui.choose(ui.dialog, "QA-SYR-01")
    ui.click("建发放单")
    ui.message("本次数量不能小于 1")
    ui.check("SELECT COUNT(*) FROM transfer", 4)


@allure.title("TC34 骨科退回 2 件，验收前不改变库存")
def test_return_pending(ui):
    number = return_goods(ui)
    assert number.startswith("DB")
    ui.menu("调拨与验收")
    expect(ui.row(number, "退回")).to_contain_text("待处理")
    ui.stock(83, 5)


@allure.title("TC35 中心库验收退回，骨科减 2 件、中心库增 2 件")
def test_return_accept(ui):
    number = return_goods(ui)
    assert number.startswith("DB")
    ui.click("退出")
    expect(ui.page.get_by_role("button", name="登录")).to_be_visible()
    ui.login("ck_admin", "调拨与验收")
    ui.action(number, "查看明细")
    ui.click("验收退回", ui.dialog)
    ui.confirm("确认过账")
    check_processed(ui, number, "已过账")
    ui.stock(85, 3)
