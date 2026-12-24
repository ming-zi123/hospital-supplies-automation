"""目录规则取自 CatalogMapper 的包含检索和已引用字段保护约定。"""
import allure
import pytest
from playwright.sync_api import expect

pytestmark = allure.feature("09 目录检索与历史档案保护")


@pytest.mark.parametrize("case,keyword,expected", [
    ("TC46 名称中的百分号按字面匹配", "75%", "ALC_01"),
    ("TC47 编码中的下划线按字面匹配", "ALC_", "ALC_01"),
], ids=["TC46", "TC47"])
@allure.title("{case}")
def test_literal_search(ui, case, keyword, expected):
    with allure.step("准备相似的两种耗材，只有第一种含检索符号"):
        ui.db.sql("INSERT INTO item(category_id,item_code,item_name,unit) VALUES "
                  "(1,'ALC_01','75%乙醇消毒液','瓶'),(1,'ALC-02','75毫升消毒液','瓶')")
    ui.login("admin", "耗材目录")
    with allure.step(f"检索 {keyword}，核对页面返回的完整编码列表"):
        field = ui.page.get_by_placeholder("编码或名称")
        field.fill(keyword)
        with ui.page.expect_response(lambda r: "/api/items?" in r.url and "keyword=" in r.url) as resp:
            field.press("Enter")
        body = resp.value.json()
        assert body["code"] == 0
        codes = [item["itemCode"] for item in body["data"]]
        expect(ui.rows).to_have_count(len(codes))
        expect(ui.row(expected)).to_be_visible()
        allure.attach(", ".join(codes), "检索返回的耗材编码", allure.attachment_type.TEXT)
        assert codes == [expected], f"关键词 {keyword} 应仅命中 {expected}，实际返回 {codes}"


@pytest.mark.parametrize("case,field,value", [
    ("TC48 已入库注射器的规格不能仅通过改大小写而改变", "规格", "5ML"),
    ("TC49 已入库注射器的编码不能改为其他编号", "耗材编码", "HC-9999"),
], ids=["TC48", "TC49"])
@allure.title("{case}")
def test_protected_item(ui, case, field, value):
    ui.login("admin", "耗材目录")
    ui.check("SELECT COUNT(*) FROM stock_lot WHERE item_id=1", 1)
    ui.action("HC-0001", "编辑")
    with allure.step(f"将已引用耗材的{field}改为 {value} 并保存"):
        ui.dialog.locator(".el-form-item").filter(has_text=field).locator("input").fill(value)
        with ui.page.expect_response(lambda r: r.url.endswith("/api/items/1") and r.request.method == "PUT") as resp:
            ui.click("保存耗材")
        result = resp.value.json()
        allure.attach(str(result), "修改请求的业务响应", allure.attachment_type.TEXT)
    ui.check("SELECT item_code,spec FROM item WHERE id=1", "HC-0001\t5ml")
    ui.message("不能修改编码、规格及单位")
    ui.check("SELECT COUNT(*) FROM item_audit WHERE item_id=1", 0)


@allure.title("TC50 分类名称只填空格不能创建分类")
def test_whitespace(ui):
    ui.login("admin", "耗材目录")
    ui.click("分类管理")
    ui.dialog.get_by_placeholder("分类编码").fill("QA-BLANK")
    ui.dialog.get_by_placeholder("分类名称").fill("   ")
    ui.click("新增分类", ui.dialog)
    ui.message("分类编码及名称必填")
    ui.check("SELECT COUNT(*) FROM item_category WHERE category_code='QA-BLANK'", 0)
