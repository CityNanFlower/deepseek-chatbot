#!/usr/bin/env python3
"""Generate Kotlin design tokens from the Web CSS (single source of truth).

Sources: apps/web/src/app/{theme,global}.css plus curated component CSS.
Output:  apps/android/.../ui/DsTokens.kt  (do not edit by hand)
Run:     python apps/android/tools/gen_tokens.py
"""
import re
import sys
from pathlib import Path

ROOT = Path(__file__).resolve().parents[3]
WEB = ROOT / "apps" / "web" / "src"
OUT = (
    ROOT
    / "apps/android/app/src/main/java/io/github/citynanflower/deepseekchat/ui/DsTokens.kt"
)


def strip_comments(text):
    return re.sub(r"/\*.*?\*/", "", text, flags=re.S)


def resolve_sel(sel, parent):
    parts = []
    for p in sel.split(","):
        p = p.strip()
        if "&" in p:
            p = p.replace("&", parent)
        elif parent and not p.startswith(("@", ":global")):
            p = parent + " " + p
        parts.append(p)
    return ", ".join(parts)


def parse_rules(text):
    """Flatten CSS (nesting via &, @media) into (selector, media_tuple, decls)."""
    text = strip_comments(text)
    out = []
    stack = []
    cur_sel, cur_media, decls, is_rule = "", (), {}, False
    pending = ""
    i, n = 0, len(text)
    while i < n:
        c = text[i]
        if c == "{":
            sel = pending.strip()
            pending = ""
            if sel.startswith(("@media", "@supports")):
                stack.append((cur_sel, cur_media, decls, is_rule))
                cur_media = cur_media + (sel,)
            else:
                stack.append((cur_sel, cur_media, decls, is_rule))
                cur_sel, decls, is_rule = resolve_sel(sel, cur_sel), {}, True
            i += 1
        elif c == "}":
            if is_rule and decls:
                out.append((cur_sel, cur_media, decls))
            if stack:
                cur_sel, cur_media, decls, is_rule = stack.pop()
            pending = ""
            i += 1
        elif c == ";":
            d = pending.strip()
            pending = ""
            if is_rule and ":" in d:
                k, v = d.split(":", 1)
                decls[k.strip()] = v.strip()
            i += 1
        else:
            pending += c
            i += 1
    return out


def is_dark_sel(sel):
    return "data-ds-dark-theme" in sel or "body.dark" in sel


def is_mobile_media(media):
    return any(
        ("min-width: 768px" in m and "not all" in m) or "max-width: 439px" in m
        for m in media
    )


def find(rules, sel=None, dark=False, mobile=False, prop=None):
    for s, media, decls in rules:
        if is_dark_sel(s) != dark or is_mobile_media(media) != mobile:
            continue
        if sel is not None and not any(
            p.strip() == sel or p.strip().endswith(" " + sel) for p in s.split(",")
        ):
            continue
        if prop is not None and prop not in decls:
            continue
        return decls
    return {}


def split_top(value, sep=","):
    parts, depth, buf = [], 0, ""
    for ch in value:
        if ch == "(":
            depth += 1
        elif ch == ")":
            depth -= 1
        if ch == sep and depth == 0:
            parts.append(buf.strip())
            buf = ""
        else:
            buf += ch
    if buf.strip():
        parts.append(buf.strip())
    return parts


def parse_color(value, props):
    v = value.strip()
    m = re.fullmatch(r"var\((--[\w-]+)(?:\s*,\s*(.*))?\)", v, flags=re.S)
    if m:
        return parse_color(props.get(m.group(1), m.group(2) or "transparent"), props)
    m = re.fullmatch(r"rgba?\(([^)]*)\)", v)
    if m:
        nums = [x.strip() for x in m.group(1).split(",")]
        r, g, b = (int(round(float(nums[i]))) for i in range(3))
        a = float(nums[3]) if len(nums) > 3 else 1.0
        return (a, r, g, b)
    m = re.fullmatch(r"#([0-9a-fA-F]{6}|[0-9a-fA-F]{3})", v)
    if m:
        h = m.group(1)
        if len(h) == 3:
            h = "".join(ch * 2 for ch in h)
        return (1.0, int(h[0:2], 16), int(h[2:4], 16), int(h[4:6], 16))
    if v == "transparent":
        return (0.0, 0, 0, 0)
    if v in ("white", "#fff"):
        return (1.0, 255, 255, 255)
    raise ValueError(f"unparsed color: {value!r}")


def kt_color(c):
    a, r, g, b = c
    return f"Color(0x{round(a * 255):02X}{r:02X}{g:02X}{b:02X})"


def camel(name):
    parts = name.lstrip("-").split("-")
    return parts[0] + "".join(p.capitalize() for p in parts[1:])


def px(value):
    m = re.search(r"(-?[\d.]+)px", value)
    return float(m.group(1)) if m else None


def ms(value):
    v = value.strip()
    return float(v[:-2]) if v.endswith("ms") else float(v[:-1]) * 1000


def parse_shadow(value, props):
    if value.strip() == "none":
        return []
    layers = []
    for layer in split_top(value):
        inset = "inset" in layer.split()
        color = re.search(r"(rgba?\([^)]*\)|#[0-9a-fA-F]{3,6}|var\(--[\w-]+\))", layer)
        lengths_src = layer.replace(color.group(1), "") if color else layer
        lengths_src = lengths_src.replace("inset", "")
        nums = [
            float(t[:-2]) if t.endswith("px") else float(t)
            for t in lengths_src.split()
        ]
        dx, dy, blur, spread = (nums[i] if i < len(nums) else 0.0 for i in range(4))
        layers.append((inset, dx, dy, blur, spread, parse_color(color.group(1), props)))
    return layers


def kt_shadow(layers):
    if not layers:
        return "listOf<DsShadow>()"
    items = ", ".join(
        f"DsShadow({str(inset).lower()}, {dx}f, {dy}f, {blur}f, {spread}f, {kt_color(c)})"
        for inset, dx, dy, blur, spread, c in layers
    )
    return f"listOf({items})"


def parse_font(value):
    m = re.match(r"(?:(\d+)\s+)?([\d.]+)px/([\d.]+)px", value)
    weight = int(m.group(1)) if m.group(1) else 400
    return weight, float(m.group(2)), float(m.group(3))


def main():
    theme = parse_rules((WEB / "app" / "theme.css").read_text(encoding="utf-8"))
    glob = parse_rules((WEB / "app" / "global.css").read_text(encoding="utf-8"))
    light_props, dark_props = {}, {}
    for rules, target in ((theme, None), (glob, None)):
        for sel, media, decls in rules:
            for k, v in decls.items():
                if not k.startswith("--"):
                    continue
                if is_dark_sel(sel):
                    dark_props[k] = v
                else:
                    light_props[k] = v
    dark_props = {**light_props, **dark_props}

    files = {
        "composer": "components/chatInput/ChatInput.module.css",
        "whale": "components/brand/WhaleMark.module.css",
        "mode": "components/session/ModeCapsule.module.css",
        "session": "components/sider/SessionItem.module.css",
        "modal": "components/base/Modal.module.css",
    }
    rules = {
        key: parse_rules((WEB / rel).read_text(encoding="utf-8"))
        for key, rel in files.items()
    }

    def color_of(decls, prop, props):
        return parse_color(decls[prop], props)

    comp = {}
    for dark, props in ((False, light_props), (True, dark_props)):
        side = "dark" if dark else "light"
        w = find(rules["composer"], ".wrapper", dark=dark, prop="--composer-border")
        comp[f"composerBorder_{side}"] = parse_color(w["--composer-border"], props)
        mark = find(rules["whale"], ".mark", dark=dark, prop="color")
        comp[f"whaleMark_{side}"] = parse_color(mark["color"], props)
        sel_card = find(rules["mode"], ".cardSelected", dark=dark, prop="color")
        comp[f"modeSelectedText_{side}"] = parse_color(sel_card["color"], props)
        comp[f"modeSelectedBorder_{side}"] = parse_color(sel_card["border-color"], props)
        stops = re.findall(
            r"(var\(--[\w-]+\)|#[0-9a-fA-F]{6})\s+\d+%", sel_card["background"]
        )
        comp[f"modeSelectedTop_{side}"] = parse_color(stops[0], props)
        comp[f"modeSelectedBottom_{side}"] = parse_color(stops[1], props)
        comp[f"modeSelectedShadow_{side}"] = parse_shadow(sel_card["box-shadow"], props)
        comp[f"modeCardBg_{side}"] = parse_color(
            find(rules["mode"], ".card", prop="background")["background"], props
        )
        ov = find(rules["modal"], dark=dark, prop="--overlay-opacity")
        comp[f"overlay_{side}"] = (float(ov["--overlay-opacity"]), 0, 0, 0)

    session_light = find(rules["session"], ".item", prop="height")
    session_mobile = find(rules["session"], ".item", mobile=True, prop="font-size")
    mode_card = find(rules["mode"], ".card", prop="height")
    mode_sel = find(rules["mode"], ".cardSelected", prop="height")
    stage = find(rules["mode"], ".stage", prop="width")
    stage_m = find(rules["mode"], ".stage", mobile=True, prop="width")
    left_m = find(rules["mode"], ".cardLeft", mobile=True, prop="transform")
    left_d = find(rules["mode"], ".cardLeft", prop="transform")
    whale_mark = find(rules["whale"], ".mark", prop="font-size")
    whale_m = find(rules["whale"], ".mark", mobile=True, prop="font-size")
    bob = find(rules["whale"], ".mark", prop="animation")
    wag30 = None
    for sel, media, decls in rules["whale"]:
        if "30%" in sel and "transform" in decls:
            wag30 = decls["transform"]
    wag60 = None
    for sel, media, decls in rules["whale"]:
        if "60%" in sel and "transform" in decls:
            wag60 = decls["transform"]

    lines = []
    emit = lines.append
    emit("// Generated by apps/android/tools/gen_tokens.py from apps/web CSS. DO NOT EDIT.")
    emit("// Regenerate: python apps/android/tools/gen_tokens.py")
    emit("package io.github.citynanflower.deepseekchat.ui")
    emit("")
    emit("import androidx.compose.ui.graphics.Color")
    emit("import androidx.compose.ui.unit.dp")
    emit("")
    emit("object DsTokens {")
    emit("    data class DsShadow(")
    emit("        val inset: Boolean, val dx: Float, val dy: Float,")
    emit("        val blur: Float, val spread: Float, val color: Color,")
    emit("    )")
    emit("    data class DsType(val weight: Int, val size: Int, val lineHeight: Int)")
    emit("")
    for side, props in (("Light", light_props), ("Dark", dark_props)):
        emit(f"    object {side} {{")
        for k in sorted(props):
            if not k.startswith(("--dsw-static-", "--dsw-alias-", "--dsw-specific-")):
                continue
            emit(f"        val {camel(k[6:])} = {kt_color(parse_color(props[k], props))}")
        for key in (
            "composerBorder", "whaleMark", "modeSelectedText", "modeSelectedBorder",
            "modeSelectedTop", "modeSelectedBottom", "modeCardBg", "overlay",
        ):
            emit(f"        val {key} = {kt_color(comp[f'{key}_{side.lower()}'])}")
        emit(
            f"        val modeSelectedShadow = "
            f"{kt_shadow(comp[f'modeSelectedShadow_{side.lower()}'])}"
        )
        emit("    }")
        emit("")
    emit("    // Font size bases (px at scale 1); multiply by font scale like Web --ds-fs-*.")
    for k in sorted(light_props):
        m = re.fullmatch(r"--ds-fs-(\d+)", k)
        if m:
            emit(f"    val fs{m.group(1)} = {m.group(1)}")
    emit("")
    for k, v in sorted(light_props.items()):
        m = re.fullmatch(r"--ds-control-height-(\w+)", k)
        if m:
            emit(f"    val controlHeight{m.group(1).capitalize()} = {px(v)}.dp")
    emit("")
    emit("    // Markdown / label typography (weight, size px, line-height px).")
    for k in sorted(light_props):
        if k.startswith("--dsw-font-") and "family" not in k:
            w, s, lh = parse_font(light_props[k])
            name = camel(k[len("--dsw-font-"):])
            emit(f"    val font{name[0].upper() + name[1:]} = DsType({w}, {int(s)}, {int(lh)})")
    emit("")
    emit("    // Motion.")
    emit(f"    val transitionMs = {int(ms(light_props['--ds-transition-duration']))}")
    emit(f"    val transitionSlowMs = {int(ms(light_props['--ds-transition-duration-slow']))}")
    ease = re.findall(r"[\d.]+", light_props["--ds-ease-in-out"])
    emit(f"    val easeInOut = floatArrayOf({', '.join(e + 'f' for e in ease)})")
    mode_trans = mode_card["transition"]
    mt = re.search(r"transform\s+([\d.]+)s\s+cubic-bezier\(([^)]*)\)", mode_trans)
    emit(f"    val modeTransformMs = {int(float(mt.group(1)) * 1000)}")
    me = [x.strip() for x in mt.group(2).split(",")]
    emit(f"    val modeEase = floatArrayOf({', '.join(x + 'f' for x in me)})")
    emit(f"    val whaleBobMs = {int(float(re.search(r'([\d.]+)s', bob['animation']).group(1)) * 1000)}")
    wag = find(rules["whale"], ".tailWag", prop="animation") or find(rules["whale"], ".mark:hover .tail", prop="animation")
    emit(f"    val whaleWagMs = {int(float(re.search(r'([\d.]+)s', wag['animation']).group(1)) * 1000)}")
    emit(f"    val whaleWagDeg1 = {re.search(r'rotate\((-?[\d.]+)deg\)', wag30).group(1)}f")
    emit(f"    val whaleWagDeg2 = {re.search(r'rotate\((-?[\d.]+)deg\)', wag60).group(1)}f")
    emit("")
    emit("    // Geometry (Web px == dp at scale 1).")
    emit(f"    val composerRadius = {px(find(rules['composer'], '.wrapper', prop='border-radius')['border-radius'])}.dp")
    emit(f"    val sessionItemHeight = {px(session_light['height'])}.dp")
    emit(f"    val sessionItemRadius = {px(session_light['border-radius'])}.dp")
    pads = [px(x) for x in session_light["padding"].split()]
    emit(f"    val sessionItemPadTop = {pads[0]}.dp")
    emit(f"    val sessionItemPadRight = {pads[1]}.dp")
    emit(f"    val sessionItemPadBottom = {pads[2]}.dp")
    emit(f"    val sessionItemPadLeft = {pads[3]}.dp")
    emit(f"    val sessionItemLineHeight = {int(px(session_light['line-height']))}")
    emit(f"    val sessionItemTitleLineHeight = {int(px(find(rules['session'], '.title', prop='line-height')['line-height']))}")
    emit(f"    val sessionItemFsMobile = {re.search(r'--ds-fs-(\d+)', session_mobile['font-size']).group(1)}")
    emit(f"    val modeCardHeight = {px(mode_card['height'])}.dp")
    emit(f"    val modeSelectedHeight = {px(mode_sel['height'])}.dp")
    emit(f"    val modeCardRadius = {px(mode_card['border-radius'])}.dp")
    emit(f"    val modePad = {px(mode_card['padding'].split()[1])}.dp")
    emit(f"    val modePadSelected = {px(mode_sel['padding'].split()[1])}.dp")
    emit(f"    val modeStageWidth = {px(stage['width'])}.dp")
    emit(f"    val modeStageWidthMobile = {px(stage_m['width'])}.dp")
    emit(f"    val modeStageHeight = {px(stage['height'])}.dp")
    emit(f"    val modeOffset = {abs(float(re.search(r'-?([\d.]+)px', left_d['transform']).group(1)))}.dp")
    emit(f"    val modeOffsetMobile = {abs(float(re.search(r'-?([\d.]+)px', left_m['transform']).group(1)))}.dp")
    emit(f"    val whaleSize = {re.search(r'--ds-fs-(\d+)', whale_mark['font-size']).group(1)}")
    emit(f"    val whaleSizeMobile = {re.search(r'--ds-fs-(\d+)', whale_m['font-size']).group(1)}")
    emit("")
    emit("    // Shadows.")
    emit(f"    val shadowLv3 = {kt_shadow(parse_shadow(light_props['--dsw-shadow-lv3'], light_props))}")
    emit(f"    val composerSessionShadow = {kt_shadow(parse_shadow(find(rules['composer'], '.session', prop='box-shadow')['box-shadow'], light_props))}")
    emit(f"    val composerHomeShadow = {kt_shadow(parse_shadow(find(rules['composer'], '.home', prop='box-shadow')['box-shadow'], light_props))}")
    emit(f"    val composerHomeShadowDark = {kt_shadow(parse_shadow(find(rules['composer'], '.home', dark=True, prop='box-shadow')['box-shadow'], dark_props))}")
    emit("}")
    OUT.write_text("\n".join(lines) + "\n", encoding="utf-8")
    print(f"wrote {OUT} ({len(lines)} lines)")
    for key in ("whaleMark_light", "whaleMark_dark", "modeSelectedText_light", "modeSelectedText_dark", "overlay_light", "overlay_dark"):
        print(key, kt_color(comp[key]))


if __name__ == "__main__":
    sys.exit(main())