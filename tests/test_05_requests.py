import allure
import pytest
from playwright.sync_api import expect

pytestmark = allure.feature("05 请领与审核")


@allure.title("TC23 骨科新建 8 件棉签请领草稿")
def test_create(ui):
    ui.login("gk_user", "请领与发放")
    ui.click("新建请领")
    ui.choose(ui.dialog, "HC-0002")
    ui.number(8)
    ui.click("保存草稿")
    ui.message("请领单已创建")
    ui.check("SELECT COUNT(*) FROM request_order r JOIN request_line l ON r.id=l.request_id "
             "WHERE r.department_id=1 AND r.status='DRAFT' AND l.item_id=2 AND l.requested_qty=8", 1)
    expect(ui.row("草稿")).to_have_count(2)


@allure.title("TC24 一张请领单内不可重复选择相同耗材")
def test_duplicate(ui):
    ui.login("gk_user", "请领与发放")
    ui.click("新建请领")
    ui.choose(ui.dialog, "HC-0002")
    ui.click("加一行")
    ui.choose(ui.dialog, "HC-0002", 1)
    ui.click("保存草稿")
    ui.message("耗材重复")
    ui.check("SELECT COUNT(*) FROM request_order", 5)


@allure.title("TC25 提交草稿后进入待审核状态，提交按钮消失")
def test_submit(ui):
    ui.login("gk_user", "请领与发放")
    ui.action("QA-SQ-002", "提交")
    row = ui.row("QA-SQ-002")
    expect(row).to_contain_text("待审核")
    expect(row.get_by_role("button", name="提交")).to_have_count(0)
    ui.check("SELECT status FROM request_order WHERE id=2", "PENDING_APPROVAL")


@pytest.mark.parametrize("case,qty,state", [
    ("TC26 申请 10 件核准 7 件，进入待发放", 7, "待发放"),
    ("TC27 核准量为零时整单驳回", 0, "已驳回"),
], ids=["TC26", "TC27"])
@allure.title("{case}")
def test_approve(ui, case, qty, state):
    ui.login("ck_admin", "请领与发放")
    ui.action("QA-SQ-003", "审核")
    ui.number(qty)
    ui.page.get_by_placeholder("审核意见").fill("按库存情况审核")
    ui.click("确认审核")
    expect(ui.row("QA-SQ-003")).to_contain_text(state)
    ui.check("SELECT approved_qty FROM request_line WHERE request_id=3", qty)
    ui.stock(83, 5)


@allure.title("TC28 骨科与心内科只能看到各自的请领单")
def test_department_scope(ui):
    for account, own, other in [("gk_user", "QA-SQ-003", "QA-SQ-005"),
                                ("xnk_user", "QA-SQ-005", "QA-SQ-003")]:
        ui.login(account, "请领与发放")
        expect(ui.row(own)).to_be_visible()
        expect(ui.row(other)).to_have_count(0)
        if account == "gk_user":
            ui.click("退出")
            expect(ui.page.get_by_role("button", name="登录")).to_be_visible()
