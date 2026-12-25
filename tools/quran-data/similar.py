#!/usr/bin/env python3
"""Writes the table of similar passages of the Quran the apps show, from the public API of the Wahy app.

    python3 -I tools/quran-data/similar.py /path/to/scratch build/quran-pack/quran-data/quran-core.db

The table is the work of the scholars of مركز تفسير للدراسات القرآنية, whose app Wahy (web.wahy.net) shows it and who
let other apps carry it. Each entry names the places that resemble each other word by word, «الضابط» (how to tell them
apart), and for most «التوجيه» (why the wording differs) with its reference.

The scratch directory, outside the repository, keeps every answer, so that a second run asks only for what is missing.
The pack's word boxes check the word numbers: an entry that does not fit the mushaf stops the run.
"""

import json
import re
import sqlite3
import sys
import time
import urllib.request
from collections import defaultdict
from itertools import combinations
from pathlib import Path
from typing import NamedTuple

API = "https://web.wahy.net/api/mutashabih"
OUT = Path(__file__).parents[2] / "shared/ui/src/commonMain/composeResources/files/search/similar.tsv"
SURAHS = 114
# In the pack the first ayah of البقرة carries the basmala as words 1 to 4.
BAQARAH_OPENING = (2, 1)
BASMALA_WORDS = 4
# Slips of the source. Entry 1938 compares الصافات 85, «إذ قال لأبيه وقومه ماذا تعبدون», with الشعراء 70, written 370.
CORRECTED = {(1938, 26, 370): (26, 70)}
# The page prints «ومالي» of يس 22 as two words, which its text writes as one.
YASIN_SPLIT = (36, 22)
INVISIBLE = re.compile("[\u200b-\u200f\u2060\ufeff]")
DIGITS = str.maketrans("0123456789", "٠١٢٣٤٥٦٧٨٩")
LETTER = re.compile("[\u0621-\u064a]")
# Pause, quarter and prostration signs, the sukun, the madd and the small letters of a lengthened vowel.
SIGNS = re.compile("[\u06d6-\u06ed\u0652\u0653\u00a0]")
# Each tanween has a form for the letter after it, and one with a small meem before a baa.
TANWEEN = {
    "\u064b": re.compile("\u0657|\u064e\u06e2"),
    "\u064c": re.compile("\u065e|\u064f\u06e2"),
    "\u064d": re.compile("\u0656|\u0650\u06ed"),
}
IDGHAM = re.compile("^(.[\u064e-\u0650]?)\u0651")


class Place(NamedTuple):
    ayah: tuple[int, int]
    # First and last, or None where the whole ayah is meant.
    words: tuple[int, int] | None


def fetch(scratch: Path, path: str) -> dict:
    """The answer of the API for [path], from the scratch directory when it is there."""
    kept = scratch / f"{path.replace('/', '_')}.json"
    if not kept.exists():
        body = urllib.request.urlopen(f"{API}/{path}", timeout=60).read()  # noqa: S310 (API is https)
        json.loads(body)
        kept.write_bytes(body)
        time.sleep(0.2)
    return json.loads(kept.read_bytes())


def ayahs_of_entries(scratch: Path) -> dict[int, set[tuple[int, int]]]:
    """Where each entry stands, by the index of the spans that colour the pages of Wahy."""
    entries: dict[int, set[tuple[int, int]]] = defaultdict(set)
    for surah in range(1, SURAHS + 1):
        spans = fetch(scratch, str(surah)).get("spans") or {}
        for ayah, stretches in dict(spans).items():
            for _, _, entry in stretches:
                entries[entry].add((surah, int(ayah)))
    return entries


def fetch_entries(scratch: Path) -> dict[int, dict]:
    """Every entry whole. An ayah answers with all of its entries, so the ayahs with most of what is left go first."""
    places = ayahs_of_entries(scratch)
    of_ayah: dict[tuple[int, int], set[int]] = defaultdict(set)
    for entry, ayahs in places.items():
        for ayah in ayahs:
            of_ayah[ayah].add(entry)
    # What an earlier run kept comes first, whichever ayahs it asked for.
    kept = [json.loads(path.read_bytes()) for path in sorted(scratch.glob("*_*.json"))]
    found: dict[int, dict] = {card["id"]: card for answer in kept for card in answer["cards"]}
    while missing := places.keys() - found.keys():
        surah, ayah = max(sorted(of_ayah), key=lambda key: len(of_ayah[key] & missing))
        found |= {card["id"]: card for card in fetch(scratch, f"{surah}/{ayah}")["cards"]}
        if missing <= places.keys() - found.keys():
            sys.exit(f"{surah}:{ayah} did not give the entries its spans name")
    return found


def clean(text: str | None) -> str:
    """One line without a tab, invisible characters or a placeholder (`@@`), its digits those of the app.

    The wording stays the authors' own.
    """
    line = " ".join(INVISIBLE.sub("", text or "").split()).translate(DIGITS)
    return line if LETTER.search(line) else ""


def place(entry: int, spot: dict, words: dict[tuple[int, int], int]) -> Place:
    """Where the entry stands, in the words of the pack."""
    ayah = CORRECTED.get((entry, spot["s"], spot["a"]), (spot["s"], spot["a"]))
    if ayah not in words:
        sys.exit(f"entry {entry}: no ayah {ayah}")
    if spot.get("f") is None:
        return Place(ayah, None)
    shift = BASMALA_WORDS if ayah == BAQARAH_OPENING else 0
    first, last = spot["f"] + shift, spot["t"] + shift
    if not 1 <= first <= last <= words[ayah]:
        sys.exit(f"entry {entry}: words {first}-{last} of {ayah}, which has {words[ayah]}")
    return Place(ayah, (first, last))


def spelling(word: str) -> str:
    """The word without what its neighbours change in it, which no reader takes for another wording."""
    for tanween, forms in TANWEEN.items():
        word = forms.sub(tanween, word)
    return IDGHAM.sub(r"\1", SIGNS.sub("", word))


def printed_words(place: Place, text: str) -> list[tuple[int, str]]:
    """The words of the place, each with its number on the page."""
    tokens = text.split(" ")
    if place.ayah == BAQARAH_OPENING:
        numbered = [(BASMALA_WORDS + index, token) for index, token in enumerate(tokens, 1)]
    elif place.ayah == YASIN_SPLIT:
        numbered = [(1, tokens[0])] + [(index, token) for index, token in enumerate(tokens[1:], 3)]
    else:
        numbered = list(enumerate(tokens, 1))
    first, last = place.words or (1, len(tokens) + BASMALA_WORDS)
    return [(number, spelling(token)) for number, token in numbered if first <= number <= last]


def shared_words(a: list[str], b: list[str]) -> dict[int, int]:
    """Which words of [a] stand in [b] too, in the same order, and where: the longest common subsequence."""
    lengths = [[0] * (len(b) + 1) for _ in range(len(a) + 1)]
    for i in reversed(range(len(a))):
        for j in reversed(range(len(b))):
            lengths[i][j] = 1 + lengths[i + 1][j + 1] if a[i] == b[j] else max(lengths[i + 1][j], lengths[i][j + 1])
    aligned: dict[int, int] = {}
    i = j = 0
    while i < len(a) and j < len(b):
        if a[i] == b[j]:
            aligned[i] = j
            i, j = i + 1, j + 1
        elif lengths[i + 1][j] >= lengths[i][j + 1]:
            i += 1
        else:
            j += 1
    # Of two words that changed places, both differ (`stableWords` in SimilarPassages.kt).
    moved = [
        (u, v)
        for u in range(len(a))
        for v in range(len(b))
        if a[u] == b[v] and u not in aligned and v not in aligned.values()
    ]
    return {x: y for x, y in aligned.items() if not any((u < x) != (v < y) for u, v in moved)}


def different_words(places: list[Place], texts: dict[tuple[int, int], str]) -> list[list[int]]:
    """For each place, the words that some other place does not have."""
    passages = [printed_words(place, texts[place.ayah]) for place in places]
    found: list[set[int]] = [set() for _ in places]
    for (i, first), (j, second) in combinations(enumerate(passages), 2):
        shared = shared_words([word for _, word in first], [word for _, word in second])
        found[i] |= {number for at, (number, _) in enumerate(first) if at not in shared}
        found[j] |= {number for at, (number, _) in enumerate(second) if at not in shared.values()}
    return [sorted(words) for words in found]


def field(place: Place, different: list[int]) -> str:
    """`surah:ayah:first-last/differing words`, without the words where the whole ayah is meant."""
    span = f":{place.words[0]}-{place.words[1]}" if place.words else ""
    apart = f"/{'.'.join(map(str, different))}" if different else ""
    return f"{place.ayah[0]}:{place.ayah[1]}{span}{apart}"


def main() -> None:
    scratch, pack = Path(sys.argv[1]), Path(sys.argv[2])
    scratch.mkdir(parents=True, exist_ok=True)
    with sqlite3.connect(f"file:{pack}?mode=ro", uri=True) as db:
        rows = db.execute("SELECT surah, ayah, MAX(word) FROM word_box GROUP BY surah, ayah")
        words = {(surah, ayah): count for surah, ayah, count in rows}
        texts = {(surah, ayah): text for surah, ayah, text in db.execute("SELECT surah, ayah, text_uthmani FROM ayah")}
    entries = fetch_entries(scratch)
    lines = [
        "# متشابهات القرآن الكريم وضوابطها وتوجيهها. المصدر: تطبيق وحي، مركز تفسير للدراسات القرآنية — https://web.wahy.net",
        "# id, places (surah:ayah:first-last word/words another place lacks), how to tell them apart, why, reference",
    ]
    for number, card in sorted(entries.items()):
        places = list(dict.fromkeys(place(number, spot, words) for spot in card["places"]))
        fields = map(field, places, different_words(places, texts))
        lines.append("\t".join([str(number), ",".join(fields), *(clean(card.get(key)) for key in "dwr")]))
    OUT.write_text("\n".join(lines) + "\n", encoding="utf-8")
    print(f"{OUT}: {len(lines) - 2} entries, {OUT.stat().st_size} bytes")


if __name__ == "__main__":
    main()
