"""Rebuild the native QCF 4 index from local Quran Foundation responses and the existing pack.

The index contains no font outlines or verse text. Print to stdout only after every page passes.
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

# The pack separates بعد ما and إل ياسين where the API returns one word with two glyphs.
SPLIT_AT = {"2:181": 2, "8:6": 3, "13:37": 7, "37:130": 2}


def palette_offset(font: bytes) -> int:
    """Locate the first BGRA record using the sfnt directory and CPAL header."""
    count = struct.unpack_from(">H", font, 4)[0]
    for index in range(count):
        tag, _, start, length = struct.unpack_from(">4sIII", font, 12 + index * 16)
        if tag == b"CPAL":
            _, size, _, _, offset, first = struct.unpack_from(">HHHHIH", font, start)
            if size != PALETTE_SIZE or first or offset + size * 4 > length or start + length > len(font):
                raise ValueError("Unexpected QCF palette")
            return start + offset
    raise ValueError("No CPAL table")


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


def build(source: Path, database: Path) -> str:
    verses = read_verses(source)
    rows = []
    with closing(sqlite3.connect(f"{database.as_uri()}?mode=ro", uri=True)) as db:
        for page in PAGES:
            font = (source / "fonts" / f"{page}.ttf").read_bytes()
            digest = hashlib.sha256(font).hexdigest()
            rows.append(f"{page} {digest} {palette_offset(font)} {page_runs(db, verses, page)}")
    return "\n".join(rows)


if __name__ == "__main__":
    print(build(Path(sys.argv[1]), Path(sys.argv[2]).resolve()))
