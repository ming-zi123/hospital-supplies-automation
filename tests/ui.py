"""页面操作封装。业务动作走真实页面，数据库查询只用于校验结果。"""
import allure
import hospital_qa as qa
from playwright.sync_api import expect

ROLES = {"admin": "ADMIN", "ck_admin": "CENTRAL", "gk_user": "DEPT",
         "xnk_user": "DEPT", "finance": "FINANCE"}


class Hospital:
    def __init__(self, page, db):
        self.page = page
        self.db = db
        self.main = page.locator("main")
        self.rows = self.main.locator(".el-table__body:visible tbody tr")
        self.dialog = page.locator(".el-dialog:visible")
        self.box = page.locator(".el-message-box:visible")

    def sign_in(self, user, password=None):
        if password is None:
            password = qa.conf["demo"]
        with allure.step(f"在测试版登录页提交账号 {user or '（空）'}"):
            self.page.goto(self.db.url + "/#/login")
            expect(self.page.get_by_text("软件测试课设 · 独立测试库")).to_be_visible()
            self.page.locator('input[autocomplete="username"]').fill(user)
            self.page.locator('input[type="password"]').fill(password)
            self.click("登录")

    def login(self, user, menu="库存查询"):
        self.sign_in(user)
        expect(self.page.locator("header.el-header .user .el-tag")).to_have_text(ROLES[user])
        self.db.check_connection()
        self.menu(menu)

    @allure.step("打开菜单「{name}」")
    def menu(self, name):
        if name != "库存查询" or not self.page.url.endswith("/stock"):
            self.page.get_by_role("menuitem", name=name, exact=True).click()
        expect(self.page.locator("header.el-header .title")).to_have_text(name)
        self.rows.first.wait_for(state="visible")

    def second_tab(self):
        tab = self.page.context.new_page()
        tab.set_default_timeout(6500)
        tab.goto(self.page.url)
        other = Hospital(tab, self.db)
        other.rows.first.wait_for(state="visible")
        return other

    def row(self, *texts):
        result = self.rows
        for text in texts:
            result = result.filter(has_text=text)
        return result

    def click(self, label, area=None):
        with allure.step(f"点击「{label}」"):
            (area if area is not None else self.page).get_by_role(
                "button", name=label, exact=True).click()

    def action(self, text, label):
        with allure.step(f"操作单据或记录 {text}"):
            self.click(label, self.row(text))

    def confirm(self, label, reason=None):
        if reason:
            self.box.locator("input, textarea").first.fill(reason)
        self.click(label, self.box)

    @allure.step("核对提示「{text}」")
    def message(self, text):
        expect(self.page.locator(".el-message:visible").filter(has_text=text).last).to_be_visible()

    def choose(self, scope, text, number=0):
        with allure.step(f"下拉选择 {text}"):
            control = scope.locator(".el-select").nth(number)
            control.click()
            # Element Plus 的浮层挂在 body 上，按输入框关联的列表区分多行下拉框。
            combo = control.locator('[role="combobox"]')
            expect(combo).to_have_attribute("aria-expanded", "true")
            list_id = combo.get_attribute("aria-controls")
            options = self.page.locator(f'[id="{list_id}"] [role="option"]')
            options.filter(has_text=text).click()
            expect(combo).to_have_attribute("aria-expanded", "false")

    def number(self, value, index=0):
        with allure.step(f"输入数量 {value}"):
            field = self.dialog.locator(".el-input-number input").nth(index)
            field.fill(str(value))
            field.press("Tab")

    def check(self, sql, expected):
        with allure.step(f"核对数据库，预期值为 {expected}"):
            value = self.db.sql(sql)
            allure.attach(f"{sql}\n\n实际结果  {value}", "数据库核对", allure.attachment_type.TEXT)
            assert value == str(expected), f"{sql}，实际为 {value}，预期为 {expected}"

    def stock(self, central, dept):
        self.check("SELECT GROUP_CONCAT(on_hand_qty ORDER BY warehouse_id) "
                   "FROM stock_balance WHERE lot_id=1", f"{central},{dept}")
        self.check("SELECT GROUP_CONCAT(q ORDER BY warehouse_id) FROM "
                   "(SELECT warehouse_id,SUM(delta_qty) q FROM stock_movement "
                   "WHERE lot_id=1 GROUP BY warehouse_id) AS movements", f"{central},{dept}")
