from datetime import date, timedelta

import allure
import pytest
from playwright.sync_api import expect

pytestmark = allure.feature("03 入库管理")


@pytest.fixture
def receipt(ui):
    ui.login("ck_admin", "中心库入库")
    return ui


def lot(ui, index=0, batch="UI-LOT", expiry=True):
    line = ui.dialog.locator(".el-table__body tbody tr").nth(index)
    ui.choose(line, "HC-0002")
    line.locator("td").nth(2).locator("input").fill(batch)
    if expiry:
        field = line.locator(".el-date-editor input")
        field.fill((date.today() + timedelta(days=90)).isoformat())
        field.press("Enter")
        field.press("Tab")


@allure.title("TC12 保存入库单，待确认批次不增加余额")
def test_create(receipt):
    ui = receipt
    ui.click("新建入库单")
    ui.page.get_by_placeholder("供货单号（可选）").fill("UI-SUP")
    lot(ui)
    ui.number(12)
    ui.click("保存", ui.dialog)
    expect(ui.row("UI-SUP")).to_contain_text("待确认")
    ui.check("SELECT received_qty,COUNT(b.lot_id) FROM stock_lot l LEFT JOIN stock_balance b "
             "ON b.lot_id=l.id WHERE manufacturer_lot_no='UI-LOT' GROUP BY received_qty", "12\t0")


@allure.title("TC13 入库过账使中心库手套增加 60 双，流水只记一次")
def test_post(receipt):
    receipt.action("QA-RK-003", "确认过账")
    receipt.confirm("确认过账")
    expect(receipt.row("QA-RK-003")).to_contain_text("已过账")
    receipt.check("SELECT on_hand_qty FROM stock_balance WHERE lot_id=6 AND warehouse_id=1", 60)
    receipt.check("SELECT COUNT(*), SUM(delta_qty) FROM stock_movement WHERE receipt_lot_id=6", "1\t60")


@allure.title("TC14 未填写厂家批号时拒绝保存")
def test_no_batch(receipt):
    receipt.click("新建入库单")
    lot(receipt, batch="", expiry=False)
    receipt.click("保存", receipt.dialog)
    receipt.message("请填写厂家批号")
    receipt.check("SELECT COUNT(*) FROM receipt", 3)


@allure.title("TC15 未选择有效期时拒绝保存")
def test_no_date(receipt):
    receipt.click("新建入库单")
    lot(receipt, expiry=False)
    receipt.click("保存", receipt.dialog)
    receipt.message("请选择有效期")
    receipt.check("SELECT COUNT(*) FROM stock_lot", 6)


@allure.title("TC16 相同耗材、批号、有效期的两行不能重复入库")
def test_duplicate(receipt):
    receipt.click("新建入库单")
    lot(receipt)
    receipt.click("加一行")
    lot(receipt, 1)
    receipt.click("保存", receipt.dialog)
    receipt.message("批次重复")
    receipt.check("SELECT COUNT(*) FROM receipt", 3)


@allure.title("TC17 负数入库量受控件最小值限制，保存为 1 件")
def test_minimum(receipt):
    receipt.click("新建入库单")
    lot(receipt)
    receipt.number(-3)
    expect(receipt.dialog.locator(".el-input-number input").first).to_have_value("1")
    receipt.click("保存", receipt.dialog)
    receipt.message("入库单已建")
    receipt.check("SELECT received_qty FROM stock_lot WHERE manufacturer_lot_no='UI-LOT'", 1)
