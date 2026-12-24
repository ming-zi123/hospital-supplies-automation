r"""第 17 课　文件路径、编码与 JSON

在 PyCharm 用不同配置启动，怎样总能找到同一个项目里的文件？
练习前先预测输出，再右键运行此文件。
回到项目　hospital_qa.py 第 14-25 行

动手试试
把数量改成 8，并观察最后一行为什么仍然是 False。
"""

import json
from pathlib import Path
from tempfile import TemporaryDirectory

print(Path(__file__).name)
with TemporaryDirectory() as folder:
    path = Path(folder) / "sample.json"
    data = {"科室": "骨科", "数量": 5}
    text = json.dumps(data, ensure_ascii=False)
    path.write_text(text, encoding="utf-8")
    print(path.is_file(), any(path.parent.glob("*.json")))
    print(json.loads(path.read_text(encoding="utf-8"))["数量"])
    print("骨科".encode("utf-8").decode("utf-8"))
print(path.exists())
