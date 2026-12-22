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


def open_settings():
    shell("am", "start", "-W", "-n", PACKAGE+"/.MainActivity")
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


assert os.environ.get("GITHUB_ACTIONS") == "true"
assert adb("get-serialno").startswith(b"emulator-")
assert shell("getprop", "ro.boot.qemu") == "1" or shell("getprop", "ro.kernel.qemu") == "1"
assert not shell("pm", "list", "packages", PACKAGE)
adb("install", "-t", "app/build/outputs/apk/debug/app-debug.apk")
shell("mkdir", "-p", FOLDERS["A"], FOLDERS["B"])
shell("wm", "density", "420")
try:
    shell("am", "start", "-W", "-n", PACKAGE+"/.MainActivity")
    click("我的")
    assert find(nodes(),"(?s).*跟随系统.*") is not None
    from PIL import Image, ImageStat
    for mode in ("yes","no"):
        shell("cmd","uimode","night",mode)
        time.sleep(3)
        assert find(nodes(),"(?s).*跟随系统.*") is not None
        picture = Image.open(io.BytesIO(adb("exec-out","screencap","-p"))).convert("L")
        assert (ImageStat.Stat(picture).mean[0] < 128) == (mode == "yes")
    shell("input","keyevent","HOME")
    time.sleep(2)
    shell("am","start","-W","-n",PACKAGE+"/.MainActivity")
    assert find(nodes(),"(?s).*跟随系统.*") is not None
    for rotation in ("1","0"):
        shell("wm","user-rotation","lock",rotation)
        time.sleep(3)
        picture = Image.open(io.BytesIO(adb("exec-out","screencap","-p")))
        assert (picture.width > picture.height) == (rotation == "1")
        assert find(nodes(),"(?s).*账户管理.*") is not None
        picture.save("rotation-"+rotation+".png")
    shell("wm","user-rotation","free")
    click("(?s)外观模式.*")
    click("深色")
    time.sleep(2)
    assert find(nodes(),"(?s).*深色.*") is not None
    shell("am","force-stop",PACKAGE)
    shell("am", "start", "-W", "-n", PACKAGE+"/.MainActivity")
    click("我的")
    time.sleep(2)
    items = nodes()
    assert find(items,"(?s).*深色.*") is not None, [n.get("text") for n in items]
    click("(?s)外观模式.*")
    click("跟随系统")
    click("数据管理")
    click("自动备份设置",True)
    choose("A")
    backup()
    original_a = archives("A")
    assert len(original_a) == 1
    click("从内部存储根目录重新选择")
    idle_picker()
    shell("input", "keyevent", "BACK")
    click("确定")
    assert any("MB14A" in n.get("text","") for n in nodes())
    print("根目录入口取消后仍使用 A", flush=True)
    choose("B")
    shell("cmd", "jobscheduler", "run", "-f", PACKAGE, "512")
    for _ in range(30):
        time.sleep(1)
        if shell("ls", "-1", FOLDERS["B"]).endswith(".zip"):
            break
    time.sleep(2)
    b = archives("B")
    assert len(b) == 1 and archives("A") == original_a
    print("根目录入口换至 B 后触发到期系统任务，实际写入 B", flush=True)
    backup()
    b = archives("B")
    assert len(b) == 2 and archives("A") == original_a
    print("立即备份也写入 B", flush=True)
    a = archives("A")
    shell("am", "force-stop", PACKAGE)
    open_settings()
    assert any("MB14B" in n.get("text","") for n in nodes())
    click("从内部存储根目录重新选择")
    for _ in range(6):
        items = nodes()
        if find(items, "确定") is not None:
            break
        assert find(items,"从内部存储根目录重新选择") is None
        shell("input", "keyevent", "BACK")
    click("确定")
    backup()
    assert len(archives("B")) == 3 and b < archives("B") and a == archives("A")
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
    assert len(archives("B")) == 4 and b < archives("B") and a == archives("A")
    assert "512" in shell("dumpsys","jobscheduler",PACKAGE)
    print("模拟器重启后持久授权有效，实际写入 B 并保留 A")

    click("返回")
    click("自动备份设置", True)
    click("从内部存储根目录重新选择")
    idle_picker()
    click("AAAMB14A", True)
    click("Use this folder|使用此文件夹|.*:id/action_menu_select|.*:id/button_select")
    click("Allow|允许|android:id/button1")
    click("确认使用")
    click("确定")
    click("保存设置", True)
    click("确定")
    before = archives("B")
    prior = archives("A")
    assert original_a <= prior, "换回目录前原有 A 文件已变化"
    print("换回后手动备份前 A 文件数",len(prior),flush=True)
    backup()
    after = archives("A")
    print("手动备份后 A、B 文件数",len(after),len(archives("B")),flush=True)
    assert prior < after, "未在 A 新增备份或原件发生变化"
    assert before == archives("B"), "B 文件发生变化"
    print("换回 A 成功，B 的四份文件摘要均未改变")
    first = archives("A")
    shell("touch", FOLDERS["A"]+"/keep.txt")
    for _ in range(5):
        time.sleep(1.2)
        backup()
    assert len(archives("A")) == 5 and not first.intersection(archives("A"))
    assert "keep.txt" in shell("ls","-1",FOLDERS["A"])
    assert before == archives("B")
    print("保留五份有效备份，其他目录和非备份文件未受影响")

    # 隔离目录改名使原 URI 失效，检查失败路径不会清理历史文件。
    preserved = archives("A")
    shell("mv", FOLDERS["A"], "/sdcard/isolatedMoved")
    click("立即备份", True)
    items = nodes()
    assert find(items,"(?s).*(无法读取|无法访问|失效|失败|不支持创建).*") is not None, [n.get("text") for n in items]
    click("确定")
    shell("mv", "/sdcard/isolatedMoved", FOLDERS["A"])
    assert preserved == archives("A") and before == archives("B")
    print("失效目录写入失败后所有历史摘要保持一致",flush=True)

    adb("install","-t","app/build/outputs/apk/androidTest/debug/app-debug-androidTest.apk")
    result = shell("am","instrument","-w","-e","upgradePhase","revokeTestDirectory","-e","class",
                   PACKAGE+".data.UpgradePersistenceTest",PACKAGE+".test/androidx.test.runner.AndroidJUnitRunner")
    assert "OK (1 test)" in result, result[-1200:]
    assert preserved == archives("A") and before == archives("B")
    print("依次撤销写入、读取授权，失败记录生效且历史摘要不变")
finally:
    # 从系统下载目录通过 DocumentsUI 选择合成 CSV，每行备注不同。
    path = "/sdcard/Download/MB30.csv"
    with open("MB30.csv","w",encoding="utf-8") as output:
        output.write("日期时间,一级分类,金额,备注\n")
        for index in range(100000):
            output.write(f"20261201,合成分类,-1.00,模拟{index}\n")
    adb("push","MB30.csv",path)
    shell("am","broadcast","-a","android.intent.action.MEDIA_SCANNER_SCAN_FILE","-d","file://"+path)
    shell("am","force-stop",PACKAGE)
    shell("am","start","-W","-n",PACKAGE+"/.MainActivity")
    time.sleep(3)
    click("我的")
    click("数据管理")
    click("CSV 账单导入",True)
    click("选择 CSV 文件",True)
    idle_picker()
    if find(nodes(),"(?s).*MB30.*") is None:
        click("Show roots|显示根目录|Open navigation drawer|.*:id/home|Show navigation drawer|Navigate up")
        click("Downloads|下载|下载内容")
    click("MB30[.]csv")
    for _ in range(8):
        items = nodes()
        if not any("documentsui" in n.get("package","").lower() for n in items):
            break
        file_node = find(items,"MB30[.]csv")
        if file_node is not None:
            tap(file_node)
    def import_action(label):
        for attempt in range(18):
            items = nodes()
            button = find(items,label)
            if button is not None:
                tap(button)
                return
            if attempt % 3 == 2:
                shell("input","swipe","500","1450","500","650","450")
        raise AssertionError((label,[n.get("text") for n in items][:60]))

    import_action("预览导入")
    import_action("确认导入")
    click("导入")
    for _ in range(20):
        if find(nodes(),"(?s).*导入成功.*") is not None:
            break
    else:
        raise AssertionError(("未检测到十万笔导入完成",[n.get("text") for n in nodes()][:40]))
    click("确定")
    time.sleep(2)
    assert find(nodes(),"(?s).*当前导入账单 100000 笔.*") is not None
    print("十万行系统选择器导入并核对笔数通过",flush=True)
