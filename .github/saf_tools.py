"""仅在隔离的 Android CI 模拟器上检查 DocumentsUI 和实际 ZIP 落点。"""
import hashlib
import io
import os
import re
import subprocess
import time
import xml.etree.ElementTree as ET
import zipfile

PACKAGE = "com.personal.moneybook"
FOLDERS = {"A": "/sdcard/AAAMB14A", "B": "/sdcard/AAAMB14B"}


def adb(*args):
    return subprocess.check_output(["adb", *args], timeout=60)


def shell(*args):
    return adb("shell", *args).decode().strip()


def nodes():
    for _ in range(5):
        time.sleep(0.6)
        if "dumped" in shell("uiautomator", "dump", "/data/local/tmp/saf.xml").lower():
            return list(ET.fromstring(adb("exec-out", "cat", "/data/local/tmp/saf.xml")).iter("node"))
    raise RuntimeError("无法读取模拟器界面")


def find(items, pattern):
    return next((node for node in items if any(re.fullmatch(pattern, node.get(key, ""), re.I)
        for key in ("text", "content-desc", "resource-id")) and node.get("enabled") == "true"), None)


def tap(node):
    x1, y1, x2, y2 = map(int, re.findall(r"\d+", node.get("bounds")))
    shell("input", "tap", str((x1+x2)//2), str((y1+y2)//2))


def click(pattern, scroll=False):
    for i in range(5):
        items = nodes()
        node = find(items, pattern)
        if node is not None:
            tap(node)
            return
        if scroll and i == 1:
            shell("input", "swipe", "500", "1450", "500", "700", "400")
    raise AssertionError((pattern, [n.get("text") or n.get("content-desc") for n in items][:100]))


def open_settings(package=PACKAGE):
    shell("am", "start", "-W", "-n", package+"/com.personal.moneybook.MainActivity")
    time.sleep(3)
    for _ in range(6):
        items = nodes()
        if find(items,"自动备份设置") is not None or find(items,"CSV 账单导入") is not None:
            click("自动备份设置",True)
            return
        target = find(items,"数据管理")
        if target is None:
            target = find(items,"我的")
        if target is not None:
            tap(target)
        time.sleep(1)
    raise AssertionError("无法进入数据管理")


def idle_picker():
    time.sleep(5)
    assert any("documentsui" in n.get("package","").lower() for n in nodes()), "无操作等待后系统选择器已消失"
    print("系统选择器等待 5 秒未自行返回", flush=True)


def choose(letter):
    click("选择备份目录" if letter == "A" else "从内部存储根目录重新选择")
    idle_picker()
    click("AAAMB14" + letter, True)
    click("Use this folder|使用此文件夹|.*:id/action_menu_select|.*:id/button_select")
    click("Allow|允许|android:id/button1")
    click("确认使用")
    click("确定")
    if letter == "B":
        click("周期.*")
        click("每天")
    click("保存设置", True)
    click("确定")


def archives(letter):
    folder = FOLDERS[letter]
    result = set()
    for name in shell("ls", "-1", folder).splitlines():
        if name.endswith(".zip"):
            raw = adb("exec-out", "cat", folder+"/"+name)
            with zipfile.ZipFile(io.BytesIO(raw)) as z:
                assert z.testzip() is None and len(z.namelist()) == 2
            result.add(hashlib.sha256(raw).digest())
    return result


def backup():
    time.sleep(1)
    click("立即备份", True)
    items = nodes()
    assert find(items,"(?s).*完整数据备份成功.*") is not None, [n.get("text") for n in items]
    click("确定")


def require_emulator():
    if not __debug__ or os.environ.get("GITHUB_ACTIONS") != "true":
        raise RuntimeError("仅允许启用断言的隔离 CI")
    if not adb("get-serialno").startswith(b"emulator-") or not (
        shell("getprop", "ro.boot.qemu") == "1" or shell("getprop", "ro.kernel.qemu") == "1"
    ):
        raise RuntimeError("未检测到独立模拟器")
