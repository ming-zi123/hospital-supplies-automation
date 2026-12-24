"""按次启动服务，按条重建样例，出错时也保留现场。"""
import allure
import pytest

from tests.sandbox import isolated_app
from tests.ui import Hospital


@pytest.fixture(scope="session")
def sandbox():
    with isolated_app() as app:
        yield app


@pytest.fixture
def ui(sandbox, page, request):
    with allure.step("恢复独立测试库中的初始单据和库存"):
        sandbox.reset()
    page.set_default_timeout(6500)
    page.set_viewport_size({"width": 1480, "height": 900})
    request.node.evidence_page = page
    return Hospital(page, sandbox)


@pytest.hookimpl(hookwrapper=True, tryfirst=True)
def pytest_runtest_makereport(item, call):
    result = (yield).get_result()
    page = getattr(item, "evidence_page", None)
    if result.when == "call" and page and not page.is_closed():
        try:
            allure.attach(page.screenshot(animations="disabled", timeout=4000),
                          "失败现场" if result.failed else "页面结果", allure.attachment_type.PNG)
        except Exception as exc:
            allure.attach(str(exc), "截图异常", allure.attachment_type.TEXT)
