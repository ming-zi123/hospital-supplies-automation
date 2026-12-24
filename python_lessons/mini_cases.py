"""第 21 课。请从 PyCharm 配置 12 启动，学习 pytest 的参数化、页面操作和报告标记。"""
import allure
import pytest
from playwright.sync_api import expect


# 这是练习网页的 HTML。页面上的小段 JavaScript 按输入的文字显示匹配行。
# 不使用任何网站、医院服务、数据库或外部资源。
HTML = """
<label>耗材关键词 <input placeholder="编码或名称"></label>
<button>查询</button>
<table><tbody>
    <tr><td>ALC_01</td><td>75%乙醇消毒液</td></tr>
    <tr><td>ALC-02</td><td>75毫升消毒液</td></tr>
</tbody></table>
<script>
document.querySelector('button').onclick = () => {
    const word = document.querySelector('input').value;
    for (const row of document.querySelectorAll('tr')) {
        row.hidden = !row.textContent.includes(word);
    }
};
</script>
"""


@pytest.fixture
def catalog(page):
    # pytest-playwright 提供 page。每组参数都先得到内容相同的新页面。
    page.context.set_offline(True)
    page.set_content(HTML)
    return page


@pytest.mark.parametrize("keyword, expected", [
    ("75", ["ALC_01", "ALC-02"]),
    ("75%", ["ALC_01"]),
    ("ALC_", ["ALC_01"]),
], ids=["ordinary", "percent", "underscore"])
@allure.title("离线练习，检索 {keyword}")
def test_search(catalog, keyword, expected):
    with allure.step("先填写关键词，再点击查询"):
        catalog.get_by_placeholder("编码或名称").fill(keyword)
        catalog.get_by_role("button", name="查询").click()

    with allure.step("等待列表更新，比较所有可见行的编码"):
        codes = catalog.locator("tbody tr:visible td:first-child")
        expect(codes).to_have_count(len(expected))
        actual = codes.all_text_contents()
        print("输入", keyword, "预期", expected, "实际", actual)
        assert actual == expected, f"显示的编码不符，实际为 {actual}"
