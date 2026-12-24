"""PyCharm 配置 11 只打开项目内的 Python 补习讲义。"""
from pathlib import Path
import webbrowser


def main():
    guide = Path(__file__).resolve().parent.parent / "Python基础课.html"
    if not guide.is_file():
        raise FileNotFoundError(f"找不到讲义 {guide}")
    print("Python 基础课", guide)
    if not webbrowser.open(guide.as_uri()):
        print("请在浏览器中打开上面的文件。")


if __name__ == "__main__":
    main()
