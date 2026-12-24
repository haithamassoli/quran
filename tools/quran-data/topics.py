#!/usr/bin/env python3
"""Writes the topical index of the Quran the tafsir search uses, from the data dump of quranpedia.net.

    python3 tools/quran-data/topics.py            # downloads the current dump
    python3 tools/quran-data/topics.py dump.json.gz

The dump is free to use inside apps; republishing it, as this public repository does, asks for the credit and the
version that the first lines of the file carry, and for keeping the copy current: run this again before a release.
"""

import gzip
import json
import re
import sys
import urllib.request
from pathlib import Path

DUMP = "https://quranpedia.net/dumps/topics-index.json.gz"
OUT = Path(__file__).parents[2] / "shared/ui/src/commonMain/composeResources/files/search/topics.tsv"
RANGE = re.compile(r"\d+:\d+(-\d+)?")
# The names are vocalised here and there; the app shows them as titles, without tashkeel but for the shadda.
VOWELS = re.compile("[\u064b-\u0650\u0652\u0670\u0640]")


def main() -> None:
    raw = Path(sys.argv[1]).read_bytes() if len(sys.argv) > 1 else urllib.request.urlopen(DUMP, timeout=60).read()  # noqa: S310
    dump = json.loads(gzip.decompress(raw))
    lines = [
        "# الفهرس الموضوعي للقرآن الكريم. المصدر: الموسوعة القرآنية quranpedia.net — https://quranpedia.net",
        f"# Version {dump['license']['version']} of the topics index of Quranpedia.net, by tools/quran-data/topics.py.",
        "# id, parent id, name, ayahs",
    ]
    for topic in sorted(dump["data"], key=lambda topic: topic["id"]):
        ayahs = [part.strip() for part in (topic["ayahs"] or "").split(",") if part.strip()]
        for part in ayahs:
            if not RANGE.fullmatch(part):
                sys.exit(f"topic {topic['id']}: not an ayah range: {part!r}")
        name = " ".join(VOWELS.sub("", topic["name"]).split())
        lines.append(f"{topic['id']}\t{topic['parent_id'] or ''}\t{name}\t{','.join(ayahs)}")
    OUT.write_text("\n".join(lines) + "\n", encoding="utf-8")
    print(f"{OUT}: {len(dump['data'])} topics, {OUT.stat().st_size} bytes")


if __name__ == "__main__":
    main()
