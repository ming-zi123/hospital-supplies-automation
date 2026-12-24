"""仅管理本目录的独立测试版。不会从系统的 MySQL 配置获取连接信息。"""
import json
import os
from pathlib import Path
import secrets
import shutil
import subprocess as sp
import sys
import time
from urllib.request import build_opener, ProxyHandler

import psutil

HOME = Path(__file__).resolve().parent
RUN = HOME / ".hospital-run"
RUN.mkdir(exist_ok=True)
STATE = RUN / "instance.json"
SQL = HOME / "hospital/database"
JAR = HOME / "hospital/backend/target/hospital-supplies-1.0.0.jar"
JAVA = (Path(os.environ["JAVA_HOME"]) / "bin/java.exe" if os.getenv("JAVA_HOME")
        else Path(shutil.which("java.exe") or "java.exe")).resolve()
BASE = Path(os.getenv("MYSQL_HOME") or Path(os.environ["ProgramFiles"]) / "MySQL/MySQL Server 8.4").resolve()
BIN = BASE / "bin"
STORE = Path(os.environ["LOCALAPPDATA"]) / "HospitalSuppliesAutomationQA"
URL = "http://127.0.0.1:18081"
ENV = {k:v for k,v in os.environ.items() if not k.upper().startswith(
    ("MYSQL", "SPRING_", "SERVER_", "DB_", "JAVA_TOOL_OPTIONS", "_JAVA_OPTIONS",
     "JDK_JAVA_OPTIONS", "HOSPITAL_", "MYBATIS_"))}
CLIENT = ["--no-defaults", "--no-login-paths", "--protocol=TCP", "-h127.0.0.1",
          "-P13316", "-uroot", "--connect-timeout=3", "--ssl-mode=REQUIRED",
          "--default-character-set=utf8mb4", "--batch", "--raw", "--skip-column-names"]


def require(ok, message):
    if not ok:
        raise RuntimeError(message)


def listener(port):
    hits = [c for c in psutil.net_connections("tcp") if c.status == "LISTEN" and c.laddr.port == port]
    if not hits:
        return None
    require(len(hits) == 1 and hits[0].laddr.ip == "127.0.0.1" and hits[0].pid,
            f"端口 {port} 存在其他监听，已停止操作")
    return psutil.Process(hits[0].pid)


def owned(port):
    p = listener(port)
    if p:
        exe, arg = ((BIN / "mysqld.exe", "--datadir=" + str(DATA)) if port == 13316
                    else (JAVA, str(JAR)))
        require(Path(p.exe()) == exe and arg in p.cmdline(), f"{port} 被其他应用占用")
    return p


def query(sql):
    result = sp.run([BIN / "mysql.exe", *CLIENT], input=(sql+"\n").encode(),
                    env={**ENV, "MYSQL_PWD": conf["root"]}, cwd=RUN,
                    stdout=sp.PIPE, stderr=sp.PIPE, timeout=45, creationflags=sp.CREATE_NO_WINDOW)
    if result.returncode:
        error = result.stderr.decode("utf8", "replace")
        for key in ("root", "web", "demo"):
            if conf.get(key):
                error = error.replace(conf[key], "***")
        raise RuntimeError(error[:700])
    return result.stdout.decode("utf8").strip()


def verify_db():
    require(owned(13316), "测试数据库未启动")
    uid = next(x.partition("=")[2].strip() for x in (DATA/"auto.cnf").read_text().splitlines()
               if x.startswith("server-uuid="))
    port, actual, folder = query("SELECT @@port,@@server_uuid,@@datadir;").split("\t")
    require(port == "13316" and uid == actual and Path(folder).samefile(DATA)
            and actual == conf.get("uuid", uid), "实例标识或目录不符，已拒绝操作")
    return uid


def launch(args, logname, port, extra=None):
    with (RUN/logname).open("ab") as f:
        p = sp.Popen(args, cwd=RUN, env={**ENV, **(extra or {})}, stdin=sp.DEVNULL,
                     stdout=f, stderr=sp.STDOUT, creationflags=sp.CREATE_NO_WINDOW)
    for _ in range(100):
        require(p.poll() is None, f"启动失败，请查看 .hospital-run/{logname}")
        proc = owned(port)
        if proc:
            return
        time.sleep(.4)
    raise RuntimeError(f"启动超时，请查看 .hospital-run/{logname}")


def render_sql(sql):
    """演示用户的密码仅在本机初始化时生成。"""
    import re
    require(re.fullmatch(r"[0-9a-f]{24}", conf.get("demo", "")), "本地演示账号配置不完整")
    return sql.replace("__QA_LOGIN_SECRET__", conf["demo"])


def start_db():
    if not owned(13316):
        args = [BIN / "mysqld.exe", "--no-defaults", "--basedir="+str(BASE),
                "--datadir="+str(DATA), "--bind-address=127.0.0.1", "--port=13316",
                "--mysqlx=OFF", "--skip-log-bin", "--secure-file-priv=NULL",
                "--local-infile=OFF", "--innodb-buffer-pool-size=64M", "--max-connections=35",
                "--character-set-server=utf8mb4", "--console"]
        if not DATA.exists():
            require("uuid" not in conf, "原测试数据目录丢失，停止启动")
            DATA.mkdir(parents=True)
            with (RUN/"mysql.log").open("ab") as f:
                sp.run([*args, "--initialize-insecure"], cwd=RUN, env=ENV, check=True,
                       stdout=f, stderr=sp.STDOUT, creationflags=sp.CREATE_NO_WINDOW)
        init = DATA.parent / (conf["id"] + ".sql")
        if "uuid" not in conf:
            init.write_text("ALTER USER 'root'@'localhost' IDENTIFIED BY '" + conf["root"] + "';\n",
                            encoding="ascii")
            args.append("--init-file="+str(init))
        launch(args, "mysql.log", 13316)
        uid = verify_db()
        if "uuid" not in conf:
            init.unlink()
            conf["uuid"] = uid
            STATE.write_text(json.dumps(conf))
    verify_db()
    if not conf.get("seeded"):
        require(not query("SHOW DATABASES LIKE 'hospital_qa';"), "已存在同名测试库，拒绝覆盖")
        query("CREATE USER 'qa_web'@'localhost' IDENTIFIED BY '"+conf["web"]+"';")
        for script in ["schema/01_schema.sql", "schema/02_objects.sql", "schema/03_grants.sql",
                       "seed/01_seed.sql", "seed/02_demo_chain.sql", "seed/03_qa.sql"]:
            print("导入", script, flush=True)
            query(render_sql((SQL / script).read_text(encoding="utf-8-sig")))
        conf["seeded"] = True
        STATE.write_text(json.dumps(conf))
    require(query("USE hospital_qa; SELECT COUNT(*) FROM app_user;") != "0", "测试账号缺失")


def check_web():
    require(owned(18081), "测试网页未启动")
    opener = build_opener(ProxyHandler({}))
    with opener.open(URL + "/api/ping", timeout=8) as r:
        require(json.load(r)["data"] == "pong", "接口未就绪")
    with opener.open(URL + "/", timeout=8) as r:
        require("【测试版】" in r.read().decode(), "网页标记不匹配")


def start():
    require(JAR.is_file() and JAVA.is_file(), "找不到测试版程序或 JDK 17")
    app = owned(18081)
    start_db()
    if not app:
        launch([JAVA, "-Xms64m", "-Xmx384m", "-Dfile.encoding=UTF-8", "-jar", str(JAR),
                "--spring.config.location=classpath:/application.yml"], "web.log", 18081,
               {"HOSPITAL_QA_PASSWORD": conf["web"]})
    check_web()
    print("医院耗材测试版已启动", URL, "独立数据库 hospital_qa / 13316")


def stop():
    db, app = owned(13316), owned(18081)
    if db:
        verify_db()
    if app:
        app.terminate()
        app.wait(15)
    if db:
        query("SHUTDOWN;")
        db.wait(30)
    print("测试版已停止，保留测试数据。")


def load(action):
    global DATA, conf
    if not STATE.exists():
        require(action == "start" and not listener(13316) and not listener(18081),
                "未初始化或端口已占用")
        with STATE.open("x") as f:
            json.dump({"id": secrets.token_hex(10), "web":secrets.token_hex(24),
                       "demo": secrets.token_hex(12), "root":secrets.token_hex(24)}, f)
    conf = json.loads(STATE.read_text())
    DATA = STORE / conf["id"]
    require(DATA.resolve().parent == STORE.resolve() and len(conf["id"]) == 20,
            "测试目录不匹配")


if __name__ == "__main__":
    action = sys.argv[1] if len(sys.argv) == 2 else "status"
    load(action)
    if action == "start":
        start()
    elif action == "stop":
        stop()
    elif action == "status":
        verify_db()
        check_web()
        print(URL, "OK")
        print(query("USE hospital_qa; SELECT @@port,DATABASE(),@@datadir; CALL sp_reconcile_month(NULL);"))
    else:
        raise SystemExit("start | stop | status")
