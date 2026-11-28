#!/usr/bin/env python3
"""i18n 静态检查（CI 用）。

检查项：
1. 用户可见 Kotlin 字符串里的硬编码中文（允许 tr/trBlock/Regex 参数与白名单区段）；
2. tr("...") 的 key 是否能在 EN_CORE / EN_EXTRA 命中（显式 en= 的跳过）；
3. --dead 输出“词表里有、源码里找不到”的死词条候选（仅报告，不失败）。

用法：
    python3 tools/i18n_check.py [--dead]
"""
from __future__ import annotations

import argparse
import re
import sys
from pathlib import Path

ROOT = Path(__file__).resolve().parents[1]          # apps/android
SRC = ROOT / "app/src/main/java"
I18N = SRC / "io/github/citynanflower/deepseekchat/ui/i18n"
CJK = re.compile(r"[\u3400-\u9fff\uf900-\ufaff]")
STRING = re.compile(r'"((?:\\.|[^"\\\n])*)"')
RAW_STRING = re.compile(r'"""(.*?)"""', re.S)
TR_KEY = re.compile(r'\btr\s*\(\s*"((?:\\.|[^"\\])*)"')
TR_WITH_EN = re.compile(r'\btr\s*\(\s*"((?:\\.|[^"\\])*)"\s*,\s*en\s*=')
PUT_KEY = re.compile(r'\bput\s*\(\s*"((?:\\.|[^"\\])*)"\s*,')
ALLOW_CALL = re.compile(r"\b(?:tr|trBlock|Regex)\s*\(\s*$")
SKIP_FILES = {"Strings.kt", "StringsExtra.kt", "LocationData.kt", "Scenarios.kt"}


def mask_comments(text: str) -> str:
    """把注释替换为空格（保留换行与字符串），便于定位硬编码中文。"""
    out = list(text)
    i, n = 0, len(text)
    while i < n:
        if text.startswith("//", i):
            j = text.find("\n", i)
            j = n if j < 0 else j
            for k in range(i, j):
                out[k] = " "
            i = j
            continue
        if text.startswith("/*", i):
            j = text.find("*/", i + 2)
            j = n - 2 if j < 0 else j
            for k in range(i, j + 2):
                if out[k] != "\n":
                    out[k] = " "
            i = j + 2
            continue
        if text.startswith('"""', i):
            j = text.find('"""', i + 3)
            i = n if j < 0 else j + 3
            continue
        if text[i] == "'":
            # 字符字面量：跳过，避免把字面量里的双引号当成字符串起点
            i += 1
            while i < n:
                if text[i] == "\\":
                    i += 2
                    continue
                if text[i] == "'":
                    i += 1
                    break
                i += 1
            continue
        if text[i] == '"':
            i += 1
            while i < n:
                if text[i] == "\\":
                    i += 2
                    continue
                if text[i] == '"':
                    i += 1
                    break
                i += 1
            continue
        i += 1
    return "".join(out)


def line_of(text: str, pos: int) -> int:
    return text.count("\n", 0, pos) + 1


def enum_range(code: str) -> tuple[int, int]:
    """SettingsPage 枚举区段（枚举 key 允许中文）。"""
    m = re.search(r"enum\s+class\s+SettingsPage", code)
    if not m:
        return -1, -1
    start = m.start()
    brace = code.find("{", m.end())
    if brace < 0:
        return -1, -1
    depth = 0
    for i in range(brace, len(code)):
        if code[i] == "{":
            depth += 1
        elif code[i] == "}":
            depth -= 1
            if depth == 0:
                return start, i
    return start, len(code)


def load_keys() -> set[str]:
    keys: set[str] = set()
    for name in ("Strings.kt", "StringsExtra.kt"):
        path = I18N / name
        if not path.exists():
            continue
        text = path.read_text(encoding="utf-8-sig")
        keys.update(PUT_KEY.findall(text))
    return keys


def check_hardcoded(files: list[Path]) -> list[str]:
    problems: list[str] = []
    for path in files:
        if path.name in SKIP_FILES or I18N in path.parents:
            continue
        raw = path.read_text(encoding="utf-8-sig")
        code = mask_comments(raw)
        allow_start, allow_end = enum_range(code) if path.name == "SettingsScreen.kt" else (-1, -1)
        for m in STRING.finditer(code):
            value = m.group(1)
            if not CJK.search(value):
                continue
            if allow_start <= m.start() <= allow_end:
                continue
            before = code[max(0, m.start() - 40):m.start()]
            if ALLOW_CALL.search(before):
                continue
            problems.append(f"{path.relative_to(ROOT)}:{line_of(code, m.start())}: \"{value}\"")
        for m in RAW_STRING.finditer(code):
            value = m.group(1)
            if not CJK.search(value):
                continue
            if allow_start <= m.start() <= allow_end:
                continue
            before = code[max(0, m.start() - 60):m.start()]
            if ALLOW_CALL.search(before):
                continue
            # AGSL / shader 源码里的中文注释不是用户可见文案
            if re.search(r"(?:AGSL|SHADER)\s*=\s*$", before):
                continue
            problems.append(f"{path.relative_to(ROOT)}:{line_of(code, m.start())}: \"\"\"{value[:60]}…\"\"\"")
    return problems


def check_missing_keys(files: list[Path], keys: set[str]) -> list[str]:
    problems: list[str] = []
    for path in files:
        if I18N in path.parents:
            continue
        text = path.read_text(encoding="utf-8-sig")
        explicit_en = set(TR_WITH_EN.findall(text))
        for key in TR_KEY.findall(text):
            if key in explicit_en or key in keys:
                continue
            problems.append(f"{path.relative_to(ROOT)}: tr() 缺英文词条: \"{key}\"")
    return problems


def dead_keys(files: list[Path], keys: set[str]) -> list[str]:
    corpus = "\n".join(
        p.read_text(encoding="utf-8-sig") for p in files if I18N not in p.parents
    )
    return sorted(k for k in keys if f'"{k}"' not in corpus)


def main() -> int:
    ap = argparse.ArgumentParser()
    ap.add_argument("--dead", action="store_true", help="输出死词条候选（不失败）")
    args = ap.parse_args()

    files = sorted(SRC.rglob("*.kt"))
    keys = load_keys()
    hard = check_hardcoded(files)
    missing = check_missing_keys(files, keys)

    if hard:
        print(f"❌ 硬编码中文 {len(hard)} 处（用户可见文字必须 tr()）：")
        for item in hard:
            print("  " + item)
    else:
        print("✅ 无硬编码中文（白名单外）")

    if missing:
        print(f"❌ tr() 缺英文词条 {len(missing)} 处：")
        for item in missing:
            print("  " + item)
    else:
        print("✅ tr() 词条完整（静态可检查部分）")

    if args.dead:
        dead = dead_keys(files, keys)
        print(f"\nℹ️ 死词条候选 {len(dead)} 条（源码中找不到完全相同的字面量；可能是动态拼接，删除前人工确认）：")
        for key in dead[:200]:
            print("  " + key)
        if len(dead) > 200:
            print(f"  … 其余 {len(dead) - 200} 条省略")

    return 1 if (hard or missing) else 0


if __name__ == "__main__":
    sys.exit(main())
