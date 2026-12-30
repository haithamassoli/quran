#!/usr/bin/env python3
"""Makes the file of «التفسير المحرر» the apps download, from the app of الدرر السنية (net.dorar.tafseer).

    python3 -I tools/quran-data/muharrar.py read /path/to/scratch --serial <phone>
    python3 -I tools/quran-data/muharrar.py build /path/to/scratch build/quran-pack/quran-data/quran-core.db

مؤسسة الدرر السنية let the apps carry the book and has no file of it to give. Its app shows a section of ayahs at a
time, whole, with a button to the next one. `read` starts from the section on the screen (open «التفسير» at الفاتحة
first), keeps each section in the scratch directory, outside the repository, and goes on after the last one when it is
run again. It takes about an hour, during which nobody can use the phone. The app may run out of memory on the way: open
it at the last section kept and run `read` again. It needs agent-device.

`build` writes `muharrar.jsonl.gz` there, a surah on every line (HostedTafsir in shared/core), and stops unless every
ayah of the mushaf is in one section and no other, the app shows the ayahs of each section over it, and nothing but
ayahs is quoted as one. The app opens each footnote on its own, so the notes are not in the file, nor the few that it
leaves in the text: they are the references, and the apps say that they are missing.
"""

import argparse
import gzip
import json
import re
import sqlite3
import subprocess
import sys
import time
from difflib import SequenceMatcher
from functools import cache
from itertools import accumulate
from pathlib import Path

APP = "net.dorar.tafseer"
NEXT = "\uf111"
MENU = "\ue313"
NOTE = "\uf022"
AYAHS = "aayat-section"
HEADING = "section-"
RANGE = re.compile(r"الآي(?:ات|ة|تان)\s*:?\s*\(\s*(\d+)\s*(?:[-–،]\s*(\d+)\s*)?\)")
KIND = re.compile(
    "(غريب الكلمات|مشكل الإعراب|المعنى الإجمالي|(تفسير|بلاغة) الآي(ات|ة|تين)|الفوائد (التربوية|العلمية واللطائف)):?"
)
# The markup of the study texts, which the book must not bring by chance, and the icons of the app.
RESERVED = re.compile("[{}_*¬¥<>\ue000-\uf8ff]")
# The number of a note in the text, which the number of an ayah after the name of its surah is not: that stands alone.
NUMBER = re.compile(r"\[\d+\]")
NOTE_START = re.compile("(ينظر:|أخرجه|رواه) ")
# The page of a book, which only notes have: «((تفسير ابن كثير)) (2/482)», «((تفسير السعدي)) (ص: 217)».
PAGE = r"\((?:ص:\s*\d|\d+/)[^()\n]*\)"
AYAH_STAR = "\u066d"
TASHKEEL = re.compile("[\u064b-\u0652\u0670]")
KEPT = ("type", "identifier", "label", "depth")
WAIT = 60
# Titles that name other ayahs than the ones under them: the surah and the first ayah after the section before.
CORRECTED = {(30, 33): "الآيات (33-37)"}
# Words of the ayahs that the source has in the codes of a font of the mushaf, or lost altogether, and stray signs, by
# surah and first ayah. The sentence around each says which word it is, and at 10:66 the number of the signs too. At
# 27:69 it leaves two ways to read it.
REPAIRED = {
    (10, 65): [
        (
            "﴿ﮀ ﮁ ﮂ ﮃ ﮄ ﮅ ﮆ ﮇ ﮈﮉ ﮊ ﮋ ﮌ ﮍ ﮎ ﮏ ﮐ ﮑﮒ ﮓ ﮔ ﮕ ﮖ ﮗ ﮘ ﮙ ﮚ ﮛ ﴾",
            (
                "﴿أَلَا إِنَّ لِلَّهِ مَنْ فِي السَّمَاوَاتِ وَمَنْ فِي الْأَرْضِ وَمَا يَتَّبِعُ الَّذِينَ يَدْعُونَ مِنْ دُونِ"
                " اللَّهِ شُرَكَاءَ إِنْ يَتَّبِعُونَ إِلَّا الظَّنَّ وَإِنْ هُمْ إِلَّا يَخْرُصُونَ (66)﴾"
            ),
        )
    ],
    (19, 7): [("﴿ﯕ﴾", "﴿لِي﴾")],
    (19, 37): [("﴿ﭜ﴾", "﴿يُؤْمِنُونَ﴾")],
    (19, 41): [("﴿ﮧ﴾", "﴿أَرَاغِبٌ﴾")],
    (19, 66): [("﴿چ﴾", "﴿جِثِيًّا﴾")],
    (19, 85): [("﴿ﯜ﴾", "﴿مِنْهُ﴾")],
    (22, 18): [("﴿ﮏ﴾", "﴿يَسْجُدُ﴾")],
    (6, 68): [
        (
            "\nوَإِمَّا يُنسِيَنَّكَ الشَّيْطَانُ فَلاَ تَقْعُدْ بَعْدَ الذِّكْرَى مَعَ الْقَوْمِ الظَّالِمِينَ﴿.﴾",
            "\n﴿وَإِمَّا يُنسِيَنَّكَ الشَّيْطَانُ فَلاَ تَقْعُدْ بَعْدَ الذِّكْرَى مَعَ الْقَوْمِ الظَّالِمِينَ﴾.",
        )
    ],
    (6, 136): [("\nوَقَالُواْ مَا فِي بُطُونِ", "\n﴿وَقَالُواْ مَا فِي بُطُونِ"), ("أَزْوَاجِنَا﴿.﴾", "أَزْوَاجِنَا﴾.")],
    (10, 21): [("﴾﴿.﴾", "﴾.")],
    (24, 36): [("﴿ﭑ﴾", "﴿رِجَالٌ﴾"), ("،#", "،")],
    (25, 1): [("﴾ﭶ﴿", "﴾اللَّهِ﴿")],
    (26, 52): [("﴿?﴾", "﴿لَآَيَةً﴾")],
    (26, 69): [("﴿? ?﴾", "﴿وَإِذَا مَرِضْتُ﴾"), ("﴿?﴾", "﴿صِدْقٍ﴾")],
    (26, 123): [("﴿?﴾", "﴿تَعْبَثُونَ﴾"), ("﴿? ?﴾", "﴿وَتَتَّخِذُونَ مَصَانِعَ﴾")],
    (26, 141): [("﴿?﴾", "﴿فَأَخَذَهُمُ﴾")],
    (27, 65): [("﴿? ? ?﴾", "﴿...﴾")],
    (30, 46): [("﴿?﴾", "﴿فِيهِ﴾")],
    (39, 36): [("اللَّهُص﴾", "اللَّهُ﴾")],
    (45, 31): [("﴿?﴾", "﴿هَذَا﴾")],
    (53, 33): [("؟!?", "؟!")],
    (54, 1): [
        ("تعالى: اقْتَرَبَ لِلنَّاسِ", "تعالى: ﴿اقْتَرَبَ لِلنَّاسِ"),
        ("قُلُوبُهُمْ﴿ [الأنبياء: 1 - 3].﴾", "قُلُوبُهُمْ﴾ [الأنبياء: 1 - 3]."),
    ],
    (58, 1): [(".?", ".")],
}
# Where the signs around the ayahs change places up to the end of the line, which has one too many there: what is
# written at that point and what belongs there, by surah and first ayah.
TURNED = {
    (7, 85): ("خَيْرُ الْحَاكِمِينَ) وإنمَّا", "خَيْرُ الْحَاكِمِينَ﴾ وإنمَّا"),
    (9, 30): ("حُكْمِهِ أَحَدًا﴿", "حُكْمِهِ أَحَدًا)"),
    (19, 12): ("عطْفٌ على الْحُكْمَ﴿", "عطْفٌ على ﴿الْحُكْمَ﴾"),
    (25, 1): ("وَهُمْ يُخْلَقُونَ مُناسبةٌ", "وَهُمْ يُخْلَقُونَ﴾ مُناسبةٌ"),
    (33, 1): (
        "فجُملةُ إِنَّ اللَّهَ كَانَ بِمَا تَعْمَلُونَ خَبِيرًا﴿",
        "فجُملةُ ﴿إِنَّ اللَّهَ كَانَ بِمَا تَعْمَلُونَ خَبِيرًا﴾",
    ),
    (37, 99): ("﴾﴿، وبحرفٍ", "﴾، وبحرفٍ"),
    (39, 36): ("أرادَ مِن إِنِّي عَامِلٌ﴿", "أرادَ مِن ﴿إِنِّي عَامِلٌ﴾"),
    (43, 36): ("﴾﴿ هنا", "﴾ هنا"),
    (43, 81): ("﴿مَنْ، كما", "﴿مَنْ﴾، كما"),
    (49, 1): (
        "قولُه: إِنَّ الَّذِينَ يَغُضُّونَ أَصْوَاتَهُمْ عِنْدَ رَسُولِ اللَّهِ أُولَئِكَ الَّذِينَ امْتَحَنَ اللَّهُ قُلُوبَهُمْ لِلتَّقْوَى﴿",
        "قولُه: ﴿إِنَّ الَّذِينَ يَغُضُّونَ أَصْوَاتَهُمْ عِنْدَ رَسُولِ اللَّهِ أُولَئِكَ الَّذِينَ امْتَحَنَ اللَّهُ قُلُوبَهُمْ لِلتَّقْوَى﴾",
    ),
    (53, 19): ("شَيْئًا [النجم: 27، 28] فيه", "شَيْئًا﴾ [النجم: 27، 28] فيه"),
}
BROKEN = re.compile("[?#چ\ufb50-\ufd3d]")
# The ayahs the app shows over a section when they are not the ones it explains, by surah and first ayah: الفاتحة is
# there without the basmala, 5:93 and 12:7 are missing, and 5:78 has the ayahs of the section before.
SHOWN = {(1, 1): (2, 7), (5, 78): (72, 77), (5, 90): (90, 92), (12, 7): (8, 10)}
SAME = 0.95
# As many letters tell where the ayahs shown start and end.
EDGE = 60
SHORTEST = 1000


def label(node: dict) -> str:
    return node.get("label") or ""


class Phone:
    def __init__(self, serial: str, command: str):
        self.command = [command]
        self.target = ["--platform", "android", "--serial", serial] if serial else []

    def run(self, *args: str) -> str:
        done = subprocess.run(
            [*self.command, *args, *self.target], check=False, capture_output=True, text=True, timeout=120
        )
        if done.returncode:
            sys.exit(f"agent-device {args[0]}: {(done.stdout + done.stderr)[-300:]}")
        return done.stdout

    def section(self, before: list[dict] | None) -> list[dict]:
        """The section on the screen once it is not [before] and two readings in a row agree.

        The title changes before the text does, and the app may show the ayahs of the section before (5:78), so both
        the place and the tafsir have to be other ones.
        """
        last = None
        end = time.monotonic() + WAIT
        while time.monotonic() < end:
            nodes = json.loads(self.run("snapshot", "--raw", "--json"))["data"]["nodes"]
            key = section_key(nodes)
            other = key and (not before or (key != section_key(before) and tafsir(nodes) != tafsir(before)))
            shown = (key, tafsir(nodes)) if other and is_whole(tafsir(nodes)) else None
            if shown and shown == last:
                return nodes
            last = shown
            time.sleep(0.5)
        sys.exit("No other section appeared")

    def go_on(self, nodes: list[dict]) -> bool:
        """Presses the button to the next section; false when there is none, after الناس."""
        buttons = [node["rect"] for node in nodes if label(node) == NEXT and node.get("clickable")]
        if not buttons:
            return False
        x, y, width, height = (buttons[0][side] for side in ("x", "y", "width", "height"))
        self.run("press", str(x + width // 2), str(y + height // 2))
        return True


def section_key(nodes: list[dict]) -> list[str] | None:
    """The surah, the title and the ayahs of the section on the screen, or None while it loads."""
    start = next((i for i, node in enumerate(nodes) if node.get("identifier") == AYAHS), None)
    if start is None or not any((node.get("identifier") or "").startswith(HEADING) for node in nodes[start:]):
        return None
    surah = next((label(node) for node in nodes if label(node).startswith(MENU)), "")
    title = next((label(node) for node in nodes[:start] if RANGE.search(label(node))), "")
    ayahs = "".join(map(label, nodes[start + 1 : ayahs_end(nodes)]))
    return [surah, title, ayahs] if ayahs else None


def tafsir(nodes: list[dict]) -> list[dict]:
    """The elements of the section after its ayahs."""
    start = next(i for i, node in enumerate(nodes) if node.get("identifier") == AYAHS)
    end = next((i for i in range(start, len(nodes)) if nodes[i]["depth"] < nodes[start]["depth"]), len(nodes))
    found = [slim(node) for node in nodes[ayahs_end(nodes) : end]]
    for node in found:
        # A few headings are plain lines of the app (9:55, 56:75).
        if KIND.fullmatch(TASHKEEL.sub("", label(node)).strip()):
            node["identifier"] = HEADING
    return found


def ayahs_end(nodes: list[dict]) -> int:
    """Where the ayahs end: mostly one element, but 9:55 has them in pieces and the first heading among them."""
    start = next(i for i, node in enumerate(nodes) if node.get("identifier") == AYAHS)
    if label(nodes[start + 1]):
        return start + 2
    close = next((i for i in range(start, len(nodes)) if label(nodes[i]) == "﴾"), start)
    return close + 2 if close + 1 < len(nodes) and label(nodes[close + 1]).strip() == "." else close + 1


def is_whole(nodes: list[dict]) -> bool:
    """Whether there is text under the last heading: a section that is still being drawn ends before it."""
    after = ""
    for node in nodes:
        after = "" if (node.get("identifier") or "").startswith(HEADING) else after + label(node)
    return bool(after.replace(NOTE, "").strip())


def slim(node: dict) -> dict:
    return {field: node[field] for field in KEPT if node.get(field) is not None}


def read(scratch: Path, phone: Phone) -> None:
    kept = sorted(scratch.glob("*.json.gz"))
    phone.run("open", APP)
    nodes = phone.section(None)
    if kept:
        last = json.loads(gzip.decompress(kept[-1].read_bytes()))["nodes"]
        # Not the title, which depends on how the reader came to the section.
        if tafsir(nodes) != tafsir(last):
            sys.exit(f"Open the last section kept first: {section_key(last)}")
    else:
        keep(scratch / "0000.json.gz", nodes)
    count = max(len(kept), 1)
    while phone.go_on(nodes):
        nodes = phone.section(nodes)
        keep(scratch / f"{count:04}.json.gz", nodes)
        count += 1


def keep(path: Path, nodes: list[dict]) -> None:
    kept = {"nodes": [slim(node) for node in nodes]}
    path.write_bytes(gzip.compress(json.dumps(kept, ensure_ascii=False).encode()))
    print(path.name, *section_key(nodes), flush=True)


def section_text(nodes: list[dict]) -> str:
    """The text of a section in the markup of the study texts, from the elements after its ayahs."""
    text = ""
    for node in nodes:
        piece = label(node)
        if (node.get("identifier") or "").startswith(HEADING):
            heading = " ".join(piece.split())
            text += f"\n\n*{checked(heading)}*\n" if heading else ""
        else:
            text += NOTE.join(map(checked, without_notes(piece).split(NOTE)))
    # Some notes go on in the text after their sign.
    text = re.sub(rf"{NOTE}[^\n{NOTE}]*{PAGE}\.?", NOTE, text)
    # The sign of a note stands between spaces, also before a full stop.
    text = re.sub(rf"\s*(?:{NOTE}\s*)+(?=[.،؛:؟!)\]\n]|$)", "", text)
    text = re.sub(rf"\s*(?:{NOTE}\s*)+", " ", text)
    # Where a section has none of a kind, the book has nothing (7:101) or a full stop (6:63) under its heading.
    text = re.sub(r"\*[^*\n]+\*\s*\.?\s*(?=\*|$)", "", text)
    text = re.sub("[\u200b-\u200f\ufeff]", "", text)
    text = re.sub(r"(?<!\.)\.\s+\.(?!\.)", ".", text)
    # The names of a few surahs lost the bracket before them (22:26).
    text = re.sub(r"(?<=﴾) (?=[ء-ي]+: \d+\])", " [", text)
    lines = [re.sub("[ \t\u00a0]+", " ", line).strip() for line in text.split("\n")]
    return re.sub("\n{3,}", "\n\n", "\n".join(line for line in lines if line)).replace("\n*", "\n\n*").strip()


def without_notes(piece: str) -> str:
    """An element of the app without the note it has as text, by its number or by the words notes start with."""
    if NUMBER.fullmatch(piece.strip()):
        return piece
    if NUMBER.match(piece) or (NOTE_START.match(TASHKEEL.sub("", piece).strip()) and re.search(PAGE, piece)):
        return NOTE + ("." if re.search(r"\.\s*\.\s*$", piece) else "")
    # Inside an element the text may go on after the last page of the note.
    piece = re.sub(rf"\[\d+\](?:(?!\[\d+\]).)*{PAGE}\.?", NOTE, piece)
    return re.sub(r"\[\d+\](?=[\s.:]*$)", NOTE, piece)


def turned(text: str, wrong: str, right: str) -> str:
    """[text] with [right] for [wrong], and the signs around ayahs the other way round in the rest of that line."""
    before, after = text.split(wrong)
    line, end, others = after.partition("\n")
    line = line.translate(str.maketrans("﴿﴾", "﴾﴿"))
    return before + right + line.removesuffix("﴿") + end + others


def faults(text: str) -> list[str]:
    """What a reader would take for an ayah and is none, and what is left of notes."""
    found = [match[0] for match in re.finditer(rf"{PAGE}|{BROKEN.pattern}", text)]
    for line in text.split("\n"):
        # The signs in their order: anything else than one opening and one closing at a time leaves some behind.
        rest = re.sub("﴿[^﴿﴾]*﴾", "", line)
        found += [line[:80]] if re.search("[﴿﴾]", rest) else []
        for quote in re.findall("﴿([^﴿﴾]*)﴾", line):
            # Text between two ayahs starts with a sign or ends as a sentence does. An ayah left open has dots.
            if quote != "..." and (not letters(quote) or re.search(r"^\s*[،؛:.](?!\.)|[^.\s]\s*\.\s*$", quote)):
                found.append(f"﴿{quote[:80]}﴾")
        rest = re.sub(r"\[[^\[\]]*\]", "", line)
        found += [line[:80]] if re.search(r"[\[\]]", rest) else []
    return found


def checked(text: str) -> str:
    text = re.sub(r"\.\*$", ".", text)  # A stray one, at 19:49.
    # The star between two ayahs quoted one after the other would read as a heading.
    text = re.sub(r"(?<=\s)\*|\*(?=\s)", AYAH_STAR, text)
    if RESERVED.search(text):
        raise ValueError(f"Markup in the text: {text[:80]!r}")
    return text


def ayah_range(title: str, ayahs: str, surah: list[str]) -> tuple[int, int]:
    """The ayahs of a section: what its title says, or as many of the first ones of [surah] as are shown over it."""
    if match := RANGE.search(title):
        return int(match[1]), int(match[2] or match[1])
    shown = len(letters(ayahs))
    lengths = accumulate(len(letters(ayah)) for ayah in surah)
    return 1, min(enumerate(lengths, 1), key=lambda ayah: abs(ayah[1] - shown))[0]


def plain(name: str) -> str:
    return re.sub("[أإآٱ]", "ا", TASHKEEL.sub("", name)).strip()


@cache
def letters(text: str) -> str:
    """The letters of an ayah, which the mushaf and the app write with other signs."""
    return re.sub("[^ء-ي]|[ءـ]", "", re.sub("[أإآٱ]", "ا", TASHKEEL.sub("", text)))


def is_same(shown: str, first: int, last: int, surah: list[str]) -> bool:
    """Whether the ayahs from [first] to [last] are the ones shown.

    A short one more or less makes little difference to a long section, so no ayah beside the first and the last may fit
    the ends better.
    """
    shown = letters(shown)
    ends = shown[:EDGE], shown[-EDGE:]

    def start_fits(ayah: int) -> float:
        return alike(ends[0], "".join(map(letters, surah[ayah - 1 :]))[: len(ends[0])])

    def end_fits(ayah: int) -> float:
        return alike(ends[1], "".join(map(letters, surah[:ayah]))[-len(ends[1]) :])

    def beside(ayah: int) -> list[int]:
        return [other for other in (ayah, ayah - 1, ayah + 1) if 1 <= other <= len(surah)]

    return (
        alike(shown, letters(" ".join(surah[first - 1 : last]))) > SAME
        and max(beside(first), key=start_fits) == first
        and max(beside(last), key=end_fits) == last
    )


def alike(one: str, other: str) -> float:
    return SequenceMatcher(None, one, other, autojunk=False).ratio()


def build(scratch: Path, core: Path) -> None:
    db = sqlite3.connect(f"file:{core}?mode=ro", uri=True)
    surahs = db.execute("SELECT surah, name_ar, ayah_count FROM surah ORDER BY surah").fetchall()
    ayah_texts = dict(db.execute("SELECT ayah_key, text_imlaei FROM ayah"))
    db.close()
    chapters = {number: {"surah": number, "passages": {}, "verses": {}} for number, _, _ in surahs}
    problems = []
    texts = {}
    current = 1
    for path in sorted(scratch.glob("*.json.gz")):
        nodes = json.loads(gzip.decompress(path.read_bytes()))["nodes"]
        surah, title, ayahs = section_key(nodes)
        name = plain(surah.replace(MENU, "").strip(" ,").removeprefix("سورة"))
        if name != plain(surahs[current - 1][1].removeprefix("سورة")) and current < len(surahs):
            current += 1
        if name != plain(surahs[current - 1][1].removeprefix("سورة")):
            problems.append(f"{path.name}: «{name}» after surah {current - 1}")
        chapter = chapters[current]
        surah_texts = [ayah_texts[current * 1000 + ayah] for ayah in range(1, surahs[current - 1][2] + 1)]
        title = CORRECTED.get((current, max(chapter["verses"], default=0) + 1), title)
        # Coming from the surah before, the app keeps the title of the first section of that one.
        first, last = ayah_range(title if chapter["verses"] else "", ayahs, surah_texts)
        try:
            text = section_text(tafsir(nodes))
        except ValueError as error:
            problems.append(f"{path.name}: {error}")
            continue
        # Every section goes on where the one before it ended, whatever number it prints.
        before = max(chapter["verses"], default=0)
        if first != before + 1 or last < first:
            problems.append(f"{path.name}: {current}:{first}-{last} after {before}: {ayahs}")
        start, end = SHOWN.get((current, first), (first, last))
        if not is_same(ayahs, start, end, surah_texts):
            problems.append(f"{path.name}: other ayahs than {current}:{first}-{last}: {ayahs}")
        has_tafsir = re.search(r"^\*تفسير الآي", TASHKEEL.sub("", text), re.MULTILINE)
        if not is_whole(tafsir(nodes)) or not has_tafsir or len(text) < SHORTEST:
            problems.append(f"{path.name}: cut short, {len(text)} characters")
        if texts.setdefault(text, path.name) != path.name:
            problems.append(f"{path.name}: the same text as {texts[text]}")
        for wrong, right in REPAIRED.get((current, first), []):
            if text.count(wrong) != 1:
                problems.append(f"{path.name}: «{wrong}» is there {text.count(wrong)} times")
            text = text.replace(wrong, right)
        if (current, first) in TURNED:
            wrong, right = TURNED[current, first]
            if text.count(wrong) == 1:
                text = turned(text, wrong, right)
            else:
                problems.append(f"{path.name}: «{wrong}» is there {text.count(wrong)} times")
        problems += [f"{path.name}: {fault}" for fault in faults(text)]
        heading = f"الآية ({first})" if first == last else f"الآيات ({first}-{last})"
        chapter["passages"][first] = f"*{heading}*\n\n{text}"
        for ayah in range(first, last + 1):
            chapter["verses"][ayah] = first
    for number, _, count in surahs:
        missing = set(range(1, count + 1)) ^ set(chapters[number]["verses"])
        if missing:
            problems.append(f"Surah {number}: {len(missing)} ayahs missing or too many, from {min(missing)}")
    if problems:
        sys.exit("\n".join(problems))
    lines = "".join(
        json.dumps(chapters[number], ensure_ascii=False, separators=(",", ":")) + "\n" for number, _, _ in surahs
    )
    # No time in the header: the same sections make the same file.
    file = scratch / "muharrar.jsonl.gz"
    file.write_bytes(gzip.compress(lines.encode(), 9, mtime=0))
    passages = [text for chapter in chapters.values() for text in chapter["passages"].values()]
    print(f"{file}: {file.stat().st_size} bytes, {len(passages)} passages, {sum(map(len, passages))} characters")


def main() -> None:
    parser = argparse.ArgumentParser(description=__doc__, formatter_class=argparse.RawDescriptionHelpFormatter)
    commands = parser.add_subparsers(dest="command", required=True)
    reading = commands.add_parser("read")
    reading.add_argument("scratch", type=Path)
    reading.add_argument("--serial", default="", help="the phone, as adb names it")
    reading.add_argument("--agent-device", default="agent-device", help="the command to drive it with")
    building = commands.add_parser("build")
    building.add_argument("scratch", type=Path)
    building.add_argument("core", type=Path, help="quran-core.db of the data pack")
    args = parser.parse_args()
    if args.command == "read":
        read(args.scratch, Phone(args.serial, args.agent_device))
    else:
        build(args.scratch, args.core)


if __name__ == "__main__":
    main()
