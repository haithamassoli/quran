"""Stage a phone pack without changing the full study database used by the web reader."""

import hashlib
import json
import shutil
import sqlite3
import sys
import zlib
from collections.abc import Callable
from contextlib import closing
from pathlib import Path

AYAHS = 6236

# Bytes 96 to 99 of an SQLite file: the version of the library that wrote it last. SQLite only writes it, so any will
# do, as long as it stays the same.
WRITER_VERSION_OFFSET = 96
WRITER_VERSION = 3_054_000

# The long texts of the study database, by table: its key and the columns. The Mukhtasar stays plain: packing it would
# save 1 MB, and the tafsir search reads it too.
LONG_TEXTS = {
    "ayah_study": ("ayah_key", ("irab", "nozool", "tajweed_notes")),
    "surah_study": (
        "surah",
        ("names", "revelation", "virtues", "goals", "ayah_count_dani", "ayah_count_jabari"),
    ),
    "word_text": ("id", ("body",)),
}
# How far back deflate can refer.
DICTIONARY_BYTES = 32 * 1024
# What each text gives to the dictionary: they repeat their openings most.
SAMPLE_BYTES = 160


def checksum(path: Path) -> str:
    # Xcode can supply Python 3.9, before hashlib.file_digest.
    digest = hashlib.sha256()
    with path.open("rb") as stream:
        while chunk := stream.read(1024 * 1024):
            digest.update(chunk)
    return digest.hexdigest()


def text_dictionary(columns: list[list[bytes]]) -> bytes:
    """Openings of texts at even distances: the more a column holds, the more it gives, and the nearer it comes.

    Nothing random: see compact_study.
    """
    total = sum(len(text) for texts in columns for text in texts)
    openings = []
    for texts in sorted(columns, key=lambda texts: sum(map(len, texts))):
        count = DICTIONARY_BYTES // SAMPLE_BYTES * sum(map(len, texts)) // total + 1
        openings += [text[:SAMPLE_BYTES] for text in texts[:: len(texts) // count + 1]]
    return b"".join(openings)[-DICTIONARY_BYTES:]


def text_packer(dictionary: bytes) -> Callable[[bytes], bytes]:
    prepared = zlib.compressobj(9, zlib.DEFLATED, -zlib.MAX_WBITS, 9, zlib.Z_DEFAULT_STRATEGY, dictionary)

    def pack(text: bytes) -> bytes:
        # A copy: taking the dictionary in again for each text takes half as long again.
        packer = prepared.copy()
        return packer.compress(text) + packer.flush()

    return pack


def stored_block(dictionary: bytes) -> bytes:
    """The dictionary as the uncompressed first block of a deflate stream, which every packed text continues."""
    length = len(dictionary)
    return b"\0" + length.to_bytes(2, "little") + (length ^ 0xFFFF).to_bytes(2, "little") + dictionary


def pack_texts(db: sqlite3.Connection) -> None:
    """Deflate the long texts one by one, so that a phone unpacks only the ones it shows.

    A packed text is a BLOB and one that would not get smaller stays TEXT, which is how the apps tell them apart
    (shared/data, sqlite/PackedText.kt). They all refer to one dictionary, without which these short texts pack badly.
    """
    columns = []
    for table, (key, names) in LONG_TEXTS.items():
        for column in names:
            rows = db.execute(f"SELECT {key}, {column} FROM {table} WHERE {column} <> '' ORDER BY 1")
            texts = {row: text.encode() for row, text in rows}
            columns.append((f"UPDATE {table} SET {column} = ? WHERE {key} = ?", texts))
    dictionary = text_dictionary([list(texts.values()) for _, texts in columns if texts])
    pack = text_packer(dictionary)
    for update, texts in columns:
        packed = ((pack(text), row) for row, text in texts.items())
        db.executemany(update, ((blob, row) for blob, row in packed if len(blob) < len(texts[row])))
    db.execute("INSERT INTO meta VALUES ('text_dictionary', ?)", (stored_block(dictionary),))


def compact_study(path: Path) -> None:
    """Keep only the Mukhtasar in the study database, and write the same bytes with every SQLite from 3.43 on.

    Android copies the database again when its hash in the manifest changes, so a file that holds the same and differs
    only by the SQLite that wrote it costs every reader a copy of 22 MB.
    """
    with closing(sqlite3.connect(path, isolation_level=None)) as db:
        db.execute("PRAGMA foreign_keys = ON")
        # Zeroes the unused bytes of a page, which else keep old content. The default differs between builds of SQLite.
        db.execute("PRAGMA secure_delete = ON")
        db.execute("DELETE FROM tafsir WHERE book <> 1")
        db.execute("DELETE FROM tafsir_book WHERE book <> 1")
        books = db.execute("SELECT book, slug FROM tafsir_book").fetchall()
        count = db.execute("SELECT count(*) FROM tafsir WHERE book = 1 AND trim(text) <> ''").fetchone()[0]
        if books != [(1, "mokhtasar")] or count != AYAHS:
            raise ValueError("Incomplete Mukhtasar tafsir")
        db.execute("BEGIN")
        pack_texts(db)
        # No app asks for the words of a root.
        db.execute("DROP INDEX word_root")
        db.execute("COMMIT")
        # Deleting rows alone leaves their pages in the distributed file.
        db.execute("VACUUM")
    with path.open("r+b") as file:
        file.seek(WRITER_VERSION_OFFSET)
        file.write(WRITER_VERSION.to_bytes(4, "big"))


def stage(source: Path, target: Path) -> None:
    manifest = json.loads((source / "manifest.json").read_text(encoding="utf-8"))
    # The WebP frames are the web reader's; the phones draw the PNGs.
    files = manifest["files"] = {name: entry for name, entry in manifest["files"].items() if not name.endswith(".webp")}
    target.mkdir(parents=True, exist_ok=False)
    for name in files:
        path = Path(name)
        if (
            ".." in path.parts
            or path.is_absolute()
            or (name not in {"quran-core.db", "quran-study.db"} and path.parts[0] not in {"fonts", "ornaments"})
        ):
            raise ValueError(f"Unexpected pack file: {name}")
        dest = target / path
        dest.parent.mkdir(parents=True, exist_ok=True)
        shutil.copyfile(source / path, dest)
    for line in (source / "lines").glob("*/*.png"):
        dest = target / line.relative_to(source)
        dest.parent.mkdir(parents=True, exist_ok=True)
        shutil.copyfile(line, dest)

    study = target / "quran-study.db"
    entry = files[study.name]
    if checksum(study) != entry["sha256"]:
        raise ValueError("Invalid study database checksum")
    compact_study(study)
    entry.update(bytes=study.stat().st_size, sha256=checksum(study))
    (target / "manifest.json").write_text(json.dumps(manifest, indent=2), encoding="utf-8")


if __name__ == "__main__":
    stage(Path(sys.argv[1]), Path(sys.argv[2]))
