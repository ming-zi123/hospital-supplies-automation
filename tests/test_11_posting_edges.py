"""过期边界、同批次汇总和旧页面重复提交。"""
import allure
import pytest
from playwright.sync_api import expect

pytestmark = allure.feature("11 库存过账与重复提交")


@allure.title("TC57 建单后批次过期，发放过账必须拒绝且两库不变")
def test_expired_while_pending(ui):
    with allure.step("只在本轮临时库中模拟待处理单的批次在昨天到期"):
        ui.db.sql("UPDATE stock_lot SET expiry_date=CURRENT_DATE - INTERVAL 1 DAY WHERE id=1")
    ui.login("ck_admin", "调拨与验收")
    ui.action("QA-DB-004", "查看明细")
    ui.click("确认发放", ui.dialog)
    ui.confirm("确认过账")
    ui.message("批次已过期")
    ui.check("SELECT status FROM transfer WHERE id=4", "PENDING")
    ui.check("SELECT COUNT(*) FROM stock_movement WHERE transfer_line_id=4", 0)
    ui.stock(83, 5)


@allure.title("TC58 同批次两条原发放记录各退 3 件，合计超过现存 5 件")
def test_combined_return(ui):
    ui.login("gk_user", "请领与发放")
    ui.click("退回未用耗材")
    lines = ui.dialog.locator(".el-table__body tbody tr").filter(has_text="QA-SYR-01")
    expect(lines).to_have_count(2)
    for i in range(2):
        ui.number(3, i)
        expect(lines.nth(i).locator(".el-input-number input")).to_have_value("3")
    ui.click("建退回单")
    ui.message("退回量超过二级库该批次现存量")
    ui.check("SELECT COUNT(*) FROM transfer WHERE transfer_type='RETURN' AND status='PENDING'", 0)
    ui.stock(83, 5)


@allure.title("TC59 两页先后提交同一张入库单，只增加一次库存")
def test_repost_receipt(ui):
    ui.login("ck_admin", "中心库入库")
    first = ui.second_tab()
    for tab in (first, ui):
        tab.action("QA-RK-003", "确认过账")
        tab.confirm("确认过账")
        if tab is first:
            expect(tab.row("QA-RK-003")).to_contain_text("已过账")
            first.page.close()
    ui.message("不能重复过账")
    ui.check("SELECT on_hand_qty FROM stock_balance WHERE warehouse_id=1 AND lot_id=6", 60)
    ui.check("SELECT COUNT(*) FROM stock_movement WHERE receipt_lot_id=6", 1)


@allure.title("TC60 两页先后提交同一张消耗单，只扣一次库存并计费一次")
def test_repost_consumption(ui):
    ui.login("gk_user", "消耗登记")
    first = ui.second_tab()
    for tab in (first, ui):
        tab.action("QA-XH-002", "过账")
        tab.confirm("确认过账")
        if tab is first:
            expect(tab.row("QA-XH-002")).to_contain_text("已过账")
            first.page.close()
    ui.message("只有待确认的消耗单可以过账")
    ui.stock(83, 3)
    ui.check("SELECT COUNT(*) FROM stock_movement WHERE consumption_line_id=2", 1)
    ui.check("SELECT SUM(line_amount) FROM consumption_line WHERE consumption_id=2", "5.00")
