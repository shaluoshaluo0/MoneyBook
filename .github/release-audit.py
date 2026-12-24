"""在构建及签名后核对同一来源、资源、权限和许可。禁止输出 APK 内容。"""
import argparse
import hashlib
import os
from pathlib import Path
import re
import subprocess
import zipfile


def require(ok, message):
    if not ok:
        raise SystemExit(message)


def audit(apk, report):
    tools = Path(os.environ["ANDROID_HOME"]) / "build-tools/35.0.0"
    def dump(command):
        return subprocess.check_output([tools/"aapt2", "dump", command, apk], text=True)

    info = dump("badging")
    require("package: name='com.silverledger.app' versionCode='1' versionName='1.0.0'" in info
            and "application-label:'白银账本'" in info and re.search(r"^(?:minSdkVersion|sdkVersion):'26'", info, re.M)
            and "targetSdkVersion:'35'" in info and "application-debuggable" not in info
            and "application-testOnly" not in info, "正式版身份或调试配置错误")
    permissions = set(re.findall(r"^uses-permission[^:]*: name='([^']+)'", info, re.M))
    require(permissions == {"android.permission.RECEIVE_BOOT_COMPLETED",
                            "android.permission.POST_NOTIFICATIONS",
                            "com.silverledger.app.DYNAMIC_RECEIVER_NOT_EXPORTED_PERMISSION"},
            "正式权限清单发生变化，请人工复核")
    resources = dump("resources")
    with zipfile.ZipFile(apk) as z:
        require(z.testzip() is None and len(z.namelist()) == len(set(z.namelist())), "APK 条目损坏或重复")
        sha = os.environ["GITHUB_SHA"]
        require(re.fullmatch("[a-f0-9]{40}", sha) and sha.encode() in z.read("META-INF/version-control-info.textproto"),
                "APK 源提交不匹配")
        for name in ("silver_scale", "ic_silver_launcher_foreground"):
            match = re.search(r"drawable/" + name + r"\s+\(nodpi\) \(file\) (\S+)", resources)
            require(match, "正式包缺少独立图形资源 " + name)
            source = "main" if name == "silver_scale" else "release"
            original = Path("app/src", source, "res/drawable-nodpi", name+".png").read_bytes()
            image = z.read(match[1])
            require(image.startswith(b"\x89PNG") and image[16:24] == original[16:24], "图标或装饰尺寸不符")
        for f in ("LICENSE", "NOTICE", "ASSETS_LICENSE.md", "THIRD_PARTY_NOTICES.md", "docs/DEPENDENCY_LICENSES.md"):
            require(z.read("assets/licenses/"+Path(f).name) == Path(f).read_bytes(), "授权文本不一致 " + f)
        require(z.read("assets/Tabler-LICENSE.txt") == Path("app/src/main/assets/Tabler-LICENSE.txt").read_bytes(),
                "Tabler 许可不一致")
        runtime = z.read("assets/licenses/runtime.txt").decode().splitlines()
        require(runtime and all(re.fullmatch(r"[\w.-]+:[\w.-]+:[\w.+-]+", m) for m in runtime), "运行时坐标异常")
        if report:
            Path("app/build/reports/release-runtime.txt").write_text("\n".join(runtime)+"\n")
        upstream = z.read("assets/licenses/upstream.txt").decode()
        require(upstream.strip(), "缺少上游许可汇总")
        for name in ("androidx.txt", "kotlin-2.0.21.txt", "coroutines-1.9.0.txt"):
            original = Path("licenses", name).read_text().strip()
            require("END OF TERMS AND CONDITIONS" in original and name+"\n\n"+original in upstream,
                    "未完整打包上游原文 " + name)
        reviewed = {m+":"+v for m,v,license_name in re.findall(
            r"^\| \[([^\]]+)\]\([^)]+\) \| (\S+) \| ([^|]+) \|", Path("docs/DEPENDENCY_LICENSES.md").read_text(),
            re.M) if "Apache" in license_name and "BSD" not in license_name}
        pending = sorted(set(runtime) - reviewed)
        require(not pending, "需核实新增或变更的运行时许可：" + ", ".join(pending))
        require(not any(m.startswith(("androidx.test:", "junit:", "androidx.room:room-compiler:")) for m in runtime),
                "正式版混入测试或编译工具")
    print("已核对资源和许可，运行时坐标数", len(runtime), "APK SHA-256", hashlib.sha256(apk.read_bytes()).hexdigest())


if __name__ == "__main__":
    parser = argparse.ArgumentParser()
    parser.add_argument("apk", type=Path)
    parser.add_argument("--report", action="store_true")
    args = parser.parse_args()
    audit(args.apk, args.report)
