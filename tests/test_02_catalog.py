import allure
import pytest
from playwright.sync_api import expect

pytestmark = allure.feature("02 耗材管理")


@pytest.fixture
def catalog(ui):
    ui.login("admin", "耗材目录")
    return ui


def fill_item(ui, code):
    ui.click("新增耗材")
    ui.choose(ui.dialog, "医用耗材")
    for label, value in [("耗材编码", code), ("名称", "测试医用胶带"), ("发放单位", "卷")]:
        ui.dialog.locator(".el-form-item").filter(has_text=label).locator("input").fill(value)
    ui.click("保存耗材")


@allure.title("TC06 新增耗材，默认启用")
def test_create(catalog):
    fill_item(catalog, "UI-NEW")
    catalog.message("耗材已保存")
    expect(catalog.row("UI-NEW", "测试医用胶带").locator(".el-tag")).to_have_text("启用")
    catalog.check("SELECT unit FROM item WHERE item_code='UI-NEW'", "卷")


@allure.title("TC07 重复耗材编码不能覆盖原记录")
def test_duplicate(catalog):
    fill_item(catalog, "HC-0002")
    catalog.message("数据已存在")
    expect(catalog.dialog).to_be_visible()
    catalog.check("SELECT item_name FROM item WHERE item_code='HC-0002'", "医用棉签")


@allure.title("TC08 缺少必填项时不保存空白耗材")
def test_required(catalog):
    catalog.click("新增耗材")
    catalog.click("保存耗材")
    catalog.message("请填写分类、耗材编码、名称和单位")
    catalog.check("SELECT COUNT(*) FROM item", 6)


@allure.title("TC09 修改耗材名称并核对审计记录")
def test_edit(catalog):
    catalog.action("QA-0006", "编辑")
    catalog.dialog.locator(".el-form-item").filter(has_text="名称").locator("input").fill("医用导管新名称")
    catalog.click("保存耗材")
    expect(catalog.row("QA-0006")).to_contain_text("医用导管新名称")
    catalog.check("SELECT COUNT(*) FROM item_audit WHERE item_id=6", 1)


@allure.title("TC10 关键词查询只返回匹配的耗材")
def test_search(catalog):
    field = catalog.page.get_by_placeholder("编码或名称")
    field.fill("棉签")
    field.press("Enter")
    expect(catalog.rows).to_have_count(1)
    expect(catalog.rows).to_contain_text("HC-0002")


@allure.title("TC11 停用耗材后再启用，状态更新且保留库存")
def test_toggle(catalog):
    for action, status in [("停用", "DISABLED"), ("启用", "ENABLED")]:
        catalog.action("HC-0001", action)
        catalog.confirm("确认" + action)
        expect(catalog.row("HC-0001").locator(".el-tag")).to_have_text(action)
        catalog.check("SELECT status FROM item WHERE id=1", status)
    catalog.stock(83, 5)
