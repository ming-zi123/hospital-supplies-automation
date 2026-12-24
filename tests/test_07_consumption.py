import allure
import pytest
from playwright.sync_api import expect

pytestmark = allure.feature("07 科室消耗")
ORDER = "QA-XH-002"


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


@allure.title("TC36 骨科登记 3 件消耗，待确认时不扣库存")
def test_register(ui):
    ui.login("gk_user", "消耗登记")
    register(ui, 3)
    ui.check("SELECT quantity FROM consumption_line WHERE consumption_id>2 AND line_amount IS NULL", 3)
    ui.stock(83, 5)


@allure.title("TC37 确认消耗 2 件，扣减骨科库存并计费 5 元")
def test_post(ui):
    ui.login("gk_user", "消耗登记")
    post(ui)
    expect(ui.row(ORDER)).to_contain_text("已过账")
    expect(ui.row(ORDER)).to_contain_text("5.00")
    ui.check("SELECT unit_price_snapshot,line_amount FROM consumption_line WHERE consumption_id=2",
             "2.5000\t5.00")
    ui.stock(83, 3)


@allure.title("TC38 现存 5 件时过账 6 件失败，余额和流水不变")
def test_insufficient(ui):
    ui.login("gk_user", "消耗登记")
    number = register(ui, 6)
    post(ui, number)
    ui.message("库存不足")
    expect(ui.row(number)).to_contain_text("待确认")
    ui.check("SELECT status FROM consumption WHERE id>2", "PENDING")
    ui.stock(83, 5)


@allure.title("TC39 取消待确认消耗不影响库存")
def test_cancel(ui):
    ui.login("gk_user", "消耗登记")
    ui.action(ORDER, "取消消耗")
    ui.confirm("确认取消")
    expect(ui.row(ORDER)).to_contain_text("已取消")
    ui.check("SELECT status FROM consumption WHERE id=2", "CANCELLED")
    ui.stock(83, 5)


@allure.title("TC40 开放账期作废已过账消耗，库存恢复并记录原因")
def test_void(ui):
    ui.login("gk_user", "消耗登记")
    post(ui)
    expect(ui.row(ORDER)).to_contain_text("已过账")
    ui.stock(83, 3)
    ui.action(ORDER, "作废")
    ui.confirm("确认作废", "重复登记")
    expect(ui.row(ORDER)).to_contain_text("已作废")
    ui.check("SELECT void_reason FROM consumption WHERE id=2", "重复登记")
    ui.stock(83, 5)
