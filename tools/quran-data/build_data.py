#!/usr/bin/env python3
"""Build the offline data pack of the Quran app.

The pack combines two sources whose owners allowed us to reuse their data:

* the Surah app (com.surahapp) database: ayah and word texts, word-by-word study, tafsirs, surah study, page
  benefits, quarters and the word tap boxes of its mushaf layout;
* the Ayah app (com.ayah): the mushaf line images and frames (from its APK) and the page geometry of the
  1441 AH edition (from an export of its `quran.realm`, see `realm/README.md`).

Output, under `<out>/quran-data/`:

    manifest.json                schema version, build time, size + sha256 of every file but the line images
    quran-core.db                schema/core.sql
    quran-study.db               schema/study.sql
    lines/{page}/{line}.png      byte-identical copies of the Ayah line images (empty line slots skipped)
    ornaments/{name}[_night].png frames drawn around markers, surah titles and page numbers, and the bookmark badge
    ornaments/chapter_header[_night].webp  the web reader's copies of the surah frame, same pixels as the PNGs
    fonts/{name}.ttf             quran_numbers, quran_titles (Ayah app), Hafs_18 (Surah app)

Every count and cross-source consistency rule is checked; any failed check aborts the build with exit
status 1 and leaves the previous pack untouched (the pack is assembled in a temporary directory first).

Python 3.11+, the standard library and Pillow (for the WebP frames). Run it isolated from the user's environment:

    python3 -I tools/quran-data/build_data.py [--out build/quran-pack] [input overrides, see --help]

Set SOURCE_DATE_EPOCH to make `built_at`, and so the database bytes, reproducible.
"""

from __future__ import annotations

import argparse
import collections
import datetime
import hashlib
import json
import os
import re
import shutil
import sqlite3
import subprocess
import sys
import time
import zipfile
from contextlib import ExitStack, closing
from dataclasses import dataclass
from pathlib import Path

SCHEMA_VERSION = 2
MUSHAF = "madani-1441"

REPO_ROOT = Path(__file__).resolve().parents[2]
TOOL_DIR = Path(__file__).resolve().parent

# The source files live in git-ignored folders (surahapp-re/, ayahapp-re/) of a "research dir": the
# --research-dir option, else $QURAN_RESEARCH_DIR, else the main checkout of this repository (so a build from a
# git worktree finds the folders of the main checkout).
RESEARCH_DIR_ENV = "QURAN_RESEARCH_DIR"
RESEARCH_INPUTS = {
    "surah_db": "surahapp-re/01-database/surah_app_v34_decoded.db",
    "hafs_font": "surahapp-re/03-assets/fonts/Hafs_18.ttf",
    "ayah_apk": "ayahapp-re/00-original/apk/base.apk",
    "ayah_split_apk": "ayahapp-re/00-original/apk/split_config.xxhdpi.apk",
    "realm_dump": "ayahapp-re/04-realm/ayah_realm_dump.json",
}

DEFAULTS = {
    "surahs_kt": REPO_ROOT / "shared/core/src/commonMain/kotlin/Surahs.kt",
    "out": REPO_ROOT / "build/quran-pack",
}

PAGES = 604
LINES_PER_PAGE = 15
AYAHS = 6236
SURAHS = 114
WORDS = 77436
BASMALA_WORDS = 4  # the basmala printed at the top of Al-Baqarah: words 2:1:1..4
STUDY_ROWS = WORDS - BASMALA_WORDS  # 77432: the study tables have no rows for those four words
PAGE_BENEFITS = 2212  # الفوائد of mokhtasar_fawaed, 2 to 6 per page
QUARTERS = 240
JUZ = 30
SAJDAHS = 15
EMPTY_LINES = 14  # pages 1 and 2, lines 1, 2, 3, 5, 13, 14, 15
EMPTY_LINE_MAX_BYTES = 148  # the fully transparent line image of the Ayah APK
SQLITE_PAGE_SIZE = 4096  # PRAGMA page_size of schema/core.sql and schema/study.sql

# Surah layout x positions are percentages of the page's inner width; the line images are 1080 px wide in
# Surah's own geometry. See spec 01 §3.5.
SURAH_LINE_WIDTH_PX = 1080

# Ayah draws ayah numbers with glyph U+E900 + ayah - 1 of quran_numbers.ttf.
AYAH_NUMBER_GLYPH_BASE = 0xE900

LINE_HEADER, LINE_BASMALA, LINE_TEXT = 1, 2, 3

# Word boxes may stick out of their ayah's highlight by this much (fraction of the line width) before
# they count as a mismatch: neighbouring Surah boxes overlap by a few pixels by design.
WORD_BOX_TOLERANCE = 0.005
MAX_WORD_BOX_MISMATCH_RATE = 0.005
MAX_MARKER_MEAN_ERROR = 0.002

WORD_AUDIO_BASE = "https://resources.surahpedia.com/"
WORD_AUDIO_PATTERN = "Word_by-Word/{surah}/{surah:03d}{ayah:03d}{word:03d}.mp3"


@dataclass(frozen=True)
class TafsirBook:
    book: int
    slug: str
    name_ar: str
    author_ar: str
    table: str  # source table in the Surah DB
    column: str


TAFSIR_BOOKS = (
    TafsirBook(1, "mokhtasar", "المختصر في التفسير", "مركز تفسير للدراسات القرآنية", "QuranTafseer", "Mukhtasarar"),
    TafsirBook(2, "moyassar", "التفسير الميسر", "نخبة من العلماء", "tafsir_moyassar", "tafsir"),
    TafsirBook(3, "saadi", "تفسير السعدي", "عبد الرحمن بن ناصر السعدي", "tafsir_saadi", "tafsir"),
    TafsirBook(4, "baghawy", "تفسير البغوي", "الحسين بن مسعود البغوي", "tafsir_baghawy", "tafsir"),
    TafsirBook(5, "katheer", "تفسير ابن كثير", "إسماعيل بن عمر بن كثير", "tafsir_katheer", "tafsir"),
    TafsirBook(6, "tabary", "تفسير الطبري", "محمد بن جرير الطبري", "tafsir_tabary", "tafsir"),
)

ORNAMENTS = (
    "verse_marker",
    "chapter_header",
    "page_marker",
    "quarter_marker_left",
    "quarter_marker_right",
    # The marker of a bookmarked ayah (spec 01 §3.3): this frame in light mode, the bookmark symbol tinted with the
    # bookmark colour on top. Both exist in the day folder only; dark mode draws verse_marker_night under the symbol.
    "verse_marker_outline",
    "verse_marker_bookmark_symbol",
)
# The frames the web reader loads as lossless WebP: the surah frame is the largest image a page that opens a surah
# draws, and WebP holds its exact pixels in less than half the bytes of the PNG. The phones keep the PNGs
# (mobile_pack.py leaves the WebP files out).
WEB_ORNAMENTS = ("chapter_header",)
ORNAMENT_DAY_DIR = "res/drawable-xxhdpi-v4"
ORNAMENT_NIGHT_DIR = "res/drawable-night-xxhdpi-v8"
# Fonts of the Ayah APK's assets/ folder.
APK_FONTS = ("quran_numbers.ttf", "quran_titles.ttf")
# KFGQPC HAFS Uthmanic Script v0.18 of the Surah app: Unicode Quran text outside the page images. It covers every
# code point of the uthmani texts and draws a run of Arabic-Indic digits as the ayah-end medallion.
HAFS_FONT = "Hafs_18.ttf"

# QuranNajm disagrees with itself for two quarters: its najmStart and FirstAyahNoOfRub3 columns name different
# ayahs. The rub' el-hizb sign (۞) that opens every quarter not starting a surah settles which one is right, and
# build_core checks that sign for every quarter. Each override names the source value it replaces, so a corrected
# source fails the build instead of being overridden silently.
#   quarter: {column: (source value, corrected value)}
QUARTER_START_OVERRIDES: dict[int, dict[str, tuple[object, object]]] = {
    # najmStart 9:111 is right (۞ إِنَّ ٱللَّهَ ٱشۡتَرَىٰ); FirstAyahNoOfRub3 1345 is 9:110, one ayah early.
    82: {"FirstAyahNoOfRub3": (1345, 1346)},
    # FirstAyahNoOfRub3 3043 is right (26:111, ۞ قَالُوٓاْ أَنُؤۡمِنُ); najmStart 26:102 is on the same page, so
    # the page check cannot see it. The source word count (3) belongs to 26:102; 26:111 is shown whole.
    149: {"najmStart": ("26-102", "26-111"), "NoOfWordInPartOfStartingAyah": (3, 5)},
}
RUB_EL_HIZB = "۞"

HARAKAT = re.compile("[ؐ-ًؚ-ٰٟۖ-ۭـ]")
HAMZA_ALEFS = re.compile("[أإآ]")

# How the surah study tables say "none": «لا يوجد», "0", a lone "-", or a bar of tatweels (the most frequent word
# of 95 and 108, where no word repeats). Stored as NULL.
NO_VALUE = re.compile(r"لا يوجد|0|-|ـ+")
BENEFIT_BULLET = "•"


class CheckFailed(Exception):
    """A count or consistency rule does not hold; the pack would be wrong."""


def check(condition: bool, message: str) -> None:
    if not condition:
        raise CheckFailed(message)


class Report:
    """Collects the results of the checks so the build ends with one readable summary."""

    def __init__(self) -> None:
        self.lines: list[str] = []

    def ok(self, name: str, value: object) -> None:
        self.lines.append(f"  ok  {name}: {value}")

    def print(self) -> None:
        print("checks:")
        print("\n".join(self.lines))


# ----------------------------------------------------------------------------------------------- pure helpers


def ayah_key(surah: int, ayah: int) -> int:
    return surah * 1000 + ayah


def word_key(surah: int, ayah: int, word: int) -> int:
    return surah * 1_000_000 + ayah * 1000 + word


def normalize(plain: str) -> str:
    """The Surah DB's own `normalizedText` rule (verified on all 6,236 ayahs): only أ إ آ become ا."""
    return HAMZA_ALEFS.sub("ا", plain)


def strip_harakat(text: str) -> str:
    """Plain spelling for the few words whose `wordWithOutHaraqah` is missing in the source."""
    return HARAKAT.sub("", text).replace("ٱ", "ا")


def inner_to_line_fraction(percent: float, pad_left: int, pad_right: int) -> float:
    """Re-bases a Surah layout x (percent of the page's inner width) onto the full line image (0 = left)."""
    inner = SURAH_LINE_WIDTH_PX - pad_left - pad_right
    return (pad_left + percent / 100 * inner) / SURAH_LINE_WIDTH_PX


def fraction(value: float) -> float:
    """Stores fractions with 6 decimals (1/1000 px on a 1440 px image) instead of float32 noise."""
    return round(value, 6)


def assign_rect_pages(start_page: int, lines: list[int]) -> list[int]:
    """Pages of an ayah's highlight rects, given in reading order with only their line numbers.

    The realm stores the page where the ayah starts and 0-based lines; an ayah that continues on the next
    page shows up as the line number going down.
    """
    pages, page, previous = [], start_page, -1
    for line in lines:
        if line < previous:
            page += 1
        pages.append(page)
        previous = line
    return pages


def quarter_number(hizb: int, quarter_in_hizb: int) -> int:
    """1..240 from the hizb (1..60) and the quarter inside it (1..4)."""
    return (hizb - 1) * 4 + quarter_in_hizb


def opening_words(uthmani: str, count: int) -> str:
    """The first [count] words of an ayah, without the rub' el-hizb sign some ayahs start with."""
    tokens = uthmani.split()
    if tokens and tokens[0] == "۞":
        tokens = tokens[1:]
    check(0 < count <= len(tokens), f"cannot take {count} words of {uthmani!r}")
    return " ".join(tokens[:count])


def apply_overrides(
    row: dict[str, object], overrides: dict[str, tuple[object, object]], where: str
) -> dict[str, object]:
    """[row] with each overridden column replaced, after checking that the source still has the known bad value."""
    fixed = dict(row)
    for column, (source, corrected) in overrides.items():
        check(row[column] == source, f"{where}: {column} is {row[column]!r}, not {source!r}; drop the override")
        fixed[column] = corrected
    return fixed


def study_text(text: str | None) -> str | None:
    """A surah study text or value with LF line ends, or None when the source has none (see NO_VALUE).

    Everything else is kept as is: the app parses the markup ({…}, ¬…¥ footnotes, *…* headings, _…_).
    """
    if text is None:
        return None
    text = text.replace("\r\n", "\n").replace("\r", "\n").strip()
    return None if not text or NO_VALUE.fullmatch(text) else text


def study_count(value: int | None) -> int | None:
    """A surah statistic count; 0 means the source has none, like "0" in its text columns."""
    check(value is None or isinstance(value, int), f"surah statistic is not a number: {value!r}")
    return value or None


def benefit_text(content: str) -> str:
    """A الفائدة of mokhtasar_fawaed without its leading bullet and surrounding whitespace."""
    text = content.replace("\r\n", "\n").replace("\r", "\n").strip()
    check(text.startswith(BENEFIT_BULLET), f"page benefit without its bullet: {content[:40]!r}")
    text = text.removeprefix(BENEFIT_BULLET).strip()
    check(bool(text), "empty page benefit")
    return text


def word_stat(value: int | str, root: str, where: str) -> int | None:
    """A `word_statistics` count, or None for the root counts of a word with two roots.

    For those words (root «أم/ما») the source lists one count per root («أم: 137، ما: 2591»).
    """
    if isinstance(value, int):
        return value
    check(isinstance(value, str), f"word_statistics {where}: count missing")
    check("/" in root and "،" in value, f"word_statistics {where}: {value!r} is not a number (root {root!r})")
    return None


def parse_transliterations(surahs_kt: str) -> dict[int, str]:
    """`nameTransliterated` of every `SurahInfo(...)` in shared/core Surahs.kt (one source of truth)."""
    names = {int(n): name for n, name in re.findall(r'SurahInfo\(\s*(\d+),\s*"[^"]*",\s*"([^"]+)"', surahs_kt)}
    check(sorted(names) == list(range(1, SURAHS + 1)), f"Surahs.kt: expected 114 surahs, found {len(names)}")
    return names


# ----------------------------------------------------------------------------------------------- sources


class Sources:
    """Read-only access to every input."""

    def __init__(self, args: argparse.Namespace, stack: ExitStack) -> None:
        for name in (*RESEARCH_INPUTS, "surahs_kt"):
            path = getattr(args, name)
            hint = (
                f" (set --research-dir or {RESEARCH_DIR_ENV} to the folder holding surahapp-re/ and ayahapp-re/)"
                if name in RESEARCH_INPUTS
                else ""
            )
            check(Path(path).is_file(), f"input not found: --{name.replace('_', '-')} {path}{hint}")
        self.hafs_font = Path(args.hafs_font)
        uri = Path(args.surah_db).resolve().as_uri()
        self.db = stack.enter_context(closing(sqlite3.connect(f"{uri}?immutable=1", uri=True)))
        self.realm = json.loads(Path(args.realm_dump).read_text(encoding="utf-8"))
        self.apk = stack.enter_context(zipfile.ZipFile(args.ayah_apk))
        self.split_apk = stack.enter_context(zipfile.ZipFile(args.ayah_split_apk))
        self.transliterations = parse_transliterations(Path(args.surahs_kt).read_text(encoding="utf-8"))

    def rows(self, sql: str, *params: object) -> list[tuple]:
        return self.db.execute(sql, params).fetchall()


# ----------------------------------------------------------------------------------------------- core.db


@dataclass
class Core:
    """Rows of quran-core.db, keyed as in schema/core.sql."""

    surah: list[tuple]
    juz: list[tuple]
    quarter: list[tuple]
    page: list[tuple]
    page_line: list[tuple]
    word_box: list[tuple]
    ayah: list[tuple]
    ayah_rect: list[tuple]
    ayah_marker: list[tuple]
    surah_header: list[tuple]
    sajdah: list[tuple]


def build_core(src: Sources, empty_lines: set[tuple[int, int]], report: Report) -> Core:
    realm = src.realm
    verses = {(v["s"], v["a"]): v for v in realm["verses"]}
    check(len(verses) == AYAHS, f"realm verses: {len(verses)}")
    pads = {p: (left, right) for p, left, right in src.rows("SELECT pageNo, lPad, rPad FROM linePaddingLR")}
    check(sorted(pads) == list(range(1, PAGES + 1)), "linePaddingLR must cover every page")

    # Surah layout items: (page, line) of every word and ayah-end marker, plus the word boxes.
    layout = src.rows(
        "SELECT pageNo, lineNo, wordPos, surahNo, ayahNo, wordNo, x1, x2 FROM WordCoordinateDecoded "
        "ORDER BY pageNo, lineNo, wordPos"
    )
    word_pages: dict[tuple[int, int], set[int]] = collections.defaultdict(set)
    ayah_end: dict[tuple[int, int], tuple[int, int, float]] = {}
    header_items: dict[int, tuple[int, int]] = {}
    used_lines: set[tuple[int, int]] = set()
    words: list[tuple] = []
    for page, line, _pos, s, a, w, x1, x2 in layout:
        used_lines.add((page, line))
        check(x1 > x2, f"layout x1 <= x2 at {page}/{line} {s}:{a}:{w}")
        if a == -1:
            header_items[s] = (page, line)
        elif a > 0 and w == 0:
            centre = (inner_to_line_fraction(x1, *pads[page]) + inner_to_line_fraction(x2, *pads[page])) / 2
            ayah_end[(s, a)] = (page, line, centre)
        elif a > 0:
            word_pages[(s, a)].add(page)
            words.append((page, line, s, a, w, x1, x2))
    check(len(words) == WORDS, f"layout words: {len(words)}")
    check(len(ayah_end) == AYAHS, f"layout ayah-end markers: {len(ayah_end)}")
    check(len(header_items) == SURAHS, f"layout surah headers: {len(header_items)}")
    check(
        empty_lines == {(p, ln) for p in range(1, PAGES + 1) for ln in range(1, 16)} - used_lines,
        "empty line images must be exactly the line slots without layout items",
    )

    # word_box: dense right-to-left position among the words of each line.
    word_box, pos_in_line = [], collections.Counter()
    for page, line, s, a, w, x1, x2 in words:
        pos_in_line[(page, line)] += 1
        left = inner_to_line_fraction(x2, *pads[page])
        right = inner_to_line_fraction(x1, *pads[page])
        check(0 <= left < right <= 1, f"word box out of the line at {s}:{a}:{w}")
        word_box.append((page, line, pos_in_line[(page, line)], s, a, w, fraction(left), fraction(right)))
    report.ok("word_box rows", len(word_box))

    # Quarters (QuranNajm) define ayah.quarter / ayah.juz; titles and the page that shows them come from the realm.
    quarter_titles = {q["id"] + 1: q for q in realm["quarters"]}
    check(len(quarter_titles) == QUARTERS, "realm quarters")
    page_of_quarter_title = {}
    title_to_quarter = {q["ar"]: n for n, q in quarter_titles.items()}
    for p in realm["pages"]:
        if p["quarter1441"] is not None:
            page_of_quarter_title[title_to_quarter[p["quarter1441"]]] = p["n"]
    check(len(page_of_quarter_title) == QUARTERS, "every quarter must start on exactly one realm page")

    ayah_texts = {
        (s, a): (u, im, pl, nz)
        for s, a, u, im, pl, nz in src.rows(
            "SELECT surahNo, ayahNo, wordWithHaraqah, imlaee, wordWithOutHaraqah, normalizedText FROM QuranWordInfo "
            "WHERE ayahNo > 0 AND wordNo = 0"
        )
    }
    check(len(ayah_texts) == AYAHS, f"ayah text rows: {len(ayah_texts)}")

    # Ayahs in mushaf order are numbered 1..6236, the numbering of QuranNajm.FirstAyahNoOfRub3.
    ayah_index = {key: i for i, key in enumerate(sorted(ayah_texts), start=1)}
    columns = (
        "najmNo",
        "juz",
        "hijbNo",
        "Rub3NoInHijb",
        "FirstAyahNoOfRub3",
        "NoOfWordInPartOfStartingAyah",
        "najmStart",
        "pageNo",
    )
    quarter, quarter_starts, overridden = [], [], set()
    for values in src.rows(f"SELECT {', '.join(columns)} FROM QuranNajm ORDER BY najmNo"):
        row = dict(zip(columns, values, strict=True))
        n = row["najmNo"]
        if n in QUARTER_START_OVERRIDES:
            row = apply_overrides(row, QUARTER_START_OVERRIDES[n], f"QuranNajm quarter {n}")
            overridden.add(n)
        juz, hizb, rub, page = row["juz"], row["hijbNo"], row["Rub3NoInHijb"], row["pageNo"]
        word_count = row["NoOfWordInPartOfStartingAyah"]
        s, a = map(int, row["najmStart"].split("-"))
        check(
            ayah_index[(s, a)] == row["FirstAyahNoOfRub3"],
            f"quarter {n}: najmStart {s}:{a} is ayah {ayah_index[(s, a)]}, "
            f"FirstAyahNoOfRub3 {row['FirstAyahNoOfRub3']}",
        )
        title = quarter_titles[n]
        check(n == quarter_number(hizb, rub), f"quarter {n} is hizb {hizb} quarter {rub}")
        check((title["hizb"], title["frac"] + 1) == (hizb, rub), f"realm title of quarter {n}")
        check(
            page == page_of_quarter_title[n] == verses[(s, a)]["p1441"],
            f"quarter {n} page: Surah {page}, realm footer {page_of_quarter_title[n]}",
        )
        start_text = opening_words(ayah_texts[(s, a)][0], word_count)
        quarter.append((n, juz, hizb, rub, title["ar"], s, a, page, start_text))
        quarter_starts.append((ayah_index[(s, a)], n, juz))
    check(len(quarter) == QUARTERS, f"quarters: {len(quarter)}")
    check(
        overridden == set(QUARTER_START_OVERRIDES),
        f"unused quarter overrides: {set(QUARTER_START_OVERRIDES) - overridden}",
    )
    # Every quarter that does not open a surah starts at the one ayah that carries the rub' el-hizb sign.
    signed = {key for key, texts in ayah_texts.items() if texts[0].startswith(RUB_EL_HIZB)}
    starts = {(q[5], q[6]) for q in quarter if q[6] != 1}
    check(
        signed == starts,
        f"۞ without a quarter: {sorted(signed - starts)}, quarter without ۞: {sorted(starts - signed)}",
    )
    report.ok("quarter starts", f"{len(starts)} carry ۞, {QUARTERS - len(starts)} open a surah")
    check(len({q[1] for q in quarter}) == JUZ, "juz count")

    part_numbers = {p["ar"]: p["n"] for p in realm["parts"]}
    first_quarter_of_juz: dict[int, tuple] = {}
    for q in quarter:
        first_quarter_of_juz.setdefault(q[1], q)
    juz = [(n, realm["parts"][n - 1]["ar"], q[5], q[6], q[7]) for n, q in sorted(first_quarter_of_juz.items())]
    check([p["n"] for p in realm["parts"]] == list(range(1, JUZ + 1)), "realm parts")

    # Ayahs, in mushaf order.
    sections = {}
    ayah, rects, markers = [], [], []
    for index, (s, a) in enumerate(sorted(ayah_texts), start=1):
        v = verses[(s, a)]
        uthmani, imlaei, plain, normalized = ayah_texts[(s, a)]
        check(normalize(plain) == normalized, f"normalizedText rule broken at {s}:{a}")
        check(v["section"] is not None, f"{s}:{a} has no section")
        page = v["p1441"]
        check(page == min(word_pages[(s, a)]), f"{s}:{a} starts on realm page {page}, Surah {min(word_pages[(s, a)])}")
        _, q, j = max(t for t in quarter_starts if t[0] <= index)
        ayah.append((ayah_key(s, a), s, a, index, page, j, q, v["section"], uthmani, imlaei, plain, normalized))
        sections[(s, a)] = v["section"]

        lines = [h["line"] for h in v["h1441"]]
        check(lines, f"{s}:{a} has no highlight rects")
        rect_pages = assign_rect_pages(page, lines)
        for rect, rect_page in zip(v["h1441"], rect_pages, strict=True):
            check(rect_page in word_pages[(s, a)], f"rect of {s}:{a} lands on page {rect_page} without its words")
            check(0 <= rect["l"] < rect["r"] <= 1, f"rect of {s}:{a} is not inside the line")
            rects.append((rect_page, rect["line"] + 1, ayah_key(s, a), fraction(rect["l"]), fraction(rect["r"])))

        # The marker ends the ayah: it sits on the last rect's line, where Surah has its ayah-end item.
        m = v["m1441"]
        marker_page, marker_line = rect_pages[-1], m["line"] + 1
        check(marker_line == lines[-1] + 1, f"marker of {s}:{a} is not on its last highlighted line")
        check(
            ayah_end[(s, a)][:2] == (marker_page, marker_line),
            f"marker of {s}:{a}: realm {marker_page}/{marker_line}, Surah {ayah_end[(s, a)][:2]}",
        )
        check(m["cps"] == [f"{AYAH_NUMBER_GLYPH_BASE + a - 1:x}"], f"marker glyph of {s}:{a}")
        markers.append((ayah_key(s, a), marker_page, marker_line, fraction(m["cx"]), fraction(m["cy"])))
    check(len(ayah) == AYAHS, f"ayahs: {len(ayah)}")
    check(len({r[:3] for r in rects}) == len(rects), "duplicate (page, line, ayah) rect")
    report.ok("ayah_rect rows", len(rects))
    report.ok("topic sections", f"{len(set(sections.values()))} sections over {len(sections)} ayahs")

    marker_errors = sorted(abs(ayah_end[(s, a)][2] - verses[(s, a)]["m1441"]["cx"]) for s, a in ayah_texts)
    mean_error = sum(marker_errors) / len(marker_errors)
    check(mean_error <= MAX_MARKER_MEAN_ERROR, f"Surah markers are {mean_error:.4f} off the realm markers")
    report.ok(
        "marker x, Surah layout vs Ayah realm",
        f"mean {mean_error:.5f}, p99 {marker_errors[int(len(marker_errors) * 0.99)]:.5f}, "
        f"max {marker_errors[-1]:.5f} of the line width",
    )

    verify_word_boxes(word_box, rects, report)

    # Surah headers (realm frames) must sit on Surah's header lines.
    line_types = {r[0]: r[1:] for r in src.rows("SELECT * FROM pageLineInfo")}
    check(sorted(line_types) == list(range(1, PAGES + 1)), "pageLineInfo pages")
    headers = []
    for h in realm["chapterHeaders"]["1441"]:
        page, line = h["page"], h["line"] + 1
        check((page, line) == header_items[h["s"]], f"surah {h['s']} header: realm {page}/{line}")
        check(line_types[page][line - 1] == LINE_HEADER, f"surah {h['s']} header line type")
        headers.append((h["s"], page, line, fraction(h["cy"])))
    check(sorted(h[0] for h in headers) == list(range(1, SURAHS + 1)), "surah headers")

    page_line = [
        (p, ln, line_types[p][ln - 1], int((p, ln) in empty_lines))
        for p in range(1, PAGES + 1)
        for ln in range(1, LINES_PER_PAGE + 1)
    ]
    check({r[2] for r in page_line} == {LINE_HEADER, LINE_BASMALA, LINE_TEXT}, "line types")

    # Pages: header data from the realm, first/last ayah from the ayahs that start on the page.
    ayahs_on_page: dict[int, list[tuple[int, int]]] = collections.defaultdict(list)
    for r in ayah:
        ayahs_on_page[r[4]].append((r[1], r[2]))
    page_matrix = {  # rows 605..610 belong to a 610-page numbering
        r[0]: r[1:]
        for r in src.rows(
            "SELECT pageNo, startSurahNo, startAyahNo, endSurahNo, endAyahNo FROM PageMatrix WHERE pageNo <= ?", PAGES
        )
    }
    header_juz = {r[0]: r[1] for r in src.rows("SELECT pageNo, juzNo FROM page_header_matrix")}
    rect_pages = {r[0] for r in rects}
    page = []
    for p in realm["pages"]:
        n = p["n"]
        first, last = min(ayahs_on_page[n]), max(ayahs_on_page[n])
        fs, fa, ls, la = page_matrix[n]
        check((fs, max(fa, 1), ls, la) == (*first, *last), f"page {n} ayah range vs PageMatrix")
        check(n in rect_pages, f"page {n} has no ayah rect")
        check(p["isRight"] == (n % 2 == 1), f"page {n} side")
        juz_number = part_numbers[p["part1441"]]
        check(juz_number == header_juz[n], f"page {n} juz: realm {juz_number}, Surah {header_juz[n]}")
        starting_quarter = title_to_quarter[p["quarter1441"]] if p["quarter1441"] else None
        header_surahs = ",".join(str(s) for s in p["chapters1441"])
        page.append((n, juz_number, starting_quarter, int(p["isRight"]), header_surahs, *first, *last))
    check([r[0] for r in page] == list(range(1, PAGES + 1)), "realm pages")

    # Surahs.
    matrix = {r[0]: r[1:] for r in src.rows("SELECT surahNo, startPageNo, endPageNo, totalAyah FROM SurahMatrix")}
    stats = {r[0]: r[1:] for r in src.rows("SELECT surahNo, makkiMadani, revelationSeq FROM surah_stats")}
    ayah_pages: dict[int, list[int]] = collections.defaultdict(list)
    for r in ayah:
        ayah_pages[r[1]].append(r[4])
    surah = []
    for c in realm["chapters"]:
        n = c["n"]
        start_page, end_page, ayah_count = matrix[n]
        place, order = stats[n]
        check(ayah_count == len(ayah_pages[n]), f"surah {n} ayah count")
        check((start_page, end_page) == (min(ayah_pages[n]), max(ayah_pages[n])), f"surah {n} pages")
        check(len(c["cps"]) == 1, f"surah {n} title glyph")
        revelation = {"مكية": 0, "مدنية": 1}[place.strip()]
        surah.append(
            (
                n,
                c["ar"],
                src.transliterations[n],
                revelation,
                order,
                ayah_count,
                start_page,
                end_page,
                int(c["cps"][0], 16),
            )
        )
    check([r[0] for r in surah] == list(range(1, SURAHS + 1)), "realm chapters")

    start_page = {(r[1], r[2]): r[4] for r in ayah}
    sajdah = []
    for n, s, a, p in src.rows("SELECT sajdahNo, surahNo, ayahNo, pageNo FROM sajdah_info ORDER BY sajdahNo"):
        check(start_page[(s, a)] == p, f"sajdah {n} page")
        sajdah.append((n, s, a, p))
    check(len(sajdah) == SAJDAHS, f"sajdahs: {len(sajdah)}")

    return Core(surah, juz, quarter, page, page_line, word_box, ayah, rects, markers, headers, sajdah)


def verify_word_boxes(word_box: list[tuple], rects: list[tuple], report: Report) -> None:
    """Every word must lie inside its ayah's highlight on the same page and line.

    This proves the inner-width correction of the Surah boxes: with raw percentages about 1.5 % of the words
    stick out of their ayah. The basmala words 1..4 of 2:1 sit on the basmala line, which Ayah does not
    highlight as part of 2:1, so they are skipped.
    """
    segments: dict[tuple[int, int, int], list[tuple[float, float]]] = collections.defaultdict(list)
    for page, line, key, left, right in rects:
        segments[(page, line, key)].append((left, right))
    checked = centre_outside = beyond_tolerance = 0
    worst = 0.0
    for page, line, _pos, s, a, w, left, right in word_box:
        if (s, a) == (2, 1) and w <= BASMALA_WORDS:
            continue
        checked += 1
        spans = segments.get((page, line, ayah_key(s, a)), [])
        centre = (left + right) / 2
        if not any(lo <= centre <= hi for lo, hi in spans):
            centre_outside += 1
        excess = min((max(lo - left, right - hi, 0.0) for lo, hi in spans), default=1.0)
        worst = max(worst, excess)
        if excess > WORD_BOX_TOLERANCE:
            beyond_tolerance += 1
    rate = beyond_tolerance / checked
    check(centre_outside == 0, f"{centre_outside} word centres fall outside their ayah's highlight")
    check(rate <= MAX_WORD_BOX_MISMATCH_RATE, f"{beyond_tolerance} word boxes stick out of their ayah")
    report.ok(
        "word_box inside ayah_rect",
        f"{checked} words, centre outside 0, beyond ±{WORD_BOX_TOLERANCE} of the line width: "
        f"{beyond_tolerance} ({rate:.3%}), worst excess {worst:.4f}",
    )


# ----------------------------------------------------------------------------------------------- study.db


@dataclass
class Study:
    word_text: list[tuple]
    word: list[tuple]
    ayah_study: list[tuple]
    tafsir_book: list[tuple]
    tafsir: list[tuple]
    surah_study: list[tuple]
    page_benefit: list[tuple]


def by_word(src: Sources, table: str, column: str) -> dict[tuple[int, int, int], str]:
    rows = src.rows(f'SELECT surahNo, ayahNo, wordNo, "{column}" FROM "{table}"')
    result = {(s, a, w): v for s, a, w, v in rows}
    check(len(result) == len(rows), f"{table}: duplicate word keys")
    return result


def qiraat_by_word(src: Sources) -> dict[tuple[int, int, int], tuple[str, str]]:
    """`qeraat_info` keyed by word, repairing its one key collision.

    50:35:3 appears twice and 43:20:3 is missing. The later row (higher rowid) holds the imala note of «شَاءَ»,
    the text used for the other شاء words, so it is re-keyed to 43:20:3 «شَاءَ». Rows are physically out of
    order, so the join is always by key and the lower rowid keeps the duplicated key.
    """
    result: dict[tuple[int, int, int], tuple[str, str]] = {}
    for rowid, s, a, w, content, note in src.rows(
        "SELECT rowid, surahNo, ayahNo, wordNo, content, note FROM qeraat_info ORDER BY rowid"
    ):
        key = (s, a, w)
        if key in result:
            check(
                key == (50, 35, 3) and (43, 20, 3) not in result,
                f"unexpected qeraat_info duplicate {key} rowid {rowid}",
            )
            key = (43, 20, 3)
        result[key] = (content, note)
    return result


def build_study(src: Sources, ayah_keys: list[tuple[int, int]], report: Report) -> Study:
    meaning = by_word(src, "word_content_meaning", "meaning")
    irab = by_word(src, "word_content_irab", "irabMushakkal")
    sarf = by_word(src, "word_content_sarf", "sarf")
    rasm = by_word(src, "word_content_rasm", "rasm")
    location = by_word(src, "word_content_locations", "location")
    qiraat = qiraat_by_word(src)
    stats, compound_roots = {}, 0
    for s, a, w, text, stored_root, *counts in src.rows(
        "SELECT surahNo, ayahNo, wordNo, wordText, root, repeatitionCount, surahCountWithWord, ayahCountWithWord, "
        "sequenceInSimilarWords, rootRepeatitionCount, surahCountWithRoot, ayahCountWithRoot, sequenceInSimilarRoots "
        "FROM word_statistics"
    ):
        root = (stored_root or "").strip()
        check(root, f"word_statistics {s}:{a}:{w}: no root")
        values = tuple(word_stat(v, root, f"{s}:{a}:{w}") for v in counts)
        check(None not in values[:4], f"word_statistics {s}:{a}:{w}: word counts missing")
        check(values[4:].count(None) in (0, 4), f"word_statistics {s}:{a}:{w}: some root counts missing")
        compound_roots += values[4:] == (None,) * 4
        stats[(s, a, w)] = (text, root, *values)
    for name, table in (
        ("meaning", meaning),
        ("irab", irab),
        ("sarf", sarf),
        ("rasm", rasm),
        ("qiraat", qiraat),
        ("word_statistics", stats),
    ):
        check(len(table) == STUDY_ROWS, f"{name}: {len(table)} rows, expected {STUDY_ROWS}")

    pool: dict[str, int] = {}

    def text_id(body: str | None) -> int | None:
        if not body:
            return None
        return pool.setdefault(body, len(pool) + 1)

    words = []
    # The root is word_statistics.root, the root its counts belong to. QuranWordInfo.Root is a different analysis
    # (1:1:1 «سمو» there, «سمي» here) and is missing for 27,466 words.
    for index, s, a, w, text, stored_plain in src.rows(
        "SELECT id_w_a, surahNo, ayahNo, wordNo, wordWithHaraqah, wordWithOutHaraqah "
        "FROM QuranWordInfo WHERE ayahNo > 0 AND wordNo > 0 ORDER BY id_w_a"
    ):
        # 2:1 words 1..4 are the basmala printed at the top of Al-Baqarah; the study tables have no rows for
        # them, so they share the study data (statistics included, ranks excepted) of the identical basmala words
        # 1:1:1..4.
        study_key = (1, 1, w) if (s, a) == (2, 1) and w <= BASMALA_WORDS else (s, a, w)
        plain = stored_plain or strip_harakat(text)
        uthmani, root, *counts = stats[study_key]
        if study_key != (s, a, w):
            # The counts are about the word form and hold for the copy too; the ranks place 1:1's occurrence.
            word_rank_at, root_rank_at = 3, 7
            counts[word_rank_at] = counts[root_rank_at] = None
        content, note = qiraat[study_key]
        words.append(
            (
                word_key(s, a, w),
                index,
                s,
                a,
                w,
                text,
                uthmani,
                plain,
                normalize(plain),
                root,
                text_id(meaning[study_key]),
                text_id(irab[study_key]),
                text_id(sarf[study_key]),
                text_id(rasm[study_key]),
                text_id(content),
                text_id(note),
                location.get((s, a, w)) or None,
                *counts,
            )
        )
    check(len(words) == WORDS, f"words: {len(words)}")
    check([r[1] for r in words] == list(range(1, WORDS + 1)), "word_index must be 1..77436 in order")
    report.ok("word_text pool", f"{len(pool)} distinct texts for {WORDS} words")
    report.ok("word statistics", f"{compound_roots} words with two roots have no root counts")

    def by_ayah(table: str, column: str) -> dict[tuple[int, int], str]:
        rows = src.rows(f'SELECT surahNo, ayahNo, "{column}" FROM "{table}"')
        result = {(s, a): v for s, a, v in rows}
        check(len(result) == len(rows), f"{table}: duplicate ayah keys")
        return result

    irab_ayah = by_ayah("ayah_content_irab", "irabAyah1")
    nozool = by_ayah("ayah_content_nozool", "nozoolInfo")
    tajweed = by_ayah("ayah_content_tajweed", "tajweed")
    ayah_study = [
        (ayah_key(s, a), irab_ayah.get((s, a)) or None, nozool.get((s, a)) or None, tajweed.get((s, a)) or None)
        for s, a in ayah_keys
    ]

    tafsir = []
    for book in TAFSIR_BOOKS:
        surah_col, ayah_col = ("surahNo", "ayahNo") if book.table == "QuranTafseer" else ("sura", "aya")
        texts = {
            (s, a): t for s, a, t in src.rows(f'SELECT {surah_col}, {ayah_col}, "{book.column}" FROM "{book.table}"')
        }
        missing = [k for k in ayah_keys if not texts.get(k)]
        check(not missing, f"tafsir {book.slug}: no text for {len(missing)} ayahs, e.g. {missing[:3]}")
        tafsir.extend((ayah_key(s, a), book.book, texts[(s, a)]) for s, a in ayah_keys)
    tafsir.sort()

    books = [(b.book, b.slug, b.name_ar, b.author_ar) for b in TAFSIR_BOOKS]
    surah_study = build_surah_study(src, collections.Counter(s for s, _a in ayah_keys), report)
    page_benefit = build_page_benefits(src, report)
    return Study([(i, body) for body, i in pool.items()], words, ayah_study, books, tafsir, surah_study, page_benefit)


def build_surah_study(src: Sources, ayah_counts: dict[int, int], report: Report) -> list[tuple]:
    """علوم السورة (`surah_content`) and the surah statistics (`surah_stats`), one row per surah."""
    content = {
        r[0]: r[1:]
        for r in src.rows(
            "SELECT surahNo, surahNameInfo, surahNujoolInfo, surahFadael, surahGoals, surahAyahCount0, "
            "surahAyahCount1 FROM surah_content"
        )
    }
    stats = {
        r[0]: r[1:]
        for r in src.rows(
            "SELECT surahNo, revelationSeq, makkiMadani, surahClass, beginType, ayahCount, uniqueAyahCount, "
            "repeatedAyahs, wordCount, longestWord, mostFreqWord, charCount, charNotOccured, charOccuredInEveryAyah, "
            "mostFreqChar, haraqaCount, haraqaNotOccurred, haraqaOccuredInEveryAyah FROM surah_stats"
        )
    }
    surahs = list(range(1, SURAHS + 1))
    check(sorted(content) == surahs, f"surah_content: {len(content)} surahs")
    check(sorted(stats) == surahs, f"surah_stats: {len(stats)} surahs")
    check(sorted(r[0] for r in stats.values()) == surahs, "surah_stats: revelationSeq must be 1..114")

    rows, empty = [], 0
    for n in surahs:
        (
            order,
            period,
            length_class,
            opening,
            ayah_count,
            unique_ayahs,
            repeated,
            word_count,
            longest,
            frequent_words,
            letter_count,
            letters_missing,
            letters_every_ayah,
            frequent_letter,
            harakat_count,
            harakat_missing,
            harakat_every_ayah,
        ) = stats[n]
        check(ayah_count == ayah_counts[n], f"surah_stats {n}: {ayah_count} ayahs, the pack has {ayah_counts[n]}")
        check(period in ("مكية", "مدنية"), f"surah_stats {n}: makkiMadani {period!r}")
        texts = [study_text(t) for t in content[n]]
        row = (
            n,
            *texts,
            order,
            period,
            study_text(length_class),
            study_text(opening),
            ayah_count,
            study_count(unique_ayahs),
            study_text(repeated),
            study_count(word_count),
            study_text(longest),
            study_text(frequent_words),
            study_count(letter_count),
            study_text(letters_missing),
            study_text(letters_every_ayah),
            study_text(frequent_letter),
            study_count(harakat_count),
            study_text(harakat_missing),
            study_text(harakat_every_ayah),
        )
        empty += row.count(None)
        rows.append(row)
    report.ok("surah_study", f"{len(rows)} surahs, {empty} values NULL (the source has none)")
    return rows


def build_page_benefits(src: Sources, report: Report) -> list[tuple]:
    """الفوائد of `mokhtasar_fawaed`, numbered per page in source (rowid) order.

    The rows are grouped by page except two (pages 145 and 598), which follow a row of the next page; the rowid
    order is kept within each page.
    """
    position: collections.Counter[int] = collections.Counter()
    rows = []
    for page, content in src.rows("SELECT page, content FROM mokhtasar_fawaed ORDER BY rowid"):
        check(isinstance(page, int) and 1 <= page <= PAGES, f"mokhtasar_fawaed: page {page!r}")
        position[page] += 1
        rows.append((page, position[page], benefit_text(content)))
    check(len(rows) == PAGE_BENEFITS, f"mokhtasar_fawaed: {len(rows)} rows, expected {PAGE_BENEFITS}")
    check(sorted(position) == list(range(1, PAGES + 1)), f"page benefits on {len(position)} pages, expected {PAGES}")
    rows.sort()
    per_page = sorted(position.values())
    report.ok("page_benefit", f"{len(rows)} on {len(position)} pages, {per_page[0]}..{per_page[-1]} each")
    return rows


# ----------------------------------------------------------------------------------------------- writing


def write_db(
    path: Path, schema: Path, tables: Core | Study, meta: dict[str, str], counts: dict[str, int], report: Report
) -> None:
    """Write and compact the database, then reopen the finished file for independent verification."""
    with closing(sqlite3.connect(path)) as db:
        db.executescript(schema.read_text(encoding="utf-8"))
        db.execute("PRAGMA synchronous = OFF")
        with db:
            db.executemany("INSERT INTO meta(key, value) VALUES (?, ?)", sorted(meta.items()))
            for table, rows in vars(tables).items():
                placeholders = ",".join("?" * len(rows[0]))
                db.executemany(f"INSERT INTO {table} VALUES ({placeholders})", rows)
        db.execute("VACUUM")
    verify_db(path, schema, counts, report)


def verify_db(path: Path, schema: Path, counts: dict[str, int], report: Report) -> None:
    """The built file must have exactly the frozen schema, the expected counts and no constraint violations."""
    master = "SELECT type, name, tbl_name, sql FROM sqlite_master ORDER BY type, name"
    with closing(sqlite3.connect(":memory:")) as reference:
        reference.executescript(schema.read_text(encoding="utf-8"))
        expected_schema = reference.execute(master).fetchall()
    with closing(sqlite3.connect(f"{path.resolve().as_uri()}?mode=ro", uri=True)) as db:
        check(db.execute(master).fetchall() == expected_schema, f"{path.name}: schema differs")
        check(db.execute("PRAGMA page_size").fetchone()[0] == SQLITE_PAGE_SIZE, f"{path.name}: page size")
        check(db.execute("PRAGMA integrity_check").fetchone()[0] == "ok", f"{path.name}: integrity check")
        check(not db.execute("PRAGMA foreign_key_check").fetchall(), f"{path.name}: foreign key violations")
        for table, expected in counts.items():
            actual = db.execute(f"SELECT count(*) FROM {table}").fetchone()[0]
            check(actual == expected, f"{path.name}: {table} has {actual} rows, expected {expected}")
        for (table,) in db.execute("SELECT name FROM sqlite_master WHERE type = 'table'").fetchall():
            for _cid, column, _type, not_null, _default, _pk in db.execute(f"PRAGMA table_info({table})"):
                if not_null:
                    nulls = db.execute(f'SELECT count(*) FROM {table} WHERE "{column}" IS NULL').fetchone()[0]
                    check(nulls == 0, f"{path.name}: {table}.{column} has {nulls} NULLs")
    report.ok(path.name, ", ".join(f"{t} {n}" for t, n in counts.items()))


def copy_line_images(src: Sources, out: Path) -> tuple[set[tuple[int, int]], int, int]:
    """Copies the line images byte for byte; returns the empty slots, the file count and the bytes written."""
    empty, count, total = set(), 0, 0
    for page in range(1, PAGES + 1):
        page_dir = out / "lines" / str(page)
        page_dir.mkdir(parents=True)
        for line in range(1, LINES_PER_PAGE + 1):
            data = src.apk.read(f"assets/quran-images/{page}/{line}.png")  # zipfile verifies the CRC
            if len(data) <= EMPTY_LINE_MAX_BYTES:
                empty.add((page, line))
                continue
            (page_dir / f"{line}.png").write_bytes(data)
            count += 1
            total += len(data)
    check(len(empty) == EMPTY_LINES, f"empty line images: {len(empty)}")
    check(count == PAGES * LINES_PER_PAGE - EMPTY_LINES, f"line images: {count}")
    return empty, count, total


def copy_ornaments_and_fonts(src: Sources, out: Path) -> list[str]:
    """Copies the frames (with the night variants the split APK has) and the fonts; returns their paths."""
    names = set(src.split_apk.namelist())
    written = []
    (out / "ornaments").mkdir()
    for name in ORNAMENTS:
        day = f"{ORNAMENT_DAY_DIR}/{name}.png"
        check(day in names, f"ornament missing from the split APK: {day}")
        (out / "ornaments" / f"{name}.png").write_bytes(src.split_apk.read(day))
        written.append(f"ornaments/{name}.png")
        night = f"{ORNAMENT_NIGHT_DIR}/{name}.png"
        if night in names:
            (out / "ornaments" / f"{name}_night.png").write_bytes(src.split_apk.read(night))
            written.append(f"ornaments/{name}_night.png")
    (out / "fonts").mkdir()
    for font in APK_FONTS:
        (out / "fonts" / font).write_bytes(src.apk.read(f"assets/{font}"))
        written.append(f"fonts/{font}")
    shutil.copyfile(src.hafs_font, out / "fonts" / HAFS_FONT)
    written.append(f"fonts/{HAFS_FONT}")
    return written


def write_web_ornaments(out: Path) -> list[str]:
    """Writes lossless WebP copies of the WEB_ORNAMENTS frames, day and night; returns their paths."""
    try:
        from PIL import Image, features  # noqa: PLC0415 - only this step needs Pillow
    except ImportError as error:
        raise CheckFailed('the WebP frames need Pillow with WebP support (README, "Run")') from error
    check(features.check("webp"), "this Pillow was built without WebP")
    written = []
    for name in WEB_ORNAMENTS:
        for suffix in ("", "_night"):
            png = out / "ornaments" / f"{name}{suffix}.png"
            webp = png.with_suffix(".webp")
            with Image.open(png) as image:
                # exact: keeps the colour of transparent pixels too, so the check below can compare every byte.
                image.save(webp, "WEBP", lossless=True, exact=True, quality=100, method=6)
                pixels = image.convert("RGBA").tobytes()
            with Image.open(webp) as copy:
                check(copy.convert("RGBA").tobytes() == pixels, f"{webp.name} does not have the pixels of {png.name}")
            written.append(f"ornaments/{webp.name}")
    return written


def sha256(path: Path) -> str:
    with path.open("rb") as stream:
        return hashlib.file_digest(stream, "sha256").hexdigest()


def write_manifest(out: Path, built_at: str, files: list[str], line_count: int, line_bytes: int) -> None:
    manifest = {
        "schema_version": SCHEMA_VERSION,
        "built_at": built_at,
        "files": {name: {"bytes": (out / name).stat().st_size, "sha256": sha256(out / name)} for name in files},
        # 9,046 images: listed as one group instead of one entry each.
        "directories": {"lines": {"files": line_count, "bytes": line_bytes}},
    }
    (out / "manifest.json").write_text(json.dumps(manifest, indent=2) + "\n", encoding="utf-8")


def build_time() -> str:
    epoch = os.environ.get("SOURCE_DATE_EPOCH")
    moment = datetime.datetime.fromtimestamp(int(epoch), datetime.UTC) if epoch else datetime.datetime.now(datetime.UTC)
    return moment.strftime("%Y-%m-%dT%H:%M:%SZ")


def replace_dir(staging: Path, target: Path) -> None:
    """Swaps the finished pack in, so a failed build never leaves a half-written pack behind."""
    previous = target.with_name(f".{target.name}.previous")
    if previous.exists():
        shutil.rmtree(previous)
    if target.exists():
        target.rename(previous)
    staging.rename(target)
    if previous.exists():
        shutil.rmtree(previous)


def build(args: argparse.Namespace) -> None:
    started = time.monotonic()
    report = Report()
    with ExitStack() as stack:
        build_pack(Sources(args, stack), Path(args.out).resolve(), report)
    print(f"built in {time.monotonic() - started:.1f} s")


def build_pack(src: Sources, out_root: Path, report: Report) -> None:
    # Hidden names: Android packaging skips dot directories, so a failed build never ends up in the APK.
    staging = out_root / ".quran-data.partial"
    if staging.exists():
        shutil.rmtree(staging)
    staging.mkdir(parents=True)
    built_at = build_time()

    empty_lines, line_count, line_bytes = copy_line_images(src, staging)
    report.ok("line images", f"{line_count} copied ({line_bytes:,} bytes), {len(empty_lines)} empty slots skipped")
    assets = copy_ornaments_and_fonts(src, staging)
    assets += write_web_ornaments(staging)
    report.ok("ornaments and fonts", ", ".join(Path(a).name for a in assets))

    core = build_core(src, empty_lines, report)
    write_db(
        staging / "quran-core.db",
        TOOL_DIR / "schema/core.sql",
        core,
        {"schema_version": str(SCHEMA_VERSION), "built_at": built_at, "mushaf": MUSHAF},
        {
            "meta": 3,
            "surah": SURAHS,
            "juz": JUZ,
            "quarter": QUARTERS,
            "page": PAGES,
            "page_line": PAGES * LINES_PER_PAGE,
            "word_box": WORDS,
            "ayah": AYAHS,
            "ayah_rect": len(core.ayah_rect),
            "ayah_marker": AYAHS,
            "surah_header": SURAHS,
            "sajdah": SAJDAHS,
        },
        report,
    )

    study = build_study(src, [(r[1], r[2]) for r in core.ayah], report)
    write_db(
        staging / "quran-study.db",
        TOOL_DIR / "schema/study.sql",
        study,
        {
            "schema_version": str(SCHEMA_VERSION),
            "built_at": built_at,
            "word_audio_base": WORD_AUDIO_BASE,
            "word_audio_pattern": WORD_AUDIO_PATTERN,
        },
        {
            "meta": 4,
            "word_text": len(study.word_text),
            "word": WORDS,
            "ayah_study": AYAHS,
            "tafsir_book": len(TAFSIR_BOOKS),
            "tafsir": len(TAFSIR_BOOKS) * AYAHS,
            "surah_study": SURAHS,
            "page_benefit": PAGE_BENEFITS,
        },
        report,
    )

    write_manifest(staging, built_at, ["quran-core.db", "quran-study.db", *assets], line_count, line_bytes)
    target = out_root / "quran-data"
    replace_dir(staging, target)

    report.print()
    print("output:", target)
    for name in ("quran-core.db", "quran-study.db"):
        print(f"  {name:16s} {(target / name).stat().st_size / 1e6:8.2f} MB")
    print(f"  lines/           {line_bytes / 1e6:8.2f} MB in {line_count} files")
    extra = sum((target / a).stat().st_size for a in assets)
    print(f"  ornaments+fonts  {extra / 1e6:8.2f} MB in {len(assets)} files")


def main_checkout() -> Path | None:
    """The main working tree of this repository, also when this file runs from a linked worktree."""
    try:
        common = subprocess.run(
            ["git", "-C", str(TOOL_DIR), "rev-parse", "--path-format=absolute", "--git-common-dir"],  # noqa: S607
            capture_output=True,
            text=True,
            check=True,
            timeout=10,
        ).stdout.strip()
    except (OSError, subprocess.SubprocessError):
        return None
    return Path(common).parent if common else None


def default_research_dir() -> Path:
    env = os.environ.get(RESEARCH_DIR_ENV)
    if env:
        return Path(env)
    return main_checkout() or REPO_ROOT


def parse_args(argv: list[str]) -> argparse.Namespace:
    parser = argparse.ArgumentParser(description=__doc__.split("\n\n")[0])
    parser.add_argument(
        "--research-dir",
        help=f"folder holding surahapp-re/ and ayahapp-re/ (default: ${RESEARCH_DIR_ENV}, else the main checkout)",
    )
    parser.add_argument("--surah-db", help="decoded Surah app database")
    parser.add_argument("--hafs-font", help="Surah app Hafs_18.ttf")
    parser.add_argument("--ayah-apk", help="Ayah app base.apk")
    parser.add_argument("--ayah-split-apk", help="Ayah split_config.xxhdpi.apk")
    parser.add_argument("--realm-dump", help="JSON export of Ayah's quran.realm")
    parser.add_argument("--surahs-kt", default=DEFAULTS["surahs_kt"], help="Surahs.kt with the transliterated names")
    parser.add_argument("--out", default=DEFAULTS["out"], help="the pack is written to <out>/quran-data")
    args = parser.parse_args(argv)
    research = Path(args.research_dir) if args.research_dir else default_research_dir()
    for name, relative in RESEARCH_INPUTS.items():
        if getattr(args, name) is None:
            setattr(args, name, research / relative)
    return args


def main(argv: list[str]) -> int:
    try:
        build(parse_args(argv))
    except CheckFailed as failure:
        print(f"CHECK FAILED: {failure}", file=sys.stderr)
        return 1
    return 0


if __name__ == "__main__":
    sys.exit(main(sys.argv[1:]))
