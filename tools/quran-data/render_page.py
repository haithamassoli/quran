#!/usr/bin/env python3
"""Render one mushaf page from a built data pack, to check the pack by eye.

Reads only `<pack>/quran-data` (quran-core.db, lines/, ornaments/, fonts/) and draws the page the way the
Ayah app does (spec 01 §10) on a 1080×2340 portrait screen (Galaxy S23):

1. section shading (`ayah_rect` of ayahs whose section is even),
2. ayah-end marker frames with the ayah number glyph of quran_numbers.ttf,
3. surah title frames,
4. the 15 line images, tinted with the text colour,
5. the footer frame with the page number.

Header texts and the quarter title need Arabic shaping, which Pillow only does with libraqm, so they are
not drawn. `--boxes` outlines the word tap boxes (blue) and the ayah highlight rects (red) on top.

Needs Pillow (not used by the builder itself):

    python3 -I tools/quran-data/render_page.py 50 --pack build/quran-pack --out /tmp/page50.png
"""

from __future__ import annotations

import argparse
import math
import sqlite3
from dataclasses import dataclass
from pathlib import Path

from PIL import Image, ImageDraw, ImageFont

SCREEN_W, SCREEN_H = 1080, 2340
BACKGROUND = "#FFF9F2"
SECTION = "#F0E4D6"
TEXT = (0, 0, 0)
NUMBER_TEXT = "#4D3322"
DIGIT_FONTS = ("/System/Library/Fonts/SFArabic.ttf", "/usr/share/fonts/truetype/dejavu/DejaVuSans-Bold.ttf")


@dataclass(frozen=True)
class Geometry:
    """Portrait page geometry of the Ayah app (spec 01 §1.1 and §1.3), in screen pixels."""

    image_w: int
    image_h: int
    header_h: int
    header_footer_w: int
    top: int
    line_h: int
    pitch_f: float
    pitch_i: int

    @staticmethod
    def portrait(w: int, h: int) -> Geometry:
        pad = int(h * 0.03)
        avail = h - 2 * pad
        image_w = min(w, math.floor(avail * 0.625))
        image_h, header_h = avail, pad
        ideal = round(image_w / 0.54347825)
        if avail > ideal:
            header_h = round((2 * pad + ideal) * 0.03)
            image_h = ideal
        line_h = image_w * 174 // 1080
        return Geometry(
            image_w=image_w,
            image_h=image_h,
            header_h=header_h,
            header_footer_w=image_w - 2 * int(image_w * 0.027),
            top=(h - header_h - image_h - header_h) // 2,
            line_h=line_h,
            pitch_f=(image_h - line_h) / 14,
            pitch_i=(image_h - line_h) // 14,
        )

    def row_top(self, line: int) -> int:
        """Top of the accessory row of a 1-based line (integer pitch, like the app)."""
        return self.pitch_i * (line - 1)


def paste_scaled(canvas: Image.Image, image: Image.Image, x: float, y: float, w: float, h: float) -> None:
    scaled = image.resize((round(w), round(h)), Image.LANCZOS)
    canvas.paste(scaled, (round(x), round(y)), scaled)


def render(pack: Path, page: int, boxes: bool) -> Image.Image:
    db = sqlite3.connect(f"file:{pack / 'quran-core.db'}?mode=ro", uri=True)
    g = Geometry.portrait(SCREEN_W, SCREEN_H)
    left = (SCREEN_W - g.image_w) // 2
    origin_y = g.top + g.header_h
    canvas = Image.new("RGBA", (SCREEN_W, SCREEN_H), BACKGROUND)
    page_layer = Image.new("RGBA", (g.image_w, g.image_h), (0, 0, 0, 0))
    draw = ImageDraw.Draw(page_layer)

    rects = db.execute(
        "SELECT r.line, r.left, r.right, a.section FROM ayah_rect r JOIN ayah a USING(ayah_key) WHERE r.page = ?",
        (page,),
    ).fetchall()
    # x0, x1: the edges of a rect as fractions of the line width (`left` is the page's offset on the screen).
    for line, x0, x1, section in rects:
        if section % 2 == 0:
            x = x0 * g.image_w
            y = g.row_top(line) + (g.line_h - g.pitch_i) // 2
            draw.rectangle([x, y, x + math.ceil((x1 - x0) * g.image_w) - 1, y + g.pitch_i - 1], fill=SECTION)

    marker = Image.open(pack / "ornaments/verse_marker.png").convert("RGBA")
    marker_w = int(g.image_w * 0.05)
    marker_h = marker.height * marker_w // marker.width
    numbers = ImageFont.truetype(str(pack / "fonts/quran_numbers.ttf"), marker_h)
    ascent, descent = numbers.getmetrics()
    for key, line, cx, cy in db.execute(
        "SELECT ayah_key, line, center_x, center_y FROM ayah_marker WHERE page = ?", (page,)
    ):
        x = cx * g.image_w - marker_w / 2
        y = cy * g.line_h + g.row_top(line) - marker_h / 2
        paste_scaled(page_layer, marker, x, y, marker_w, marker_h)
        glyph = chr(0xE900 + key % 1000 - 1)
        baseline = y + marker_h / 2 + (ascent - descent) / 2
        width = draw.textlength(glyph, font=numbers)
        draw.text((x + (marker_w - width) / 2, baseline), glyph, font=numbers, fill=NUMBER_TEXT, anchor="ls")

    frame = Image.open(pack / "ornaments/chapter_header.png").convert("RGBA")
    frame_w = g.image_w * 1038 // 1080
    frame_h = frame.height * frame_w // frame.width
    for line, cy in db.execute("SELECT line, center_y FROM surah_header WHERE page = ?", (page,)):
        y = cy * g.line_h + g.row_top(line) - frame_h / 2
        paste_scaled(page_layer, frame, g.image_w / 2 - frame_w / 2, y, frame_w, frame_h)

    for line in range(1, 16):
        path = pack / f"lines/{page}/{line}.png"
        if not path.exists():
            continue
        alpha = Image.open(path).convert("RGBA").resize((g.image_w, g.line_h), Image.BILINEAR).getchannel("A")
        ink = Image.new("RGBA", alpha.size, (*TEXT, 255))
        ink.putalpha(alpha)
        page_layer.alpha_composite(ink, (0, math.floor(g.pitch_f * (line - 1))))

    if boxes:
        for line, x0, x1, _ in rects:
            y = g.row_top(line) + (g.line_h - g.pitch_i) // 2
            draw.rectangle([x0 * g.image_w, y, x1 * g.image_w, y + g.pitch_i - 1], outline=(220, 0, 0, 255))
        for line, x0, x1 in db.execute("SELECT line, left, right FROM word_box WHERE page = ?", (page,)):
            y = math.floor(g.pitch_f * (line - 1))
            draw.rectangle([x0 * g.image_w, y + 30, x1 * g.image_w, y + g.line_h - 30], outline=(0, 90, 255, 255))

    canvas.alpha_composite(page_layer, (left, origin_y))
    draw_footer(canvas, db, pack, page, g, left)
    return canvas.convert("RGB")


def draw_footer(canvas: Image.Image, db: sqlite3.Connection, pack: Path, page: int, g: Geometry, left: int) -> None:
    quarter, is_right = db.execute("SELECT quarter, is_right FROM page WHERE page = ?", (page,)).fetchone()
    name = "page_marker" if quarter is None else ("quarter_marker_right" if is_right else "quarter_marker_left")
    frame = Image.open(pack / f"ornaments/{name}.png").convert("RGBA")
    footer_x = left + (g.image_w - g.header_footer_w) // 2
    footer_y = g.top + g.header_h + g.image_h
    frame_h = g.header_h * 0.88
    frame_w = frame.width * frame_h / frame.height
    x = footer_x + (g.header_footer_w - frame_w if is_right else 0)
    paste_scaled(canvas, frame, x, footer_y + g.header_h / 2 - frame_h / 2, frame_w, frame_h)
    font_path = next((p for p in DIGIT_FONTS if Path(p).exists()), None)
    if font_path:
        digits = "".join(chr(0x660 + int(c)) for c in str(page))
        number_x = 138.5 * frame_h / 114
        cx = footer_x + (g.header_footer_w - number_x if is_right else number_x)
        font = ImageFont.truetype(font_path, round(0.574 * frame_h))
        ImageDraw.Draw(canvas).text((cx, footer_y + g.header_h / 2), digits, font=font, fill=NUMBER_TEXT, anchor="mm")


def main() -> None:
    parser = argparse.ArgumentParser(description=__doc__.split("\n\n")[0])
    parser.add_argument("page", type=int)
    parser.add_argument("--pack", type=Path, required=True, help="directory that contains quran-data/")
    parser.add_argument("--out", type=Path, required=True, help="PNG to write")
    parser.add_argument("--boxes", action="store_true", help="outline word boxes and ayah rects")
    args = parser.parse_args()
    args.out.parent.mkdir(parents=True, exist_ok=True)
    render(args.pack / "quran-data", args.page, args.boxes).save(args.out)
    print(args.out)


if __name__ == "__main__":
    main()
