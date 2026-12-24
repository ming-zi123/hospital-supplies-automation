"""只检查本机工具，文件名不参与 pytest 默认的业务用例收集。"""

import platform

import allure
from playwright.sync_api import Page, expect


@allure.title("环境自检 · 离线表单提交")
def test_local_form(page: Page, browser_channel: str):
    allure.dynamic.parameter("Python", platform.python_version())
    allure.dynamic.parameter("浏览器", f"{browser_channel} {page.context.browser.version}")
    with allure.step("在独立浏览器中打开本地示例表单"):
        page.set_viewport_size({"width": 640, "height": 360})
        page.set_content("""
            <!doctype html><html lang="zh-CN"><meta charset="utf-8">
            <title>环境自检</title>
            <style>
              body { font: 18px 'Microsoft YaHei', sans-serif; margin: 48px;
                     color: #173650; background: #f3f7fb }
              h1 { font-size: 26px; margin-bottom: 28px }
              input,button { font: inherit; padding: 10px; border-radius: 6px;
                             border: 1px solid #adc1d4 }
              button { background: #1757af; color: white; padding-inline: 22px }
              output { display: block; color: #067253; margin-top: 24px }
            </style>
            <h1>自动化测试环境自检</h1>
            <form onsubmit="event.preventDefault(); this.result.value='已提交：'+this.topic.value">
              <label>主题 <input name="topic" required></label>
              <button>提交</button>
              <output name="result"></output>
            </form></html>
        """)
        expect(page).to_have_title("环境自检")
    with allure.step("输入中文并点击提交"):
        page.get_by_label("主题").fill("软件测试课设")
        page.get_by_role("button", name="提交").click()
    with allure.step("核对提交结果并保存页面截图"):
        allure.attach(page.screenshot(), "提交后页面", allure.attachment_type.PNG)
        expect(page.get_by_role("status")).to_have_text("已提交：软件测试课设")
