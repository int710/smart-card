"""Xuất hướng dẫn Markdown thành PDF A4, nhúng font tiếng Việt.

Chạy tại root: python scripts/build-user-guide.py
Dependency: reportlab. Windows dùng Arial; Linux dùng DejaVu nếu có.
"""

from pathlib import Path
import html
import os
import re
import textwrap

from reportlab.lib import colors
from reportlab.lib.pagesizes import A4
from reportlab.lib.styles import ParagraphStyle
from reportlab.lib.units import mm
from reportlab.pdfbase import pdfmetrics
from reportlab.pdfbase.ttfonts import TTFont
from reportlab.platypus import (
    BaseDocTemplate, Frame, PageTemplate, Paragraph, Spacer,
    PageBreak, Table, TableStyle, Preformatted,
)
from reportlab.platypus.tableofcontents import TableOfContents


ROOT = Path(__file__).resolve().parent.parent
SOURCE = ROOT / "docs/HUONG_DAN_SU_DUNG_A_Z.md"
OUTPUT = ROOT / "output/tai-lieu/HUONG_DAN_SU_DUNG_A_Z.pdf"
NAVY = colors.HexColor("#102B46")
BLUE = colors.HexColor("#176C98")
MUTED = colors.HexColor("#53687A")
PALE = colors.HexColor("#F0F5F9")
WIDTH, HEIGHT = A4
BODY_WIDTH = WIDTH - 38 * mm


def register_fonts():
    win = Path(os.environ.get("WINDIR", "C:/Windows")) / "Fonts"
    if (win / "arial.ttf").exists():
        paths = [win / name for name in ("arial.ttf", "arialbd.ttf", "ariali.ttf", "arialbi.ttf", "consola.ttf")]
    else:
        linux = Path("/usr/share/fonts/truetype/dejavu")
        paths = [linux / name for name in ("DejaVuSans.ttf", "DejaVuSans-Bold.ttf", "DejaVuSans-Oblique.ttf", "DejaVuSans-BoldOblique.ttf", "DejaVuSansMono.ttf")]
    for name, path in zip(("Guide", "GuideBold", "GuideItalic", "GuideBoldItalic", "GuideMono"), paths):
        if not path.exists():
            raise FileNotFoundError(f"Thiếu font: {path}")
        pdfmetrics.registerFont(TTFont(name, str(path)))
    pdfmetrics.registerFontFamily("Guide", normal="Guide", bold="GuideBold", italic="GuideItalic", boldItalic="GuideBoldItalic")


def slug(value):
    return re.sub(r"[^\w\- ]", "", value.lower()).replace(" ", "-")


def inline(value):
    fragments = {}

    def stash(markup):
        key = f"ZZFRAGMENT{len(fragments)}ZZ"
        fragments[key] = markup
        return key

    def code(match):
        return stash('<font name="GuideMono" size="8">' + html.escape(match[1]) + '</font>')

    def link(match):
        label, target = match.groups()
        label = inline(label)
        if target.startswith(("https://", "http://", "#")):
            return stash(f'<a href="{html.escape(target, quote=True)}" color="#176C98">{label}</a>')
        # Đường dẫn repo giữ dưới dạng văn bản để PDF dùng được khi chuyển máy.
        return stash(f'{label} <font color="#53687A">({html.escape(target)})</font>')

    value = re.sub(r"\[([^\]]+)\]\(([^)]+)\)", link, value)
    value = re.sub(r"`([^`]+)`", code, value)
    value = html.escape(value)
    value = re.sub(r"\*\*(.+?)\*\*", r"<b>\1</b>", value)
    for key, markup in fragments.items():
        value = value.replace(key, markup)
    return value


class GuideDocument(BaseDocTemplate):
    def afterFlowable(self, flowable):
        if isinstance(flowable, Paragraph) and flowable.style.name == "Chapter":
            title = flowable.getPlainText()
            key = slug(title)
            self.canv.bookmarkPage(key)
            self.canv.addOutlineEntry(title, key, level=0)
            self.notify("TOCEntry", (0, title, self.page, key))


def decorate(canvas, document):
    canvas.saveState()
    if document.page == 1:
        canvas.setFillColor(NAVY)
        canvas.rect(0, HEIGHT - 18 * mm, WIDTH, 18 * mm, fill=1, stroke=0)
        canvas.setFillColor(colors.HexColor("#D5E9F5"))
        canvas.setFont("GuideBold", 9)
        canvas.drawString(19 * mm, HEIGHT - 11 * mm, "SMART LOCKER / HƯỚNG DẪN VẬN HÀNH")
    else:
        canvas.setFillColor(MUTED)
        canvas.setFont("Guide", 8)
        canvas.drawString(19 * mm, HEIGHT - 13 * mm, "SMART LOCKER PC/SC")
        canvas.drawRightString(WIDTH - 19 * mm, HEIGHT - 13 * mm, "HƯỚNG DẪN A-Z | APPLET V5")
        canvas.setStrokeColor(colors.HexColor("#D8E3EA"))
        canvas.line(19 * mm, HEIGHT - 17 * mm, WIDTH - 19 * mm, HEIGHT - 17 * mm)
    canvas.setStrokeColor(colors.HexColor("#D8E3EA"))
    canvas.line(19 * mm, 16 * mm, WIDTH - 19 * mm, 16 * mm)
    canvas.setFillColor(MUTED)
    canvas.setFont("Guide", 8)
    canvas.drawString(19 * mm, 11 * mm, "Bản hướng dẫn 26/12/2026 - Local / Sandbox")
    canvas.drawRightString(WIDTH - 19 * mm, 11 * mm, str(document.page))
    canvas.restoreState()


def build():
    register_fonts()
    OUTPUT.parent.mkdir(parents=True, exist_ok=True)
    styles = {
        "body": ParagraphStyle("Body", fontName="Guide", fontSize=9.5, leading=14.1, textColor=NAVY, spaceAfter=7),
        "chapter": ParagraphStyle("Chapter", fontName="GuideBold", fontSize=20, leading=26, textColor=NAVY, spaceAfter=15, keepWithNext=True),
        "section": ParagraphStyle("Section", fontName="GuideBold", fontSize=12, leading=17, textColor=BLUE, spaceBefore=12, spaceAfter=8, keepWithNext=True),
        "cell": ParagraphStyle("Cell", fontName="Guide", fontSize=8.4, leading=12, textColor=NAVY, spaceAfter=0),
        "code": ParagraphStyle("Code", fontName="GuideMono", fontSize=7.1, leading=10.2, textColor=NAVY, backColor=PALE, borderPadding=8, spaceBefore=5, spaceAfter=12),
        "title": ParagraphStyle("Title", fontName="GuideBold", fontSize=35, leading=43, textColor=NAVY, spaceAfter=20),
        "subtitle": ParagraphStyle("Subtitle", fontName="Guide", fontSize=15, leading=23, textColor=MUTED, spaceAfter=18),
    }
    story = [
        Spacer(1, 36 * mm),
        Paragraph("SMART LOCKER<br/>PC/SC", styles["title"]),
        Paragraph("HƯỚNG DẪN SỬ DỤNG A-Z", styles["subtitle"]),
        Paragraph("Từ cài đặt đến cấp thẻ, vận hành kiosk,<br/>Android và thanh toán ZaloPay Sandbox.", styles["subtitle"]),
        Spacer(1, 8 * mm),
        Paragraph("<b>Cập nhật 26/12/2026</b> | Applet v5 | Windows / PowerShell", styles["body"]),
        Spacer(1, 8 * mm),
        Paragraph("<b>Có trong phiên bản này</b><br/>Reset mật khẩu admin từng bước.<br/>Tạo hồ sơ kèm tài khoản và mật khẩu tạm tự động.<br/>Bắt buộc đổi mật khẩu trong lần đăng nhập đầu.", styles["body"]),
        Spacer(1, 13 * mm),
        Paragraph("Đọc chương 4 khi quên mật khẩu quản trị; chương 7 khi cấp tài khoản mới; chương 11 khi demo ZaloPay chưa có merchant riêng.", styles["body"]),
        PageBreak(),
        Paragraph("Mục lục", ParagraphStyle("ContentsTitle", parent=styles["chapter"])),
    ]
    toc = TableOfContents()
    toc.levelStyles = [ParagraphStyle("TOC", fontName="Guide", fontSize=10, leading=17, textColor=NAVY, leftIndent=0, firstLineIndent=0, spaceBefore=2)]
    story += [toc, Spacer(1, 8 * mm), Paragraph("Các lệnh chạy từ root repository, trừ khi được ghi khác. Dòng lệnh dài có thể xuống dòng theo khổ giấy; đối chiếu bản Markdown khi sao chép. Không có mật khẩu thật trong tài liệu.", styles["body"])]
    lines = SOURCE.read_text(encoding="utf-8").replace("\u2011", "-").replace("–", "-").replace("—", "-").splitlines()
    i = 0
    while i < len(lines) and not lines[i].startswith("## 1."):
        i += 1
    while i < len(lines):
        line = lines[i].strip()
        if not line:
            i += 1
            continue
        if line.startswith("```"):
            i += 1
            block = []
            while i < len(lines) and not lines[i].startswith("```"):
                block.extend(textwrap.wrap(lines[i], width=105, replace_whitespace=False, drop_whitespace=False) or [""])
                i += 1
            story.append(Preformatted("\n".join(block), styles["code"]))
            i += 1
            continue
        if line.startswith("## "):
            story.append(PageBreak())
            story.append(Paragraph(inline(line[3:]), styles["chapter"]))
            i += 1
            continue
        if line.startswith("### "):
            title = line[4:]
            story.append(Paragraph(f'<a name="{slug(title)}"/>' + inline(title), styles["section"]))
            i += 1
            continue
        if line.startswith("|"):
            rows = []
            while i < len(lines) and lines[i].strip().startswith("|"):
                raw = [cell.strip() for cell in lines[i].strip().strip("|").split("|")]
                if not all(re.fullmatch(r":?-+:?", cell) for cell in raw):
                    rows.append(raw)
                i += 1
            n = len(rows[0])
            sizes = [max(8, sum(len(row[c]) for row in rows) / len(rows)) ** 0.5 for c in range(n)]
            widths = [BODY_WIDTH * value / sum(sizes) for value in sizes]
            cells = [[Paragraph(inline(cell) if r else '<b>' + inline(cell) + '</b>', styles["cell"]) for cell in row] for r, row in enumerate(rows)]
            table = Table(cells, colWidths=widths, repeatRows=1, hAlign="LEFT")
            table.setStyle(TableStyle([
                ("BACKGROUND", (0, 0), (-1, 0), colors.HexColor("#DDECF5")),
                ("ROWBACKGROUNDS", (0, 1), (-1, -1), [colors.white, PALE]),
                ("VALIGN", (0, 0), (-1, -1), "TOP"),
                ("LEFTPADDING", (0, 0), (-1, -1), 8),
                ("RIGHTPADDING", (0, 0), (-1, -1), 8),
                ("TOPPADDING", (0, 0), (-1, -1), 7),
                ("BOTTOMPADDING", (0, 0), (-1, -1), 7),
                ("LINEBELOW", (0, 0), (-1, 0), .7, colors.HexColor("#AFCBDD")),
            ]))
            story += [table, Spacer(1, 10)]
            continue
        # Giữ từng bước và bullet trong paragraph riêng.
        if re.match(r"^(?:\d+\. |[-*] )", line):
            prefix = "• " if line.startswith(("- ", "* ")) else ""
            value = line[2:] if prefix else line
            story.append(Paragraph(prefix + inline(value), styles["body"]))
            i += 1
            continue
        paragraph = [line]
        i += 1
        while i < len(lines) and lines[i].strip() and not re.match(r"^(?:#|\||```|\d+\. |[-*] )", lines[i]):
            paragraph.append(lines[i].strip())
            i += 1
        story.append(Paragraph(inline(" ".join(paragraph)), styles["body"]))

    document = GuideDocument(str(OUTPUT), pagesize=A4, title="Hướng dẫn sử dụng Smart Locker PC/SC A-Z", author="Smart Locker", leftMargin=19*mm, rightMargin=19*mm, topMargin=24*mm, bottomMargin=22*mm)
    frame = Frame(19*mm, 22*mm, BODY_WIDTH, HEIGHT-46*mm, leftPadding=0, rightPadding=0, topPadding=0, bottomPadding=0)
    document.addPageTemplates([PageTemplate(id="Guide", frames=[frame], onPage=decorate)])
    document.multiBuild(story)
    print(OUTPUT)


if __name__ == "__main__":
    build()
