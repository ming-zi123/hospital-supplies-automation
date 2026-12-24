import allure
import pytest
from playwright.sync_api import expect

pytestmark = allure.feature("04 库存管理")


@allure.title("TC18 注射器分仓余额为中心库 83 件、骨科 5 件")
def test_balance(ui):
    ui.login("admin")
    for warehouse, qty in [("中心库", "83"), ("骨科二级库", "5")]:
        expect(ui.row(warehouse, "QA-SYR-01").locator("td").nth(6)).to_have_text(qty)
    ui.stock(83, 5)


@allure.title("TC19 按骨科仓库筛选，排除中心库")
def test_warehouse(ui):
    ui.login("admin")
    ui.choose(ui.main, "骨科二级库")
    expect(ui.rows).to_have_count(1)
    expect(ui.rows).to_contain_text("骨科二级库")
    expect(ui.rows).to_contain_text("QA-SYR-01")


@allure.title("TC20 按纱布品种筛选，三个批次均可查询")
def test_item(ui):
    ui.login("admin")
    ui.choose(ui.main, "QA-0004", 1)
    expect(ui.rows).to_have_count(3)
    for batch in ["QA-EXPIRED", "QA-TODAY", "QA-VALID"]:
        expect(ui.row(batch)).to_contain_text("医用纱布")


@allure.title("TC21 仅看可用批次时排除过期批次，保留当天到期批次")
def test_expiry(ui):
    ui.login("admin")
    expect(ui.row("QA-EXPIRED").locator(".el-tag")).to_have_text("不可用")
    ui.page.get_by_text("只看可用批次", exact=True).click()
    expect(ui.rows).to_have_count(5)
    expect(ui.row("QA-EXPIRED")).to_have_count(0)
    for batch in ["QA-TODAY", "QA-VALID"]:
        expect(ui.row(batch).locator(".el-tag")).to_have_text("可用")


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
