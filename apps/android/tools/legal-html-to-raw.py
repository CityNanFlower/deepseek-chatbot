#!/usr/bin/env python3
"""把官方协议 HTML 转成 App 用的轻量标记文本（离线预处理，非运行时）。

标记：
  #  一级标题
  ## 章节标题
  -  无序列表项
  T| 表格行（单元格以 " | " 分隔，第一条为表头）
  @  日期/元信息
  其余为普通段落；inline 保留 **加粗** 与 [文字](url)
"""
import sys
from html.parser import HTMLParser

SKIP = {"script", "style", "head", "meta", "link", "title"}
BLOCK = {"h1", "h2", "h3", "h4", "p", "li"}


class Conv(HTMLParser):
    def __init__(self):
        super().__init__(convert_charrefs=True)
        self.out = []
        self.block = None          # current block tag
        self.parts = []
        self.bold = 0
        self.links = []            # stack of href
        self.cells = None          # current row cells
        self.cell = None           # current cell parts
        self.in_table = 0

    # --- block helpers ---
    def flush(self):
        if self.block is None:
            return
        tag = self.block
        text = "".join(self.parts).replace("\u00a0", " ")
        # 块内所有空白（HTML 源换行/缩进）折叠成一个空格
        text = " ".join(text.split())
        # 相邻加粗片段（</strong><strong>）会写成 ****，合并成一个加粗段
        while "****" in text:
            text = text.replace("****", "")
        self.block = None
        self.parts = []
        if not text:
            return
        if tag == "h1":
            self.out.append("# " + text)
        elif tag == "h2":
            self.out.append("## " + text)
        elif tag == "h3":
            self.out.append("### " + text)
        elif tag == "h4":
            self.out.append("### " + text)
        elif tag == "li":
            self.out.append("- " + text)
        else:
            if text.startswith("更新日期") or text.startswith("生效日期"):
                self.out.append("@ " + text)
            else:
                self.out.append(text)

    # --- parser events ---
    def handle_starttag(self, tag, attrs):
        if tag in SKIP:
            return
        a = dict(attrs)
        if tag in BLOCK:
            self.flush()
            self.block = tag
            self.parts = []
        elif tag in ("strong", "b"):
            self.bold += 1
            if self.block:
                self.parts.append("**")
            elif self.cell is not None:
                self.cell.append("**")
        elif tag == "a":
            href = a.get("href") or ""
            self.links.append(href)
            if self.block and href.startswith("http"):
                self.parts.append("[")
            elif self.cell is not None and href.startswith("http"):
                self.cell.append("[")
        elif tag == "br":
            (self.cell if self.cell is not None else self.parts).append("\n")
        elif tag == "table":
            self.flush()
            self.in_table += 1
        elif tag == "tr":
            self.flush()
            self.cells = []
        elif tag in ("td", "th"):
            self.flush()
            self.cell = []
        elif tag in ("ul", "ol"):
            self.flush()

    def handle_endtag(self, tag):
        if tag in SKIP:
            return
        if tag in ("strong", "b"):
            self.bold = max(0, self.bold - 1)
            if self.block:
                self.parts.append("**")
            elif self.cell is not None:
                self.cell.append("**")
        elif tag == "a":
            href = self.links.pop() if self.links else ""
            if self.block and href.startswith("http"):
                self.parts.append("](" + href + ")")
            elif self.cell is not None and href.startswith("http"):
                self.cell.append("](" + href + ")")
        elif tag in BLOCK:
            self.flush()
        elif tag in ("td", "th"):
            if self.cell is not None:
                t = " ".join("".join(self.cell).split()).strip()
                self.cells = (self.cells or []) + [t]
            self.cell = None
        elif tag == "tr":
            if self.cells:
                self.out.append("T| " + " | ".join(self.cells))
            self.cells = None
        elif tag == "table":
            self.in_table = max(0, self.in_table - 1)

    def handle_data(self, data):
        target = self.cell if self.cell is not None else self.parts
        if self.block is None and self.cell is None:
            return
        target.append(data)


def convert(path):
    raw = open(path, encoding="utf-8").read()
    p = Conv()
    p.feed(raw)
    p.flush()
    lines = []
    prev_blank = False
    for line in p.out:
        # 合并被 HTML 换行拆开的表格行标记
        line = line.replace("** **", "")
        if line.strip() in ("", "&nbsp;"):
            continue
        lines.append(line)
        prev_blank = False
    return "\n".join(lines)


if __name__ == "__main__":
    for src, dst in [(sys.argv[1], sys.argv[2]), (sys.argv[3], sys.argv[4])]:
        text = convert(src)
        open(dst, "w", encoding="utf-8").write(text + "\n")
        print(dst, len(text), "chars")