#!/usr/bin/env python3
"""Generate Android VectorDrawables from the Web icon set.

Source of truth: apps/web/src/components/base/icons.tsx
Output: apps/android/app/src/main/res/drawable/ic_ds_*.xml

The web icons are single-color (`currentColor`) SVGs. Generated vectors use
black fills/strokes so Compose `Icon(painter, tint = ...)` can tint them,
matching the web's `color` styling exactly.
"""
from __future__ import annotations

import math
import re
from pathlib import Path

ROOT = Path(__file__).resolve().parents[3]
SOURCE = ROOT / "apps/web/src/components/base/icons.tsx"
OUT = ROOT / "apps/android/app/src/main/res/drawable"

NUM = r"-?\d+(?:\.\d+)?"


def snake(name: str) -> str:
    name = re.sub(r"^Icon", "", name)
    name = re.sub(r"(?<=[a-z0-9])(?=[A-Z])", "_", name)
    name = re.sub(r"(?<=[A-Z])(?=[A-Z][a-z])", "_", name)
    return "ic_ds_" + name.lower()


def attr(tag: str, name: str) -> str | None:
    m = re.search(rf'\b{name}\s*=\s*"([^"]*)"', tag)
    if m:
        return m.group(1)
    m = re.search(rf"\b{name}\s*=\s*\{{\s*({NUM})\s*\}}", tag)
    return m.group(1) if m else None


def jsx_num(tag: str, name: str, default: float = 0.0) -> float:
    value = attr(tag, name)
    if value is None:
        return default
    try:
        return float(value)
    except ValueError:
        return default


def clean_svg(svg: str) -> str:
    # JSX numeric expressions -> quoted literals so the rest of the parser
    # sees plain XML attributes.
    svg = re.sub(r"(\w+)=\{(" + NUM + r")\}", r'\1="\2"', svg)
    svg = re.sub(r"\{" + NUM + r"\}", "", svg)
    return svg


def shape_to_path(tag: str) -> str | None:
    name = re.match(r"<(\w+)", tag).group(1)
    if name == "circle":
        cx = jsx_num(tag, "cx")
        cy = jsx_num(tag, "cy")
        r = jsx_num(tag, "r")
        return (
            f"M{cx - r},{cy} a{r},{r} 0 1,0 {2*r},0 "
            f"a{r},{r} 0 1,0 {-2*r},0 Z"
        )
    if name == "rect":
        x = jsx_num(tag, "x")
        y = jsx_num(tag, "y")
        w = jsx_num(tag, "width")
        h = jsx_num(tag, "height")
        rx = jsx_num(tag, "rx") or jsx_num(tag, "ry")
        if rx <= 0:
            return f"M{x},{y} h{w} v{h} h{-w} Z"
        return (
            f"M{x + rx},{y} h{w - 2*rx} a{rx},{rx} 0 0,1 {rx},{rx} "
            f"v{h - 2*rx} a{rx},{rx} 0 0,1 {-rx},{rx} h{-(w - 2*rx)} "
            f"a{rx},{rx} 0 0,1 {-rx},{-rx} v{-(h - 2*rx)} a{rx},{rx} 0 0,1 {rx},{-rx} Z"
        )
    if name == "line":
        return (
            f"M{jsx_num(tag, 'x1')},{jsx_num(tag, 'y1')} "
            f"L{jsx_num(tag, 'x2')},{jsx_num(tag, 'y2')}"
        )
    if name in ("polyline", "polygon"):
        pts = attr(tag, "points") or ""
        coords = [p for p in re.split(r"[\s,]+", pts) if p]
        if len(coords) < 4:
            return None
        path = f"M{coords[0]},{coords[1]} " + " ".join(
            f"L{coords[i]},{coords[i+1]}" for i in range(2, len(coords) - 1, 2)
        )
        return path + (" Z" if name == "polygon" else "")
    return None


def path_xml(tag: str, default_fill: str = "none") -> str | None:
    d = attr(tag, "d")
    if not d:
        d = shape_to_path(tag)
        if not d:
            return None
    fill = attr(tag, "fill") or default_fill
    stroke = attr(tag, "stroke")
    attrs = [f'android:pathData="{d}"']
    if fill == "none":
        pass
    else:
        attrs.append('android:fillColor="#FF000000"')
    if attr(tag, "fillRule") == "evenodd":
        attrs.append('android:fillType="evenOdd"')
    if stroke and stroke != "none":
        attrs.append('android:strokeColor="#FF000000"')
        width = jsx_num(tag, "strokeWidth", 1.0)
        attrs.append(f'android:strokeWidth="{width:g}"')
        cap = attr(tag, "strokeLinecap")
        if cap:
            attrs.append(f'android:strokeLineCap="{cap}"')
        join = attr(tag, "strokeLinejoin")
        if join:
            attrs.append(f'android:strokeLineJoin="{join}"')
    opacity = jsx_num(tag, "opacity", 1.0)
    if opacity < 1:
        if fill != "none":
            attrs.append(f'android:fillAlpha="{opacity:g}"')
        if stroke:
            attrs.append(f'android:strokeAlpha="{opacity:g}"')
    return "    <path " + " ".join(attrs) + " />"


def group_transform(g_tag: str) -> tuple[float, float, float, float]:
    transform = attr(g_tag, "transform")
    if not transform:
        return 0.0, 0.0, 1.0, 1.0
    m = re.search(r"matrix\(([^)]+)\)", transform)
    if not m:
        return 0.0, 0.0, 1.0, 1.0
    vals = [float(v) for v in re.split(r"[\s,]+", m.group(1).strip()) if v]
    if len(vals) != 6:
        return 0.0, 0.0, 1.0, 1.0
    a, b, c, d, tx, ty = vals
    # Icons in this set only use scale/flip + translation matrices.
    if abs(c) < 1e-6 and abs(b) < 1e-6:
        return tx, ty, a, d
    return tx, ty, 1.0, 1.0


def convert(svg: str) -> str | None:
    svg = clean_svg(svg)
    root = re.search(r"<svg\b[^>]*>", svg)
    if not root:
        return None
    root_tag = root.group(0)
    width = jsx_num(root_tag, "width", 16)
    height = jsx_num(root_tag, "height", 16)
    view_box = attr(root_tag, "viewBox")
    if view_box:
        parts = [float(p) for p in re.split(r"[\s,]+", view_box.strip()) if p]
        if len(parts) == 4:
            min_x, min_y, vw, vh = parts
        else:
            min_x = min_y = 0.0
            vw, vh = width, height
    else:
        min_x = min_y = 0.0
        vw, vh = width, height

    root_fill = attr(root_tag, "fill") or "none"
    body = svg[root.end(): svg.rindex("</svg>")]
    body = re.sub(r"<defs>.*?</defs>", "", body, flags=re.S)
    paths: list[str] = []

    # Flatten one level of groups (icons use at most one).
    def consume(fragment: str, translate: tuple[float, float, float, float]) -> None:
        for m in re.finditer(r"<(path|circle|rect|line|polyline|polygon)\b[^>]*?/>", fragment, re.S):
            xml = path_xml(m.group(0), root_fill)
            if xml:
                paths.append(xml)

    for g in re.finditer(r"<g\b([^>]*)>(.*?)</g>", body, re.S):
        tx, ty, sx, sy = group_transform("<g" + g.group(1) + ">")
        inner = g.group(2)
        for m in re.finditer(r"<(path|circle|rect|line|polyline|polygon)\b[^>]*?/>", inner, re.S):
            xml = path_xml(m.group(0), root_fill)
            if xml:
                if sx != 1 or sy != 1:
                    # 翻转矩阵 matrix(1 0 0 -1 0 vh)：pivot 由平移量解出
                    # （pivot*(1-s) = t），不能同时再叠 translate（会双重补偿移出视口）。
                    px = tx / (1 - sx) if abs(sx - 1) > 1e-6 else vw / 2
                    py = ty / (1 - sy) if abs(sy - 1) > 1e-6 else vh / 2
                    paths.append(
                        f'    <group android:scaleX="{sx:g}" android:scaleY="{sy:g}" '
                        f'android:pivotX="{px:g}" android:pivotY="{py:g}" '
                        f'android:translateX="0" android:translateY="0">'
                    )
                    paths.append("    " + xml.strip())
                    paths.append("    </group>")
                else:
                    if tx or ty:
                        paths.append(
                            f'    <group android:translateX="{tx:g}" android:translateY="{ty:g}">'
                        )
                        paths.append("    " + xml.strip())
                        paths.append("    </group>")
                    else:
                        paths.append(xml)
        body = body.replace(g.group(0), "")

    consume(body, (0, 0, 1, 1))
    if not paths:
        return None

    viewport = ""
    if abs(min_x) > 1e-6 or abs(min_y) > 1e-6:
        viewport = (
            f'    <group android:translateX="{-min_x:g}" android:translateY="{-min_y:g}">\n'
        )
        paths = ["        " + line.strip() for line in paths]
        paths.append("    </group>")

    return (
        '<?xml version="1.0" encoding="utf-8"?>\n'
        '<vector xmlns:android="http://schemas.android.com/apk/res/android"\n'
        f'    android:width="{width:g}dp"\n'
        f'    android:height="{height:g}dp"\n'
        f'    android:viewportWidth="{vw:g}"\n'
        f'    android:viewportHeight="{vh:g}">\n'
        + viewport
        + "\n".join(paths)
        + "\n</vector>\n"
    )


def main() -> None:
    text = SOURCE.read_text(encoding="utf-8")
    OUT.mkdir(parents=True, exist_ok=True)
    count = 0
    for chunk in text.split("export const ")[1:]:
        name_match = re.match(r"(\w+)", chunk)
        if not name_match:
            continue
        name = name_match.group(1)
        svg_match = re.search(r"<svg\b.*?</svg>", chunk, re.S)
        if not svg_match:
            continue
        svg = svg_match.group(0)
        out = convert(svg)
        if not out:
            print("skip", name)
            continue
        target = OUT / f"{snake(name)}.xml"
        target.write_text(out, encoding="utf-8")
        count += 1
    print(f"generated {count} icons -> {OUT}")


if __name__ == "__main__":
    main()
