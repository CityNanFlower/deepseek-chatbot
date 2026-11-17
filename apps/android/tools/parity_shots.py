#!/usr/bin/env python3
"""Capture App screenshots via adb and compose Web/App side-by-side parity pairs.

Web shots come from parity_web.mjs (headless Chrome at the emulator viewport).
Usage: ADB=<path-to-adb> python parity_shots.py [--skip-install]
Outputs: <repo>/tmp/parity/{app,web,pair}-welcome-{light,dark}.png
"""
import os
import shutil
import subprocess
import sys
import time
from pathlib import Path

from PIL import Image

ROOT = Path(__file__).resolve().parents[3]
OUT = ROOT / "tmp" / "parity"
ADB = os.environ.get("ADB") or shutil.which("adb")
if not ADB:
    sys.exit("adb not found: set ADB env var or put platform-tools on PATH")
PKG = "io.github.citynanflower.deepseekchat"
APK = ROOT / "apps/android/app/build/outputs/apk/debug/app-debug.apk"


def adb(*args):
    subprocess.run([ADB, *args], check=True, capture_output=True, text=True)


def shoot(name):
    adb("shell", "screencap", "-p", f"/sdcard/{name}.png")
    adb("pull", f"/sdcard/{name}.png", str(OUT / f"{name}.png"))


def main():
    OUT.mkdir(parents=True, exist_ok=True)
    if "--skip-install" not in sys.argv:
        adb("install", "-r", str(APK))
    adb("shell", "am", "force-stop", PKG)
    adb("shell", "am", "start", "-n", f"{PKG}/.MainActivity")
    time.sleep(6)
    adb("shell", "cmd", "uimode", "night", "no")
    time.sleep(2)
    shoot("app-welcome-light")
    adb("shell", "cmd", "uimode", "night", "yes")
    time.sleep(3)
    shoot("app-welcome-dark")
    adb("shell", "cmd", "uimode", "night", "no")
    for theme in ("light", "dark"):
        web = OUT / f"web-welcome-{theme}.png"
        app = OUT / f"app-welcome-{theme}.png"
        if not web.exists():
            print("missing web shot:", web)
            continue
        a = Image.open(web).convert("RGB")
        b = Image.open(app).convert("RGB")
        canvas = Image.new("RGB", (a.width + b.width + 24, max(a.height, b.height)), (24, 24, 24))
        canvas.paste(a, (0, 0))
        canvas.paste(b, (a.width + 24, 0))
        pair = OUT / f"pair-welcome-{theme}.png"
        canvas.save(pair)
        print("pair", pair)


if __name__ == "__main__":
    main()