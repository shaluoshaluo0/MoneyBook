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
FOLDERS = {"A": "/sdcard/AAAMB14A", "B": "/sdcard/AAAMB14A/AAAMB14B"}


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


def open_settings():
    shell("am", "start", "-W", "-n", PACKAGE+"/.MainActivity")
    click("我的")
    click("数据管理")
    click("自动备份设置", True)


def idle_picker():
    time.sleep(5)
    assert any("documentsui" in n.get("package","").lower() for n in nodes()), "无操作等待后系统选择器已消失"
    print("系统选择器等待 5 秒未自行返回", flush=True)


def choose(letter):
    click("选择备份目录" if letter == "A" else "从内部存储根目录重新选择")
    idle_picker()
    if letter == "A" or find(nodes(), "AAAMB14B") is None:
        click("AAAMB14A", True)
    if letter == "B":
        click("AAAMB14B", True)
    click("Use this folder|使用此文件夹|.*:id/action_menu_select|.*:id/button_select")
    click("Allow|允许|android:id/button1")
    click("确认使用")
    click("确定")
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
    click("立即备份", True)
    click("确定")


assert os.environ.get("GITHUB_ACTIONS") == "true"
assert adb("get-serialno").startswith(b"emulator-")
assert shell("getprop", "ro.boot.qemu") == "1" or shell("getprop", "ro.kernel.qemu") == "1"
assert not shell("pm", "list", "packages", PACKAGE)
adb("install", "-t", "app/build/outputs/apk/debug/app-debug.apk")
shell("mkdir", "-p", FOLDERS["B"])
open_settings()
choose("A")
backup()
a = archives("A")
assert len(a) == 1 and not archives("B")
print("首次授权后实际写入 A", flush=True)
click("返回")
click("自动备份设置", True)
choose("B")
backup()
b = archives("B")
assert len(b) == 1 and a == archives("A")
print("重新授权后写入 B，A 文件摘要不变", flush=True)
shell("am", "force-stop", PACKAGE)
open_settings()
assert any("MB14B" in n.get("text","") for n in nodes())
click("更换备份目录")
for _ in range(6):
    items = nodes()
    if find(items, "确定") is not None:
        break
    assert find(items,"更换备份目录") is None
    shell("input", "keyevent", "BACK")
click("确定")
backup()
assert len(archives("B")) == 2 and b < archives("B") and a == archives("A")
print("进程重启及取消重选后仍写入 B，A 内容不变")

adb("reboot")
time.sleep(6)
adb("wait-for-device")
for _ in range(90):
    if shell("getprop", "sys.boot_completed") == "1":
        break
    time.sleep(2)
else:
    raise RuntimeError("模拟器重启超时")
time.sleep(8)
shell("wm", "dismiss-keyguard")
open_settings()
backup()
assert len(archives("B")) == 3 and b < archives("B") and a == archives("A")
print("模拟器重启后持久授权有效，实际写入 B 并保留 A")

click("返回")
click("目录选择对照测试", True)
for mode in ("A", "B"):
    click("方案 "+mode+" · .*", True)
    idle_picker()
    for _ in range(8):
        if any(PACKAGE == n.get("package") and "目录选择对照测试" == n.get("text") for n in nodes()):
            break
        shell("input", "keyevent", "BACK")
    items = nodes()
    assert any("方案 "+mode+" · RESULT_CANCELED (0)" in n.get("text","") for n in items)
    click("清空对照记录")
    print("独立方案 "+mode+" 等待及取消回调通过", flush=True)
click("返回数据管理")
click("自动备份设置", True)
backup()
assert len(archives("B")) == 4 and a == archives("A")
print("对照测试后仍写入 B")
