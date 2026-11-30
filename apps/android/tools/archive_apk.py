#!/usr/bin/env python3
"""把本地构建的 APK 归档到仓库根目录的 dist-local/，文件名带版本号、日期时间和 git 短 sha。

dist/ 只放 CI 构建的官方发布包；本地构建/测试产物一律进 dist-local/，避免混发。

版本号读自 apps/android/gradle/libs.versions.toml（appVersionName / appVersionCode）。
每个归档同时生成 .sha256 文件（与 `sha256sum -c` 兼容），并默认每个变体保留最近 10 个。

用法：
    python apps/android/tools/archive_apk.py
    python apps/android/tools/archive_apk.py --variant debug
    python apps/android/tools/archive_apk.py --variant release --keep 5
    python apps/android/tools/archive_apk.py --apk path/to/app.apk --label custom
"""

from __future__ import annotations

import argparse
import hashlib
import re
import shutil
import subprocess
import sys
from datetime import datetime
from pathlib import Path

REPO_ROOT = Path(__file__).resolve().parents[3]
ANDROID_ROOT = REPO_ROOT / "apps" / "android"
VERSIONS_TOML = ANDROID_ROOT / "gradle" / "libs.versions.toml"
DIST_DIR = REPO_ROOT / "dist-local"
APP_PREFIX = "ChatBot-for-DeepSeek"


def read_version() -> tuple[str, str]:
    text = VERSIONS_TOML.read_text(encoding="utf-8")

    def pick(key: str) -> str:
        match = re.search(rf'^{key}\s*=\s*"([^"]+)"', text, re.MULTILINE)
        if not match:
            sys.exit(f"error: {key} not found in {VERSIONS_TOML}")
        return match.group(1)

    return pick("appVersionName"), pick("appVersionCode")


def git_sha() -> str:
    try:
        sha = subprocess.run(
            ["git", "-C", str(REPO_ROOT), "rev-parse", "--short=8", "HEAD"],
            capture_output=True,
            text=True,
            check=True,
        ).stdout.strip()
        status = subprocess.run(
            ["git", "-C", str(REPO_ROOT), "status", "--porcelain"],
            capture_output=True,
            text=True,
            check=True,
        ).stdout.strip()
    except (subprocess.CalledProcessError, FileNotFoundError):
        return "nogit"
    if not sha:
        return "nogit"
    # 工作区有未提交改动时标记 -dirty，避免把归档误认成某个干净的提交
    return f"{sha}-dirty" if status else sha


def sha256_of(path: Path) -> str:
    digest = hashlib.sha256()
    with path.open("rb") as fh:
        for chunk in iter(lambda: fh.read(1024 * 1024), b""):
            digest.update(chunk)
    return digest.hexdigest()


def prune(dist: Path, label: str, keep: int) -> list[Path]:
    archives = sorted(
        dist.glob(f"{APP_PREFIX}-v*-{label}-*.apk"),
        key=lambda item: item.stat().st_mtime,
        reverse=True,
    )
    removed: list[Path] = []
    for old in archives[keep:]:
        old.unlink()
        Path(f"{old}.sha256").unlink(missing_ok=True)
        removed.append(old)
    return removed


def locate_apk(variant: str | None) -> tuple[Path, str]:
    variants = [variant] if variant else ["release", "debug"]
    for name in variants:
        candidate = ANDROID_ROOT / "app" / "build" / "outputs" / "apk" / name / f"app-{name}.apk"
        if candidate.exists():
            return candidate, name
    sys.exit(
        "error: no built APK found; run `./gradlew :app:assembleRelease` "
        "or `:app:assembleDebug` first, or pass --apk"
    )


def main() -> int:
    parser = argparse.ArgumentParser(
        description=__doc__,
        formatter_class=argparse.RawDescriptionHelpFormatter,
    )
    parser.add_argument("--variant", choices=("debug", "release"), help="要归档的构建变体；缺省时 release 优先")
    parser.add_argument("--apk", type=Path, help="直接指定 APK 路径（优先于 --variant）")
    parser.add_argument("--label", help="文件名中的标签；默认取变体名，--apk 时默认 custom")
    parser.add_argument("--keep", type=int, default=10, help="每个变体保留最近几个归档；0 表示不清理（默认 10）")
    parser.add_argument("--dist", type=Path, default=DIST_DIR, help="归档目录（默认仓库根 dist-local/；dist/ 只放 CI 官方包）")
    args = parser.parse_args()

    if args.apk:
        source = args.apk.resolve()
        label = args.label or "custom"
    else:
        source, label = locate_apk(args.variant)
        label = args.label or label

    if not source.exists():
        sys.exit(f"error: APK not found: {source}")

    version_name, version_code = read_version()
    args.dist.mkdir(parents=True, exist_ok=True)
    stamp = datetime.now().strftime("%Y%m%d-%H%M")
    filename = (
        f"{APP_PREFIX}-v{version_name}+{version_code}-{label}-{stamp}-{git_sha()}.apk"
    )
    destination = args.dist / filename
    shutil.copy2(source, destination)
    digest = sha256_of(destination)
    # 用 LF 写校验文件，保证 Windows 上生成的清单在 Linux/CI 端也能 `sha256sum -c`
    with open(f"{destination}.sha256", "w", encoding="utf-8", newline="\n") as manifest:
        manifest.write(f"{digest}  {filename}\n")

    size_mib = destination.stat().st_size / (1024 * 1024)
    print(f"archived {source}")
    print(f"      -> {destination} ({size_mib:.1f} MiB)")
    print(f"sha256   {digest}")

    if args.keep > 0:
        for old in prune(args.dist, label, args.keep):
            print(f"pruned   {old}")
    return 0


if __name__ == "__main__":
    raise SystemExit(main())
