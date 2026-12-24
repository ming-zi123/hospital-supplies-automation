"""按 stock_lot 的 VARCHAR(64)、DECIMAL(12,4)、有符号 INT 边界设计。"""
import allure
import pytest
from playwright.sync_api import expect

from tests.test_03_receipts import lot

pytestmark = allure.feature("10 入库字段边界")


def begin(ui, batch="QA-EDGE"):
    ui.login("ck_admin", "中心库入库")
    ui.click("新建入库单")
    lot(ui, batch=batch)


def not_created(ui):
    ui.check("SELECT COUNT(*) FROM receipt", 3)
    ui.check("SELECT COUNT(*) FROM stock_lot", 6)


@allure.title("TC51 厂家批号恰好 64 个字符时完整保存")
def test_batch_limit(ui):
    batch = "B" * 63 + "Z"
    begin(ui, batch)
    ui.click("保存", ui.dialog)
    ui.message("入库单已建")
    ui.check("SELECT manufacturer_lot_no FROM stock_lot WHERE id>6", batch)


@allure.title("TC52 厂家批号超过 64 个字符不允许截断建单")
def test_batch_overflow(ui):
    begin(ui, "B" * 64 + "Z")
    ui.click("保存", ui.dialog)
    expect(ui.page.locator(".el-message--error:visible,.el-message--warning:visible").last).to_be_visible()
    expect(ui.dialog).to_be_visible()
    not_created(ui)


@pytest.mark.parametrize("case,price", [
    ("TC53 合法的七位整数加四位小数单价应准确保存", "1048576.0002"),
    ("TC54 零单价赠品允许入库", "0.0000"),
], ids=["TC53", "TC54"])
@allure.title("{case}")
def test_price(ui, case, price):
    begin(ui)
    ui.number(1)
    with allure.step(f"填写约定单价 {price}，核对失焦值和实收单价"):
        field = ui.dialog.locator(".el-input-number input").nth(1)
        field.fill(price)
        field.press("Tab")
        expect(field).to_have_value(price)
        ui.click("保存", ui.dialog)
        notice = ui.page.locator(".el-message:visible").filter(has_not_text="欢迎").last
        expect(notice).to_be_visible()
        allure.attach(notice.inner_text(), "入库反馈", allure.attachment_type.TEXT)
        ui.check("SELECT agreed_unit_price FROM stock_lot WHERE manufacturer_lot_no='QA-EDGE'", price)
        expect(notice).to_contain_text("入库单已建")


@allure.title("TC55 小数入库量按整数步长调整，保存值与输入框最终显示一致")
def test_fraction(ui):
    begin(ui)
    ui.number("2.6")
    expect(ui.dialog.locator(".el-input-number input").first).to_have_value("3")
    ui.click("保存", ui.dialog)
    ui.message("入库单已建")
    ui.check("SELECT received_qty FROM stock_lot WHERE manufacturer_lot_no='QA-EDGE'", 3)


@allure.title("TC56 数量超过有符号 INT 上限时拒绝保存，不留下空单")
def test_quantity_overflow(ui):
    begin(ui)
    ui.number(2147483648)
    ui.click("保存", ui.dialog)
    ui.message("请求格式错误")
    expect(ui.dialog).to_be_visible()
    not_created(ui)
