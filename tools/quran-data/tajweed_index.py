"""Rebuild the native QCF 4 index from local Quran Foundation responses and the existing pack.

With `--words` print how many words of each page have each rule instead: what the colour key says beside a rule.
Neither contains font outlines or verse text. Print to stdout only after every page passes.
See README.md for the input URLs and paths.
"""

import hashlib
import json
import sqlite3
import struct
import sys
from contextlib import closing
from itertools import groupby
from pathlib import Path

PAGES = range(1, 605)
AYAH_COUNT = 6236
FIRST_GLYPH = 0xFC41
PALETTE_SIZE = 16
# The cmap format all these fonts have: runs of characters, each with the distance to its glyphs.
SEGMENT_MAPPING = 4

# The palette indices of what the key lets the reader focus on, in its order (native TajweedFocus). «كل المدود» comes
# first and counts a word with two madds once, so it is not the sum of the four after it.
RULE_SLOTS = [{3, 4, 5, 9}, {5}, {4}, {9}, {3}, {6}, {8}, {7}, {1, 2, 15}]

# The pack separates بعد ما and إل ياسين where the API returns one word with two glyphs.
SPLIT_AT = {"2:181": 2, "8:6": 3, "13:37": 7, "37:130": 2}


def table(font: bytes, name: bytes) -> tuple[int, int]:
    """The start and the length of a table, from the sfnt directory."""
    count = struct.unpack_from(">H", font, 4)[0]
    for index in range(count):
        tag, _, start, length = struct.unpack_from(">4sIII", font, 12 + index * 16)
        if tag == name and start + length <= len(font):
            return start, length
    raise ValueError(f"No {name.decode()} table")


def palette_offset(font: bytes) -> int:
    """Locate the first BGRA record using the CPAL header."""
    start, length = table(font, b"CPAL")
    _, size, _, _, offset, first = struct.unpack_from(">HHHHIH", font, start)
    if size != PALETTE_SIZE or first or offset + size * 4 > length:
        raise ValueError("Unexpected QCF palette")
    return start + offset


def character_glyphs(font: bytes) -> dict[int, int]:
    """The glyph of each character, from the font's Windows Unicode cmap (format 4)."""
    start, _ = table(font, b"cmap")
    for index in range(struct.unpack_from(">H", font, start + 2)[0]):
        platform, encoding, offset = struct.unpack_from(">HHI", font, start + 4 + index * 8)
        if (platform, encoding) == (3, 1):
            break
    else:
        raise ValueError("No Unicode cmap")
    at = start + offset
    if struct.unpack_from(">H", font, at)[0] != SEGMENT_MAPPING:
        raise ValueError("Unexpected cmap format")
    double = struct.unpack_from(">H", font, at + 6)[0]
    segments = f">{double // 2}H"
    ends, firsts, deltas, ranges = (
        struct.unpack_from(segments, font, at + skip) for skip in (14, 16 + double, 16 + 2 * double, 16 + 3 * double)
    )
    glyphs = {}
    for i, (first, end, delta, skip) in enumerate(zip(firsts, ends, deltas, ranges, strict=True)):
        for code in range(first, end + 1):
            glyph = code
            if skip:
                glyph = struct.unpack_from(">H", font, at + 16 + 3 * double + 2 * i + skip + 2 * (code - first))[0]
                if glyph == 0:
                    continue
            glyphs[code] = (glyph + delta) % 0x10000
    return glyphs


def glyph_slots(font: bytes) -> dict[int, set[int]]:
    """The palette indices each glyph is drawn with, from the COLR table (version 0)."""
    start, _ = table(font, b"COLR")
    version, count, bases, layers, _ = struct.unpack_from(">HHIIH", font, start)
    if version:
        raise ValueError("Unexpected COLR version")
    slots = {}
    for index in range(count):
        glyph, first, size = struct.unpack_from(">HHH", font, start + bases + index * 6)
        slots[glyph] = {
            struct.unpack_from(">H", font, start + layers + layer * 4 + 2)[0] for layer in range(first, first + size)
        }
    return slots


def rule_words(font: bytes, runs: str) -> list[int]:
    """How many of the page's words have each of RULE_SLOTS.

    Each glyph of [runs] is a word, or the pause sign after one or the quarter sign before it, all in ink.
    """
    glyphs, slots = character_glyphs(font), glyph_slots(font)
    code = FIRST_GLYPH
    words = []
    for run in runs.replace("+", ",+,").split(","):
        if run == "+":
            code += 1
        elif run:
            words += [slots[glyphs[code + i]] for i in range(int(run))]
            code += int(run)
    return [sum(bool(word & rule) for word in words) for rule in RULE_SLOTS]


def read_verses(source: Path) -> dict:
    # The endpoint's page boundaries sometimes differ from the words' v2 pages. Rejoin by ayah first.
    verses = {}
    for page in PAGES:
        data = json.loads((source / "pages" / f"{page}.json").read_bytes())
        for verse in data["verses"]:
            verses[verse["verse_key"]] = verse["words"]
    if len(verses) != AYAH_COUNT:
        raise ValueError("Incomplete set of ayahs")
    return verses


def word_codes(key: str, words: list, page: int) -> list[str]:
    if any(w["page_number"] != page for w in words) or words[-1]["char_type_name"] != "end":
        raise ValueError(f"Unexpected page or missing marker at {key}")
    codes = [w["code_v2"].replace(" ", "") for w in words]
    if key in SPLIT_AT:
        index = SPLIT_AT[key]
        codes[index : index + 1] = list(codes[index])
    if key == "15:7":  # The pack gives لو ما a single tap box.
        codes[:2] = ["".join(codes[:2])]
    return codes


def page_runs(db: sqlite3.Connection, verses: dict, page: int) -> str:
    lines = [""] * 15
    glyph = FIRST_GLYPH
    for key, end in db.execute("SELECT ayah_key, line FROM ayah_marker WHERE page=? ORDER BY ayah_key", (page,)):
        surah, ayah = divmod(key, 1000)
        ref = f"{surah}:{ayah}"
        codes = word_codes(ref, verses[ref], page)
        for code in codes:
            for char in code:
                if ord(char) != glyph:
                    raise ValueError(f"Unexpected glyph on page {page} at {ref}")
                glyph += 1
        marker = codes.pop()
        # The unnumbered opening basmala keeps its line image. Al-Fatiha's basmala is ayah 1.
        rows = db.execute(
            """SELECT line FROM word_box JOIN page_line USING (page, line)
               WHERE page=? AND surah=? AND ayah=? AND (type != 2 OR page=1) ORDER BY line, pos""",
            (page, surah, ayah),
        )
        slots = [row[0] for row in rows]
        if len(marker) != 1 or len(slots) != len(codes) or slots[-1] != end:
            raise ValueError(f"Word boxes or marker do not match {ref}")
        for line, group in groupby(zip(slots, codes, strict=True), key=lambda pair: pair[0]):
            lines[line - 1] += str(sum(len(code) for _, code in group))
        lines[end - 1] += "+"
    return ",".join(line or "0" for line in lines)


def build(source: Path, database: Path, words: bool = False) -> str:
    verses = read_verses(source)
    rows = []
    with closing(sqlite3.connect(f"{database.as_uri()}?mode=ro", uri=True)) as db:
        for page in PAGES:
            font = (source / "fonts" / f"{page}.ttf").read_bytes()
            runs = page_runs(db, verses, page)
            if words:
                rows.append(" ".join(map(str, [page, *rule_words(font, runs)])))
            else:
                rows.append(f"{page} {hashlib.sha256(font).hexdigest()} {palette_offset(font)} {runs}")
    return "\n".join(rows)


if __name__ == "__main__":
    print(build(Path(sys.argv[1]), Path(sys.argv[2]).resolve(), words="--words" in sys.argv[3:]))
