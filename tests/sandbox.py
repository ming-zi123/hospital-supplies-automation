"""每次运行独享一个临时库及一个仅监听本机的 Spring Boot 进程。"""
import re
import secrets
import subprocess
import time
from contextlib import contextmanager
from urllib.request import build_opener, ProxyHandler

import psutil

import hospital_qa as qa


class Sandbox:
    def __init__(self):
        self.name = "uitest" + secrets.token_hex(8)
        self.uid = qa.verify_db()
        self.url = ""
        self.reset_sql = ""

    def guard(self):
        if not re.fullmatch(r"uitest[0-9a-f]{16}", self.name) or qa.verify_db() != self.uid:
            raise RuntimeError("测试实例校验失败，停止操作")

    def script(self, path):
        sql = (qa.SQL / path).read_text(encoding="utf-8-sig")
        if "hospital_supplies" in sql:
            raise RuntimeError("脚本引用原库，拒绝执行")
        return qa.render_sql(sql).replace("hospital_qa", self.name).replace("'qa_web'", f"'{self.name}'")

    def sql(self, statement):
        return qa.query(f"USE {self.name};\n{statement};").replace("\r", "")

    def prepare(self):
        qa.query(self.script("schema/02_objects.sql"))
        qa.query(self.script("schema/03_grants.sql"))
        tables = self.sql("SHOW FULL TABLES WHERE Table_type='BASE TABLE'")
        names = [line.split("\t")[0] for line in tables.splitlines() if line]
        if len(names) != 20 or not all(re.fullmatch("[a-z_]+", t) for t in names):
            raise RuntimeError("临时库表结构异常")
        # 只清理本次创建的随机库。禁止把重置脚本用于常驻演示库。
        clean = "\n".join(f"DELETE FROM {self.name}.`{t}`;" for t in names)
        seeds = "\n".join(self.script(p) for p in (
            "seed/01_seed.sql", "seed/02_demo_chain.sql", "seed/03_qa.sql"))
        self.reset_sql = f"SET FOREIGN_KEY_CHECKS=0;\n{clean}\nSET FOREIGN_KEY_CHECKS=1;\n{seeds}"

    def reset(self):
        self.guard()
        self.sql(self.reset_sql)

    def wait_for_app(self, proc):
        local = build_opener(ProxyHandler({}))
        server = psutil.Process(proc.pid)
        for _ in range(150):
            if proc.poll() is not None:
                break
            for conn in server.net_connections("tcp"):
                if conn.status != "LISTEN" or conn.laddr.ip != "127.0.0.1":
                    continue
                url = f"http://127.0.0.1:{conn.laddr.port}"
                try:
                    with local.open(url + "/", timeout=3) as response:
                        if "【测试版】" in response.read().decode():
                            self.url = url
                            return
                except OSError:
                    pass
            time.sleep(0.25)
        raise RuntimeError("临时服务未就绪，查看 .hospital-run/ui-tests.log")

    def check_connection(self):
        count = qa.query("SELECT COUNT(*) FROM information_schema.processlist "
                         f"WHERE user='{self.name}' AND db='{self.name}';")
        assert int(count) > 0, "未检测到临时服务的独立数据库连接"


@contextmanager
def isolated_app():
    qa.load("start")
    qa.start_db()
    box = Sandbox()
    box.guard()
    password = secrets.token_hex(24)
    qa.query(f"CREATE USER '{box.name}'@'localhost' IDENTIFIED BY '{password}';")
    created = False
    proc = None
    try:
        # 新用户初始无权限，随后仅授权本次随机库。
        qa.query(box.script("schema/01_schema.sql"))
        created = True
        box.prepare()
        jdbc = (f"jdbc:mysql://127.0.0.1:13316/{box.name}?useUnicode=true&"
                "characterEncoding=utf8&serverTimezone=Asia/Shanghai&sslMode=REQUIRED")
        args = [qa.JAVA, "-Xms64m", "-Xmx384m", "-Dfile.encoding=UTF-8", "-jar", qa.JAR,
                "--spring.config.location=classpath:/application.yml",
                "--server.port=0", "--server.address=127.0.0.1",
                "--spring.datasource.url=" + jdbc, "--spring.datasource.username=" + box.name]
        with (qa.RUN / "ui-tests.log").open("ab") as log:
            proc = subprocess.Popen(args, cwd=qa.RUN, stdin=subprocess.DEVNULL,
                                    stdout=log, stderr=subprocess.STDOUT,
                                    env={**qa.ENV, "HOSPITAL_QA_PASSWORD": password},
                                    creationflags=subprocess.CREATE_NO_WINDOW)
        box.wait_for_app(proc)
        yield box
    finally:
        if proc and proc.poll() is None:
            proc.terminate()
            proc.wait(timeout=20)
        box.guard()
        if created:
            qa.query(f"DROP DATABASE {box.name};")
        qa.query(f"DROP USER '{box.name}'@'localhost';")
