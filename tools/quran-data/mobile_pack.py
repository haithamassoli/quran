"""Stage a phone pack without changing the full study database used by the web reader."""

import hashlib
import json
import shutil
import sqlite3
import sys
from contextlib import closing
from pathlib import Path

AYAHS = 6236

# Bytes 96 to 99 of an SQLite file: the version of the library that wrote it last. SQLite only writes it. This is the
# one in the phone packs of release 1.5.0, whose readers keep their copy.
WRITER_VERSION_OFFSET = 96
WRITER_VERSION = 3_054_000


def checksum(path: Path) -> str:
    # Xcode can supply Python 3.9, before hashlib.file_digest.
    digest = hashlib.sha256()
    with path.open("rb") as stream:
        while chunk := stream.read(1024 * 1024):
            digest.update(chunk)
    return digest.hexdigest()


def compact_study(path: Path) -> None:
    """Keep only the Mukhtasar in the study database, and write the same bytes with every SQLite from 3.43 on.

    Android copies the database again when its hash in the manifest changes, so a file that holds the same and differs
    only by the SQLite that wrote it costs every reader a copy of 54 MB.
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
