"""Build the outlines of the titles that the web draws on the pictures of links.

The pictures (apps/web/src/reader/share/card.ts) write their titles in Thmanyah Serif Display, as the store images do.
The licence of the font does not let its files into this repository, so the words themselves are drawn here once: each
word a title can have, and the digits, as paths. Run it with a copy of the font from https://font.thmanyah.com after a
change to a word of the titles in messages/ar.json or to the name of a surah (card-title.test.ts tells):

    uv run --with fonttools==4.63.0 --with uharfbuzz==0.56.1 python3 tools/link-cards/build.py \\
        --font thmanyahserifdisplay-Black.otf --pack build/quran-pack/quran-data/quran-core.db
    pnpm format
"""

import argparse
import json
import pathlib
import sqlite3

import uharfbuzz
from fontTools.pens.svgPathPen import SVGPathPen
from fontTools.pens.transformPen import TransformPen
from fontTools.ttLib import TTFont

OUTPUT = pathlib.Path(__file__).resolve().parents[2] / "apps/web/src/reader/share/card-title.json"

# «سورة البقرة», «الصفحة ٥٠», «الجزء ٣٠», «الحزب ٦٠», and the name of the app.
WORDS = ["سورة", "الصفحة", "الجزء", "الحزب", "آي", "وبيان"]
# Between the two numbers of a range the dash is a sign of its own, as each digit is: a number is put together of them.
SIGNS = "٠١٢٣٤٥٦٧٨٩–"


class Drawer:
    """Shapes a word with HarfBuzz and draws it in font units, on a baseline of 0 with y going down."""

    def __init__(self, path: pathlib.Path) -> None:
        self.shaper = uharfbuzz.Font(uharfbuzz.Face(path.read_bytes()))
        self.font = TTFont(path)
        self.glyphs = self.font.getGlyphSet()

    def draw(self, word: str) -> dict[str, int | str]:
        buffer = uharfbuzz.Buffer()
        buffer.add_str(word)
        buffer.guess_segment_properties()
        uharfbuzz.shape(self.shaper, buffer)
        pen = SVGPathPen(self.glyphs, ntos=lambda value: str(round(value)))
        x = 0
        for info, position in zip(buffer.glyph_infos, buffer.glyph_positions, strict=True):
            if info.codepoint == 0:
                raise SystemExit(f"{word}: the font lacks a letter of it")
            glyph = self.glyphs[self.font.getGlyphName(info.codepoint)]
            glyph.draw(TransformPen(pen, (1, 0, 0, -1, x + position.x_offset, -position.y_offset)))
            x += position.x_advance
        return {"width": x, "path": pen.getCommands()}


def main() -> None:
    parser = argparse.ArgumentParser(description=__doc__, formatter_class=argparse.RawDescriptionHelpFormatter)
    parser.add_argument("--font", type=pathlib.Path, required=True)
    parser.add_argument("--pack", type=pathlib.Path, required=True)
    arguments = parser.parse_args()

    pack = sqlite3.connect(f"file:{arguments.pack}?mode=ro", uri=True)
    names = [name for (name,) in pack.execute("SELECT name_ar FROM surah ORDER BY surah")]
    words = dict.fromkeys([*WORDS, *(word for name in names for word in name.split()), *SIGNS])

    drawer = Drawer(arguments.font)
    outlines = {
        "unitsPerEm": drawer.font["head"].unitsPerEm,
        "space": drawer.draw(" ")["width"],
        "words": {word: drawer.draw(word) for word in words},
    }
    OUTPUT.write_text(json.dumps(outlines, ensure_ascii=False, indent=2) + "\n", encoding="utf-8")


if __name__ == "__main__":
    main()
