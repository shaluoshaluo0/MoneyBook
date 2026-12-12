"""从已签 APK 提取公开的 v2/v3 签名块，或在 CI 中还原字节相同的 APK。"""
import hashlib
import json
import struct
import sys
from pathlib import Path

NAMES = ("previous", "current", "instrumentation")
RECEIPT = Path(".github/test-signatures.json")


def require(ok):
    if not ok:
        raise ValueError("构建输入、签名结构或摘要不匹配")


def digest(data):
    return hashlib.sha256(data).hexdigest()


def offsets(data):
    # 本项目构建的普通 ZIP，无注释、无 ZIP64。
    require(data[-22:-18] == b"PK\x05\x06" and data[-2:] == b"\0\0")
    central = struct.unpack_from("<I", data, len(data) - 6)[0]
    require(data[central:central + 4] == b"PK\x01\x02")
    start = central
    if data[central - 16:central] == b"APK Sig Block 42":
        size = struct.unpack_from("<Q", data, central - 24)[0]
        start = central - size - 8
        require(0 < start < central and struct.unpack_from("<Q", data, start)[0] == size)
    return start, central


def restore(raw, item):
    require(digest(raw) == item["input"])
    start, central = offsets(raw)
    block = bytes.fromhex(item["public_block_hex"])
    require(block.endswith(b"APK Sig Block 42") and len(block) <= 65536)
    # 去掉仪器测试输入的临时签名，保留 ZIP 条目，仅插入对齐填充与公开签名块。
    head = raw[:start] + bytes(-start % 4096) + block
    apk = head + raw[central:-6] + struct.pack("<I", len(head)) + raw[-2:]
    require(digest(apk) == item["signed"])
    return apk


def export(folder, run):
    commit = (folder / "commit").read_text().strip()
    receipt = {"run": int(run), "commit": commit, "code": int((folder / "code").read_text())}
    for name in NAMES:
        raw = (folder / (name + ".bin")).read_bytes()
        signed = (folder / (name + ".apk")).read_bytes()
        start, central = offsets(signed)
        item = dict(input=digest(raw), signed=digest(signed), public_block_hex=signed[start:central].hex())
        require(restore(raw, item) == signed)
        receipt[name] = item
        print(name, item["signed"])
    RECEIPT.write_text(json.dumps(receipt, indent=2) + "\n", encoding="utf-8")


def verify(folder):
    receipt = json.loads(RECEIPT.read_text(encoding="utf-8"))
    require((folder / "commit").read_text().strip() == receipt["commit"])
    require(int((folder / "code").read_text()) == receipt["code"])
    for name in NAMES:
        apk = restore((folder / (name + ".bin")).read_bytes(), receipt[name])
        (folder / (name + ".apk")).write_bytes(apk)
        print(name, digest(apk))


if __name__ == "__main__":
    if sys.argv[1] == "export":
        export(Path(sys.argv[2]), sys.argv[3])
    elif sys.argv[1] == "verify":
        verify(Path(sys.argv[2]))
    else:
        sys.exit("仅支持 export 和 verify")
