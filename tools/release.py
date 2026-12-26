"""MaskGO release steps. Run from the repository root with Python 3.10+."""
import base64
import gzip
import hashlib
import os
import re
import shutil
import subprocess
import sys
import tempfile
from pathlib import Path
from zipfile import ZipFile

APP = "com.eggfine.maskgo"
REPO = "EggFine/MaskGO"
CERT = "565bd2e45bd9191b659bb333f246320c79484ff62e00543863354491127a1230"
DIST = Path("dist")
OUTPUT = Path("app/build/outputs")


def run(*args, **options):
    return subprocess.check_output(args, encoding="utf-8", **options).strip()


def version():
    source = Path("app/build.gradle.kts").read_text(encoding="utf-8")
    name, = re.findall(r'^\s*versionName\s*=\s*"([^"]+)"\s*$', source, re.M)
    code, = re.findall(r'^\s*versionCode\s*=\s*([1-9]\d*)\s*$', source, re.M)
    match = re.fullmatch(r"(?:(Canary|Alpha|Beta|RC) )?(\d+\.\d+\.\d+)", name)
    if not match:
        raise SystemExit("Use a version such as Canary 0.1.0 or 1.0.0")
    channel, number = match.groups()
    tag = "v" + number + ("-" + channel.lower() if channel else "")
    return name, code, tag


def check():
    name, code, tag = version()
    if run("git", "ls-remote", "--tags", "origin", "refs/tags/" + tag):
        raise SystemExit(f"{tag} already exists. Increment versionName and versionCode.")
    print(f"{name} ({code}) -> {tag}")
    if "GITHUB_OUTPUT" in os.environ:
        with open(os.environ["GITHUB_OUTPUT"], "a", encoding="utf-8") as f:
            print("tag=" + tag, file=f)


def tool(name):
    suffix = {"apksigner": ".bat", "aapt2": ".exe"}[name] if os.name == "nt" else ""
    return str(Path(os.environ["ANDROID_HOME"]) / "build-tools/37.0.0" / (name + suffix))


def verify(apk):
    # Both the source release and the LSPosed mirror must have this signing identity.
    info = run(tool("apksigner"), "verify", "--print-certs", str(apk))
    signers = re.findall(r"^.*Signer.*certificate SHA-256 digest: ([a-fA-F0-9]+)", info, re.M)
    if not signers or {s.lower() for s in signers} != {CERT}:
        raise SystemExit("Unexpected release certificate")
    badging = run(tool("aapt2"), "dump", "badging", str(apk))
    package = re.search(r"^package: name='([^']+)' versionCode='(\d+)' versionName='([^']+)'", badging, re.M)
    if not package or package[1] != APP or "application-debuggable" in badging:
        raise SystemExit("Wrong application or debuggable APK")
    with ZipFile(apk) as z:
        def metadata(entry):
            return z.read("META-INF/xposed/" + entry).decode().strip()
        if (metadata("scope.list") != ""
                or metadata("java_init.list") != APP + ".hook.MaskModule"
                or not {"minApiVersion=102", "targetApiVersion=102", "staticScope=false"}
                <= set(metadata("module.prop").splitlines())):
            raise SystemExit("Invalid LSPosed metadata")
    return package[3], package[2]


def sha256(apk):
    return hashlib.sha256(apk.read_bytes()).hexdigest()


def sign():
    name, code, tag = version()
    # Windows text pipelines can add a UTF-8 BOM and a line ending to each secret.
    for field in ("KEYSTORE_BASE64", "KEYSTORE_PASSWORD", "KEY_PASSWORD", "KEY_ALIAS"):
        value = os.environ.get(field, "").removeprefix("\ufeff").rstrip("\r\n")
        if not value or "\n" in value or "\r" in value:
            raise SystemExit(f"Expected a single non-empty line in {field}")
        os.environ[field] = value
    unsigned = OUTPUT / "apk/release/app-release-unsigned.apk"
    apk = DIST / ("MaskGO-" + name.replace(" ", "-") + ".apk")
    DIST.mkdir(exist_ok=True)
    with tempfile.TemporaryDirectory() as directory:
        key = Path(directory) / "release.p12"
        key.write_bytes(base64.b64decode(os.environ.pop("KEYSTORE_BASE64"), validate=True))
        subprocess.run([
            tool("apksigner"), "sign", "--ks", str(key), "--ks-key-alias", os.environ["KEY_ALIAS"],
            "--ks-pass", "env:KEYSTORE_PASSWORD", "--key-pass", "env:KEY_PASSWORD",
            "--v3-signing-enabled", "true", "--v4-signing-enabled", "false",
            "--out", str(apk), str(unsigned),
        ], check=True)
    prepare()


def verify_mapping(apk, data):
    match = re.search(rb"^# pg_map_id: (\S+)", data, re.M)
    if not match:
        raise SystemExit("Missing R8 mapping ID")
    marker = b'"pg-map-id":"' + match[1] + b'"'
    with ZipFile(apk) as z:
        if not any(marker in z.read(entry) for entry in z.namelist() if entry.endswith(".dex")):
            raise SystemExit("Mapping does not belong to the release APK")


def prepare():
    name, code, tag = version()
    apk = DIST / ("MaskGO-" + name.replace(" ", "-") + ".apk")
    if verify(apk) != (name, code):
        raise SystemExit("Unexpected version in signed APK")
    expected = f"{sha256(apk)}  {apk.name}\n"
    checksum = apk.with_suffix(".apk.sha256")
    if checksum.exists() and checksum.read_text(encoding="ascii").split() != expected.split():
        raise SystemExit("Checksum mismatch")
    source = OUTPUT / "mapping/release/mapping.txt"
    verify_mapping(apk, source.read_bytes())
    checksum.write_bytes(expected.encode("ascii"))
    with source.open("rb") as src:
        with gzip.open(DIST / f"MaskGO-{tag}-mapping.txt.gz", "wb") as dest:
            shutil.copyfileobj(src, dest)
    print(f"Prepared {name}, SHA-256 {sha256(apk)}")


def publish():
    check()
    name, code, tag = version()
    apk = DIST / ("MaskGO-" + name.replace(" ", "-") + ".apk")
    checksum = apk.with_suffix(".apk.sha256")
    if verify(apk) != (name, code) or checksum.read_text().split() != [sha256(apk), apk.name]:
        raise SystemExit("Release verification failed")
    mapping = DIST / f"MaskGO-{tag}-mapping.txt.gz"
    with gzip.open(mapping, "rb") as src:
        verify_mapping(apk, src.read())
    sha = os.environ.get("GITHUB_SHA") or run("git", "rev-parse", "HEAD")
    remote = run("gh", "api", f"repos/{REPO}/commits/main", "--jq", ".sha")
    if sha != remote or sha != run("git", "rev-parse", "HEAD"):
        raise SystemExit("Publish only the checked-out tip of main")
    changes = os.environ.get("RELEASE_NOTES", "").strip()
    notes = Path(f"docs/releases/{tag}.md")
    if not changes and notes.is_file():
        changes = notes.read_text(encoding="utf-8").strip()
    if not changes:
        changes = run("gh", "api", f"repos/{REPO}/releases/generate-notes",
                      "-f", f"tag_name={tag}", "-f", f"target_commitish={sha}", "--jq", ".body")
    prev = run("gh", "api", f"repos/{REPO}/tags?per_page=1", "--jq", ".[0].name // empty")
    compare = f" / [完整变更](https://github.com/{REPO}/compare/{prev}...{tag})" if prev else ""
    url = f"https://github.com/{REPO}/releases/download/{tag}/{apk.name}"
    body = f"""{changes}

## 下载与校验

| 项目 | 值 |
| :--- | :--- |
| APK | `{apk.name}` |
| SHA-256 | `{sha256(apk)}` |
| 签名证书 SHA-256 | `{CERT}` |
| versionCode | `{code}` |

[下载签名 APK]({url}) / [SHA-256 校验文件]({url}.sha256) / [安装与使用](https://github.com/{REPO}/blob/{tag}/README.md) / [English](https://github.com/{REPO}/blob/{tag}/docs/i18n/README.en.md){compare}

日常安装只需下载 APK。映射文件供开发者分析此版本的崩溃堆栈。
"""
    changelog = DIST / "notes.md"
    changelog.write_text(body, encoding="utf-8")
    subprocess.run(["gh", "release", "create", tag, str(apk), str(checksum),
                    str(DIST / f"MaskGO-{tag}-mapping.txt.gz"), "--repo", REPO, "--target", sha,
                    "--title", name, "--notes-file", str(changelog),
                    "--prerelease" if "-" in tag else "--latest"], check=True)


if __name__ == "__main__":
    {"check": check, "sign": sign, "prepare": prepare, "publish": publish}[sys.argv[1]]()
