"""只在新建的隔离 CI 模拟器上使用合成账本。"""
from pathlib import Path
import sqlite3
import subprocess
import time
import tempfile
from contextlib import closing
from saf_tools import (PACKAGE, FOLDERS, adb, shell, click, nodes, find,
                       open_settings, choose, backup, archives, require_emulator)

require_emulator()
old, new = PACKAGE, "com.silverledger.app"
assert all(not shell("pm","list","packages",p) for p in (old,new))
adb("root")
adb("wait-for-device")
assert shell("id","-u")=="0"
shell("wm","density","420")
shell("mkdir","-p",*FOLDERS.values())
Path("shots").mkdir()

def shot(name):
    Path("shots",name+".png").write_bytes(adb("exec-out","screencap","-p"))

def start(p):
    shell("am","start","-W","-n",p+"/com.personal.moneybook.MainActivity")
    time.sleep(3)

def stop(p):
    shell("am","force-stop",p)
    time.sleep(1)

def dbfile(p):
    return "/data/data/"+p+"/databases/moneybook.db"

def snapshot(p):
    stop(p)
    # 每次快照独立，避免旧 WAL 混入恢复后的数据库。
    with tempfile.TemporaryDirectory() as directory:
        adb("pull", dbfile(p).rsplit("/", 1)[0], directory)
        path = Path(directory, "databases/moneybook.db")
        assert path.is_file()
        with closing(sqlite3.connect(path)) as db:
            assert db.execute("pragma integrity_check").fetchall() == [("ok",)]
            assert not db.execute("pragma foreign_key_check").fetchall()
            return {t:db.execute("select * from "+t+" order by id").fetchall() for t in
                "ledgers accounts categories transactions import_batches transactions_origin accounts_origin categories_origin recurring preferences".split()}

def restore(letter):
    file=next(n for n in shell("ls","-1",FOLDERS[letter]).splitlines() if n.endswith(".zip"))
    assert file.startswith("随心记账" if letter=="A" else "白银账本")
    path="/sdcard/Download/SL"+letter+".zip"
    shell("cp","'"+FOLDERS[letter]+"/"+file+"'",path)
    shell("am","broadcast","-a","android.intent.action.MEDIA_SCANNER_SCAN_FILE","-d","file://"+path)
    start(new)
    click("我的")
    click("数据管理")
    click("完整数据恢复",True)
    click("选择备份文件",True)
    time.sleep(2)
    pat="SL"+letter+"(.*)"
    if find(nodes(),pat) is None:
        click("Show roots|显示根目录|Open navigation drawer|.*:id/home|Show navigation drawer|Navigate up")
        click("Downloads|下载|下载内容")
    click(pat)
    click("否")
    for _ in range(10):
        if find(nodes(),"(?s).*恢复完成.*"):
            break
    else:
        raise AssertionError("未确认恢复成功")
    shot("restore"+letter)
    click("确定")

try:
    adb("install","-t","old/app-debug.apk")
    start(old)
    stop(old)
    sql="""BEGIN;
    INSERT INTO accounts VALUES(501,1,'模拟现金','CNY',50000,0),(502,1,'模拟卡','CNY',1000,0);
    INSERT INTO categories VALUES(501,'模拟餐饮','expense',NULL,'category',-543210,10,1),(502,'模拟午餐','expense',501,'category',-123456,1,1),(503,'模拟收入','income',NULL,'category',-333333,11,1);
    INSERT INTO transactions VALUES(501,1,'income',12345,'CNY',502,503,20574,'模拟收入',123),(502,1,'expense',1000,'CNY',501,502,20575,'模拟午饭',43210);
    INSERT INTO import_batches VALUES(501,1700000000000,'模拟.csv','标准',1,1,1,1,0,0,0,0,0,0,0,0);
    INSERT INTO transactions_origin VALUES(501,501);
    INSERT INTO recurring VALUES(501,501,502,500,'模拟周期',25000,32100,'WEEKLY',0,0);
    COMMIT;"""
    subprocess.run(["adb","shell","run-as",old,"sqlite3","-bail",dbfile(old)],input=sql.encode(),check=True)
    open_settings()
    choose("A")
    backup()
    original=archives("A")
    before=snapshot(old)
    assert len(before["transactions"])==2 and len(original)==1
    adb("install","silver.apk")
    shell("input","keyevent","HOME")
    time.sleep(2)
    shell("input","swipe","550","2050","550","250","350")
    time.sleep(2)
    shot("launcher")
    shell("am","start","-n",new+"/com.personal.moneybook.MainActivity")
    for i in range(6):
        shot("launch"+str(i))
    time.sleep(3)
    shot("fresh")
    click("我的")
    assert find(nodes(),"(?s).*跟随系统.*")
    for mode in ("yes", "no"):
        shell("cmd","uimode","night",mode)
        time.sleep(3)
        assert find(nodes(),"(?s).*跟随系统.*")
        shot("system-"+mode)
    click("(?s)外观模式.*")
    click("白银龙娘")
    time.sleep(2)
    shot("dragon")
    click("(?s)外观模式.*")
    click("跟随系统")
    stop(new)
    restore("A")
    after=snapshot(new)
    print("恢复后差异表",[t for t in before if before[t]!=after[t]],flush=True)
    assert before==after
    assert shell("pm", "path", old) and shell("pm", "path", new)
    open_settings(new)
    assert find(nodes(),"(?s).*尚未选择目录.*") is not None
    choose("A")
    backup()
    assert original < archives("A")
    assert any(n.startswith("白银账本") for n in shell("ls","-1",FOLDERS["A"]).splitlines())
    choose("B")
    backup()
    saved=snapshot(new)
    restore("B")
    again=snapshot(new)
    assert saved == again
    assert all(after[t]==again[t] for t in after if t!="preferences")
    assert original <= archives("A") and snapshot(old) == before
    start(new)
    shot("restored")
    click("统计")
    time.sleep(2)
    shot("stats")
    print("原包共存、完整恢复及再备份检查通过")
finally:
    shot("last")
