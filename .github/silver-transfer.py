"""仅供人工批准的正式任务使用。临时 HTTPS 地址只从受保护环境读取。"""
import hashlib
from http.client import HTTPSConnection
import os
from pathlib import Path
import re
import sys
from urllib.parse import urlsplit
import zipfile


def require(condition):
    if not condition:
        raise ValueError()


def transfer(variable, path, expected=None):
    url = urlsplit(os.environ[variable])
    host = os.environ["TRANSFER_HOST"]
    require(url.scheme == "https" and url.netloc == host and url.hostname == host
            and url.path.startswith("/") and not url.fragment and not url.username)
    client = HTTPSConnection(host, timeout=120)
    target = url.path + ("?" + url.query if url.query else "")
    try:
        if expected is None:
            client.request("PUT", target, path.read_bytes(), {"Content-Type": "application/octet-stream"})
            require(client.getresponse().status in (200, 201, 204))
        else:
            require(re.fullmatch("[0-9a-f]{64}", expected))
            client.request("GET", target)
            response = client.getresponse()
            require(response.status == 200)
            data = response.read(128 * 1024 * 1024)
            require(hashlib.sha256(data).hexdigest() == expected)
            path.parent.mkdir(parents=True, exist_ok=True)
            with path.open("xb") as output:
                output.write(data)
    finally:
        client.close()


def main(mode):
    require(os.environ.get("GITHUB_ACTIONS") == "true")
    if mode == "receive":
        transfer("TEST32_GET", Path("old/app-debug.apk"),
                 "2dd4affe8ff272b6b3b79d32881afae80f8835167cd05858ad141181b5b32de2")
        transfer("CANDIDATE_GET", Path("silver.apk"), os.environ["APK_SHA256"].lower())
        return
    bundle = Path(os.environ["RUNNER_TEMP"], mode+".zip")
    with zipfile.ZipFile(bundle, "x", zipfile.ZIP_DEFLATED) as z:
        z.writestr("commit", os.environ["GITHUB_SHA"])
        if mode == "prepare":
            for f in ("outputs/apk/release/app-release-unsigned.apk", "outputs/mapping/release/mapping.txt",
                      "reports/release-runtime.txt"):
                z.write(Path("app/build", f), Path(f).name)
        else:
            require(mode == "evidence")
            images = sorted(Path("shots").glob("*.png"))
            require(images and all(not f.is_symlink() for f in images))
            for f in images:
                z.write(f, f.name)
    transfer("BUNDLE_PUT" if mode == "prepare" else "EVIDENCE_PUT", bundle)
    print("私有归档 SHA-256", hashlib.sha256(bundle.read_bytes()).hexdigest())


if __name__ == "__main__":
    try:
        main(sys.argv[1])
    except Exception:
        sys.exit("私有交接失败。请检查受保护环境、临时权限、文件和摘要。")
