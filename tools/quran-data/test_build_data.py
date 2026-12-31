"""Unit tests of the helpers of build_data.py (no inputs needed).

python3 -I tools/quran-data/test_build_data.py
"""

import gzip
import hashlib
import importlib.util
import json
import os
import sqlite3
import sys
import tempfile
import unittest
import unittest.mock
import zlib
from contextlib import closing
from pathlib import Path

# `python3 -I` does not put the script's directory on sys.path, so load the builder by file name.
_spec = importlib.util.spec_from_file_location("build_data", Path(__file__).with_name("build_data.py"))
build_data = importlib.util.module_from_spec(_spec)
sys.modules["build_data"] = build_data  # dataclasses look their module up here
_spec.loader.exec_module(build_data)


_mobile = importlib.util.spec_from_file_location("mobile_pack", Path(__file__).with_name("mobile_pack.py"))
mobile_pack = importlib.util.module_from_spec(_mobile)
_mobile.loader.exec_module(mobile_pack)


_muharrar = importlib.util.spec_from_file_location("muharrar", Path(__file__).with_name("muharrar.py"))
muharrar = importlib.util.module_from_spec(_muharrar)
_muharrar.loader.exec_module(muharrar)


class MuharrarTest(unittest.TestCase):
    def text(self, *labels: str) -> str:
        return muharrar.section_text([{"label": label} for label in labels])

    def test_a_section_becomes_study_text_without_the_signs_of_its_notes(self):
        nodes = [
            {"identifier": "section-9", "label": "\u00a0المعنى الإجمالي:"},
            {"label": "يخبر الله "},
            {"label": muharrar.NOTE},
            {"label": " ."},
            {"label": "\n"},
            {"label": "﴿"},
            {"label": "رَبِّ"},
            {"label": "﴾"},
            {"label": ": السيِّد "},
            {"label": muharrar.NOTE},
            {"label": " والمالك"},
            {"identifier": "section-10", "label": "بلاغة الآيات:"},
            {"label": "فيه التفات"},
        ]
        self.assertEqual(
            muharrar.section_text(nodes),
            "*المعنى الإجمالي:*\nيخبر الله.\n﴿رَبِّ﴾: السيِّد والمالك\n\n*بلاغة الآيات:*\nفيه التفات",
        )

    def test_the_star_between_quoted_ayahs_is_no_markup(self):
        self.assertEqual(self.text("الْعَالَمِينَ * رَبِّ"), "الْعَالَمِينَ ٭ رَبِّ")

    def test_markup_or_an_icon_in_the_text_is_no_text(self):
        for label in ("{قوله}", "\uf114", "أ*ب"):
            with self.assertRaises(ValueError):
                self.text(label)

    def test_a_note_the_app_left_in_the_text_is_left_out(self):
        for labels in (
            ("توكيد [342] يُنظر: ((تفسير الزمخشري)) (1/117). .",),
            ("توكيد ", "[375] يُنظر: ((تفسير الرازي)) (27/590). ", "."),
            ("توكيد ", "رواه الترمذيُّ (3537)، ينظر: ((تخريج المسند)) (9/18).  ", "."),
            ("توكيد ", muharrar.NOTE, "13", "] يُنظر: ((تفسير ابن عثيمين)) (2/", "11", "6). ."),
            ("توكيد [474] ", muharrar.NOTE, "."),
        ):
            self.assertEqual(self.text(*labels), "توكيد.")
        self.assertEqual(self.text("نشر [340] اللف: كذا. يُنظر: ((الإتقان)) (3/320). ؛ لأنَّه [341]."), "نشر؛ لأنَّه.")
        self.assertEqual(self.text("سُورةِ (هودٍ) ", "[69]", "، وسُورةِ"), "سُورةِ (هودٍ) [69]، وسُورةِ")
        self.assertEqual(self.text("﴿الْهَدْيِ﴾", " البقرة: 196]."), "﴿الْهَدْيِ﴾ [البقرة: 196].")

    def test_signs_around_the_text_between_two_ayahs_are_found_and_turned(self):
        wrong = "- قولُه: إِذْ﴿ هنا، وقال: ﴾مِنْ﴿ للتَّعليلِ.﴾\nثم ﴿رَبِّ﴾"
        self.assertTrue(muharrar.faults(wrong))
        right = muharrar.turned(wrong, "قولُه: إِذْ﴿", "قولُه: ﴿إِذْ﴾")
        self.assertEqual(right, "- قولُه: ﴿إِذْ﴾ هنا، وقال: ﴿مِنْ﴾ للتَّعليلِ.\nثم ﴿رَبِّ﴾")
        self.assertEqual(muharrar.faults(right + " ﴿قُلْ...﴾ [هود: 1]"), [])
        for fault in ("الظَّالِمِينَ﴿.﴾", "﴿مِنْ", "﴿إِذْ﴾﴿ ليست ظرفًا.﴾", "البقرة: 196]", "((التبيان)) (ص: 18)"):
            self.assertTrue(muharrar.faults(fault), fault)

    def test_a_short_ayah_more_or_less_is_another_section(self):
        surah = [
            "حم",
            "تنزيل الكتاب من الله العزيز الحكيم " * 9,
            "ان في السماوات لايات للمؤمنين " * 9,
            "ذلك الفوز",
            "كلا",
        ]
        self.assertTrue(muharrar.is_same(" ".join(surah[:4]), 1, 4, surah))
        for first, last in ((2, 4), (1, 3), (1, 5)):
            self.assertFalse(muharrar.is_same(" ".join(surah[:4]), first, last, surah), (first, last))

    def test_a_heading_without_text_is_left_out(self):
        heading = {"identifier": "section-1", "label": "الفوائد التربوية:"}
        last = [{"identifier": "section-2", "label": "بلاغة الآيات:"}, {"label": "فيه التفات"}]
        for nothing in ([], [{"label": "\n"}], [{"label": "."}]):
            self.assertEqual(muharrar.section_text([heading, *nothing, *last]), "*بلاغة الآيات:*\nفيه التفات")

    def test_the_ayahs_come_from_the_title_and_else_from_the_words_shown(self):
        for title, ayahs in {
            "الآيات (26-29)": (26, 29),
            "الآيات (243 - 252)": (243, 252),
            "الآيتان: (29- 30)": (29, 30),
            "الآية: (28)": (28, 28),
        }.items():
            self.assertEqual(muharrar.ayah_range(title, "", []), ayahs)
        surah = ["قل هو الله احد", "الله الصمد", "لم يلد ولم يولد"]
        for shown in ("﴿قُلْ هُوَ اللَّهُ أَحَدٌ * اللَّهُ الصَّمَدُ﴾", "﴿قُلْ هُوَ اللَّهُ أَحَدٌ (1) اللَّهُ الصَّمَدُ (2)﴾."):
            self.assertEqual(muharrar.ayah_range("", shown, surah), (1, 2))


class MuharrarBuildTest(unittest.TestCase):
    """The file from two sections of a surah of four ayahs, then the same with one fault each."""

    MEANING = f"*المعنى الإجمالي:*\n{('معنى ' * 300).strip()}"
    AYAHS = ("قل هو الله احد", "الله الصمد", "لم يلد ولم يولد", "ولم يكن له كفوا احد")

    def section(self, title: str, shown: tuple[int, ...], text: str) -> dict:
        ayahs = " ".join(f"{self.AYAHS[ayah - 1]} ({ayah})" for ayah in shown)
        return {
            "nodes": [
                {"depth": 1, "label": f"{muharrar.MENU}, سورة الإخلاص"},
                {"depth": 1, "label": title},
                {"depth": 1, "identifier": muharrar.AYAHS},
                {"depth": 2, "label": f"﴿{ayahs}﴾"},
                {"depth": 2, "identifier": "section-1", "label": "المعنى الإجمالي:"},
                {"depth": 2, "label": "معنى " * 300},
                {"depth": 2, "identifier": "section-2", "label": "تفسير الآيات:"},
                {"depth": 2, "label": text},
            ]
        }

    def build(self, *sections: dict) -> dict:
        with tempfile.TemporaryDirectory() as folder:
            scratch = Path(folder)
            with sqlite3.connect(scratch / "core.db") as db:
                db.execute("CREATE TABLE surah(surah, name_ar, ayah_count)")
                db.execute("CREATE TABLE ayah(ayah_key, text_imlaei)")
                db.execute("INSERT INTO surah VALUES (1, 'الإخلاص', 4)")
                db.executemany("INSERT INTO ayah VALUES (?, ?)", enumerate(self.AYAHS, 1001))
            db.close()
            for i, section in enumerate(sections):
                (scratch / f"{i:04}.json.gz").write_bytes(gzip.compress(json.dumps(section).encode()))
            # الفاتحة has other ayahs over it, and this surah has its number.
            with unittest.mock.patch.object(muharrar, "SHOWN", {}):
                muharrar.build(scratch, scratch / "core.db")
            return json.loads(gzip.decompress((scratch / "muharrar.jsonl.gz").read_bytes()))

    def test_every_ayah_leads_to_its_section(self):
        first, second = "شرح " * 300, "بيان " * 300
        chapter = self.build(self.section("الآيتان (1-2)", (1, 2), first), self.section("الآيات (3-4)", (3, 4), second))
        self.assertEqual(chapter["verses"], {"1": 1, "2": 1, "3": 3, "4": 3})
        self.assertEqual(
            chapter["passages"]["3"], f"*الآيات (3-4)*\n\n{self.MEANING}\n\n*تفسير الآيات:*\n{second.strip()}"
        )

    def test_a_section_that_is_cut_doubled_missing_or_of_other_ayahs_stops_it(self):
        text, other = "شرح " * 300, "بيان " * 300
        whole = self.section("الآيتان (1-2)", (1, 2), text)
        before_tafsir = self.section("الآيتان (3-4)", (3, 4), "")
        before_tafsir["nodes"] = before_tafsir["nodes"][:-2]
        for problem, sections in {
            "cut short": (whole, self.section("الآيتان (3-4)", (3, 4), "")),
            "cut short, 1": (whole, before_tafsir),
            "the same text": (whole, self.section("الآيتان (3-4)", (3, 4), text)),
            "2 ayahs missing": (whole,),
            "other ayahs": (whole, self.section("الآيتان (3-4)", (4,), other)),
        }.items():
            with self.subTest(problem), self.assertRaisesRegex(SystemExit, problem):
                self.build(*sections)


class MobilePackTest(unittest.TestCase):
    def test_only_mukhtasar_is_staged_and_the_original_is_unchanged(self):
        with tempfile.TemporaryDirectory() as folder:
            source = Path(folder)
            study = source / "quran-study.db"
            db = sqlite3.connect(study)
            db.executescript(Path(__file__).with_name("schema").joinpath("study.sql").read_text())
            db.executescript("""
                INSERT INTO tafsir_book VALUES (1, 'mokhtasar', '', ''), (2, 'moyassar', '', '');
                INSERT INTO tafsir VALUES (1001, 1, 'brief'), (1001, 2, 'optional');
                INSERT INTO word_text VALUES (1, 'x');
            """)
            long = "إعراب الكلمة وتصريفها. " * 40
            db.execute("INSERT INTO ayah_study VALUES (1001, ?, NULL, '')", (long,))
            surah = "surah, virtues, revelation_order, period, ayah_count"
            db.execute(f"INSERT INTO surah_study ({surah}) VALUES (1, ?, 5, '', 7)", (long,))
            db.commit()
            db.close()
            original = study.read_bytes()
            (source / "downloadable-tafsirs").mkdir()
            (source / "downloadable-tafsirs/extra.db").touch()
            files = {
                study.name: {"sha256": hashlib.sha256(original).hexdigest()},
                "quran-core.db": {},
                "ornaments/chapter_header.webp": {},
            }
            (source / "quran-core.db").touch()
            (source / "ornaments").mkdir()
            (source / "ornaments/chapter_header.webp").touch()
            (source / "manifest.json").write_text(json.dumps({"files": files}))
            with self.assertRaisesRegex(ValueError, "Incomplete"):
                mobile_pack.stage(source, source / "incomplete")
            target = source / "phone"
            with unittest.mock.patch.object(mobile_pack, "AYAHS", 1):
                mobile_pack.stage(source, target)
            self.assertEqual(study.read_bytes(), original)
            self.assertFalse((target / "downloadable-tafsirs").exists())
            self.assertFalse((target / "ornaments").exists())
            copy = target / study.name
            staged = json.loads((target / "manifest.json").read_text())["files"]
            self.assertEqual(set(staged), {study.name, "quran-core.db"})
            entry = staged[study.name]
            self.assertEqual(entry["bytes"], copy.stat().st_size)
            self.assertEqual(entry["sha256"], hashlib.sha256(copy.read_bytes()).hexdigest())
            db = sqlite3.connect(copy)
            self.assertEqual(db.execute("SELECT slug FROM tafsir_book").fetchall(), [("mokhtasar",)])
            self.assertEqual(db.execute("SELECT text FROM tafsir").fetchall(), [("brief",)])
            # A text that packing would not shorten stays as it is; the others come back whole.
            self.assertEqual(db.execute("SELECT body FROM word_text").fetchone(), ("x",))
            self.assertEqual(db.execute("SELECT nozool, tajweed_notes FROM ayah_study").fetchone(), (None, ""))
            (block,) = db.execute("SELECT value FROM meta WHERE key = 'text_dictionary'").fetchone()
            for column in ("irab FROM ayah_study", "virtues FROM surah_study"):
                (packed,) = db.execute(f"SELECT {column}").fetchone()
                self.assertIsInstance(packed, bytes)
                self.assertEqual(zlib.decompress(block + packed, -zlib.MAX_WBITS)[len(block) - 5 :].decode(), long)
            db.close()

    def test_a_text_is_packed_to_the_bytes_that_the_apps_are_tested_with(self):
        # PackedTextTest of shared/data reads these. A zlib that packs otherwise would also change the hash of the study
        # database, and Android would copy it again for nothing.
        dictionary = "(الْحَمْدُ) مبتدأ مرفوع وعلامة رفعه الضمة الظاهرة".encode()
        self.assertEqual(mobile_pack.stored_block(dictionary), bytes.fromhex("005a00a5ff") + dictionary)
        self.assertEqual(
            mobile_pack.text_packer(dictionary)("(رَبِّ) نعت مجرور وعلامة جره الكسرة الظاهرة".encode()).hex(),
            "d3002ae9bbb1e2e6849b138126b6ddd8796315c8b43540e18e1b1bd14c038942ccbad97c6333483b9a6900",
        )

    def test_a_long_text_is_packed_with_a_full_dictionary_to_the_bytes_that_the_apps_are_tested_with(self):
        dictionary = "".join(f"{n} " for n in range(10_000)).encode()[: mobile_pack.DICTIONARY_BYTES]
        opening = "".join(f"{n} " for n in range(200, 220))
        text = ((opening + "بيان " * 3555) * 2 + opening).encode()
        self.assertGreater(len(text), mobile_pack.DICTIONARY_BYTES)
        block = mobile_pack.stored_block(dictionary)
        self.assertEqual(block[:5].hex(), "000080ff7f")
        packed = mobile_pack.text_packer(dictionary)(text)
        self.assertEqual(
            packed.hex(),
            "eddd310d0030080030f71c33c224819b99e021eb57179dded4ebf6a9ec00000000000000000000000000000000000000"
            "00000000000000000000000000000000000000000000000000000000000000000000000000000000000080afa1520700"
            "000000000000000000000000000000000000000000000000000000000000000000000000000000000000000000000000"
            "0000000000000000000000800595fa03",
        )
        self.assertEqual(zlib.decompress(block + packed, -zlib.MAX_WBITS)[len(dictionary) :], text)

    def compacted(self, *, zeroes: bool, last_text: str) -> bytes:
        """The file that a build of SQLite makes that zeroes unused bytes by default, or does not."""
        ayahs = 500
        with tempfile.TemporaryDirectory() as folder:
            study = Path(folder) / "quran-study.db"
            with closing(sqlite3.connect(study)) as db:
                db.executescript(Path(__file__).with_name("schema").joinpath("study.sql").read_text())
                db.execute("INSERT INTO tafsir_book VALUES (1, 'mokhtasar', '', ''), (2, 'moyassar', '', '')")
                # Enough rows for index pages that are split, where the old content stays behind.
                texts = [("text " * (n % 90)) + "." for n in range(ayahs - 1)] + [last_text]
                for book in (1, 2):
                    rows = [(1000 + n, book, text) for n, text in enumerate(texts)]
                    db.executemany("INSERT INTO tafsir VALUES (?, ?, ?)", rows)
                db.executemany("INSERT INTO word_text VALUES (?, ?)", enumerate(texts))
                db.commit()

            connect = sqlite3.connect

            def connect_with_default(*args, **options):
                db = connect(*args, **options)
                db.execute(f"PRAGMA secure_delete = {'ON' if zeroes else 'OFF'}")
                return db

            with (
                unittest.mock.patch.object(mobile_pack, "AYAHS", ayahs),
                unittest.mock.patch.object(mobile_pack.sqlite3, "connect", connect_with_default),
            ):
                mobile_pack.compact_study(study)
            return study.read_bytes()

    def test_the_study_database_has_the_same_bytes_whatever_sqlite_wrote_it(self):
        zeroed = self.compacted(zeroes=True, last_text="same")
        self.assertTrue(zeroed == self.compacted(zeroes=False, last_text="same"), "the files differ")
        self.assertEqual(int.from_bytes(zeroed[96:100], "big"), mobile_pack.WRITER_VERSION)
        # One changed letter is a change of the file: the readers must get it.
        self.assertFalse(zeroed == self.compacted(zeroes=True, last_text="sane"), "the change is lost")


def has_webp() -> bool:
    try:
        from PIL import features  # noqa: PLC0415 - Pillow is optional for the other tests
    except ImportError:
        return False
    return features.check("webp")


@unittest.skipUnless(has_webp(), "needs Pillow with WebP")
class WebOrnamentsTest(unittest.TestCase):
    def test_the_webp_frames_have_the_pixels_of_the_pngs(self):
        from PIL import Image  # noqa: PLC0415 - Pillow is optional for the other tests

        with tempfile.TemporaryDirectory() as folder:
            out = Path(folder)
            (out / "ornaments").mkdir()
            # A half-transparent pixel and a transparent one with a colour: both must survive.
            pixels = [(136, 88, 34, 255), (136, 88, 34, 128), (10, 20, 30, 0), (0, 0, 0, 0)]
            for suffix in ("", "_night"):
                image = Image.new("RGBA", (2, 2))
                image.putdata(pixels)
                image.save(out / f"ornaments/chapter_header{suffix}.png")
            written = build_data.write_web_ornaments(out)
            self.assertEqual(written, ["ornaments/chapter_header.webp", "ornaments/chapter_header_night.webp"])
            with Image.open(out / written[1]) as copy:
                self.assertEqual(copy.format, "WEBP")
                self.assertEqual(list(copy.convert("RGBA").getdata()), pixels)


class KeysTest(unittest.TestCase):
    def test_ayah_and_word_keys(self):
        self.assertEqual(build_data.ayah_key(2, 255), 2255)
        self.assertEqual(build_data.ayah_key(114, 6), 114006)
        self.assertEqual(build_data.word_key(2, 255, 3), 2255003)
        self.assertEqual(build_data.word_key(114, 6, 3), 114006003)

    def test_quarter_number(self):
        self.assertEqual(build_data.quarter_number(1, 1), 1)
        self.assertEqual(build_data.quarter_number(1, 4), 4)
        self.assertEqual(build_data.quarter_number(2, 1), 5)
        self.assertEqual(build_data.quarter_number(60, 4), 240)


class TextTest(unittest.TestCase):
    def test_normalize_only_folds_hamza_alefs(self):
        self.assertEqual(build_data.normalize("أإآ ة ى ؤ ئ ء"), "ااا ة ى ؤ ئ ء")

    def test_strip_harakat(self):
        self.assertEqual(build_data.strip_harakat("لَا"), "لا")
        self.assertEqual(build_data.strip_harakat("ٱللَّهِ"), "الله")

    def test_opening_words_skip_the_hizb_sign(self):
        text = "۞ إِنَّ ٱللَّهَ لَا يَسۡتَحۡيِۦٓ"
        self.assertEqual(build_data.opening_words(text, 2), "إِنَّ ٱللَّهَ")

    def test_opening_words_rejects_too_many_words(self):
        with self.assertRaises(build_data.CheckFailed):
            build_data.opening_words("الٓمٓ", 2)


class StudyTextTest(unittest.TestCase):
    def test_line_ends_become_lf_and_the_markup_is_kept(self):
        text = "*فضائل السورة*\r\nعن {الْكَوْثَرَ} ¬انظر: (5/ 449).¥\r_تنبيه_\n"
        self.assertEqual(build_data.study_text(text), "*فضائل السورة*\nعن {الْكَوْثَرَ} ¬انظر: (5/ 449).¥\n_تنبيه_")

    def test_the_source_ways_of_saying_none_are_null(self):
        for none in (None, "", "  ", "-", "0", "لا يوجد", " لا يوجد\r\n", "ــــــــــــ"):
            self.assertIsNone(build_data.study_text(none), repr(none))

    def test_values_that_only_contain_a_marker_are_kept(self):
        self.assertEqual(build_data.study_text("ا/ل/م/و/هـ/ي"), "ا/ل/م/و/هـ/ي")
        self.assertEqual(build_data.study_text("47/122/134/141"), "47/122/134/141")
        self.assertEqual(build_data.study_text("10"), "10")

    def test_a_zero_count_is_null(self):
        self.assertIsNone(build_data.study_count(0))
        self.assertIsNone(build_data.study_count(None))
        self.assertEqual(build_data.study_count(284), 284)
        with self.assertRaises(build_data.CheckFailed):
            build_data.study_count("284")

    def test_a_benefit_loses_its_bullet_and_whitespace(self):
        self.assertEqual(build_data.benefit_text("• تفاوت مراتب الخلق. "), "تفاوت مراتب الخلق.")
        self.assertEqual(build_data.benefit_text("•أولًا\r\nثانيًا"), "أولًا\nثانيًا")

    def test_a_benefit_without_bullet_or_text_fails(self):
        with self.assertRaisesRegex(build_data.CheckFailed, "bullet"):
            build_data.benefit_text("تفاوت مراتب الخلق.")
        with self.assertRaisesRegex(build_data.CheckFailed, "empty"):
            build_data.benefit_text(" • ")

    def test_word_statistics_of_two_roots_have_no_single_value(self):
        self.assertEqual(build_data.word_stat(2851, "أله", "1:1:2"), 2851)
        self.assertIsNone(build_data.word_stat("أم: 137، ما: 2591", "أم/ما", "6:143:14"))
        with self.assertRaisesRegex(build_data.CheckFailed, "1:1:2"):
            build_data.word_stat("2851", "أله", "1:1:2")


class GeometryTest(unittest.TestCase):
    def test_inner_width_is_rebased_onto_the_full_line(self):
        f = build_data.inner_to_line_fraction
        self.assertAlmostEqual(f(0, 30, 20), 30 / 1080)
        self.assertAlmostEqual(f(100, 30, 20), 1060 / 1080)
        self.assertAlmostEqual(f(50, 30, 20), (30 + 515) / 1080)

    def test_fraction_rounds_float32_noise(self):
        self.assertEqual(build_data.fraction(0.24449999630451202), 0.2445)

    def test_rect_pages_move_on_when_the_line_goes_down(self):
        self.assertEqual(build_data.assign_rect_pages(10, [13, 14, 0, 1]), [10, 10, 11, 11])


class SurahsKtTest(unittest.TestCase):
    def test_parses_the_real_surahs_file(self):
        names = build_data.parse_transliterations(build_data.DEFAULTS["surahs_kt"].read_text(encoding="utf-8"))
        self.assertEqual(names[2], "Al-Baqarah")
        self.assertEqual(names[3], "Ali 'Imran")
        self.assertEqual(len(names), 114)

    def test_rejects_an_incomplete_list(self):
        with self.assertRaises(build_data.CheckFailed):
            build_data.parse_transliterations('SurahInfo(1, "الفاتحة", "Al-Fatihah", "The Opener", 7, MAKKAH)')


class QuarterOverridesTest(unittest.TestCase):
    def test_an_override_replaces_the_known_bad_value(self):
        row = {"najmStart": "26-102", "pageNo": 371}
        fixed = build_data.apply_overrides(row, {"najmStart": ("26-102", "26-111")}, "quarter 149")
        self.assertEqual(fixed, {"najmStart": "26-111", "pageNo": 371})
        self.assertEqual(row["najmStart"], "26-102")

    def test_an_override_of_a_corrected_source_fails(self):
        with self.assertRaisesRegex(build_data.CheckFailed, "drop the override"):
            build_data.apply_overrides({"najmStart": "26-111"}, {"najmStart": ("26-102", "26-111")}, "quarter 149")

    def test_the_overrides_name_both_columns_of_a_quarter_start(self):
        overrides = build_data.QUARTER_START_OVERRIDES
        self.assertEqual(overrides[82], {"FirstAyahNoOfRub3": (1345, 1346)})
        self.assertEqual(overrides[149]["najmStart"], ("26-102", "26-111"))
        # The whole of 26:111 after the hizb sign.
        text = "۞ قَالُوٓاْ أَنُؤۡمِنُ لَكَ وَٱتَّبَعَكَ ٱلۡأَرۡذَلُونَ"
        count = overrides[149]["NoOfWordInPartOfStartingAyah"][1]
        self.assertEqual(build_data.opening_words(text, count), text.removeprefix("۞ "))


class ResearchDirTest(unittest.TestCase):
    def test_the_environment_names_the_research_dir(self):
        with unittest.mock.patch.dict(os.environ, {build_data.RESEARCH_DIR_ENV: "/research"}):
            args = build_data.parse_args([])
        self.assertEqual(args.surah_db, Path("/research/surahapp-re/01-database/surah_app_v34_decoded.db"))
        self.assertEqual(args.hafs_font, Path("/research/surahapp-re/03-assets/fonts/Hafs_18.ttf"))

    def test_the_option_wins_and_explicit_inputs_are_kept(self):
        with unittest.mock.patch.dict(os.environ, {build_data.RESEARCH_DIR_ENV: "/research"}):
            args = build_data.parse_args(["--research-dir", "/other", "--realm-dump", "/dump.json"])
        self.assertEqual(args.ayah_apk, Path("/other/ayahapp-re/00-original/apk/base.apk"))
        self.assertEqual(args.realm_dump, "/dump.json")

    def test_without_a_setting_the_main_checkout_holds_the_inputs(self):
        with unittest.mock.patch.dict(os.environ):
            os.environ.pop(build_data.RESEARCH_DIR_ENV, None)
            research = build_data.default_research_dir()
        # In a linked worktree this is the main checkout, never a folder outside the repository's checkouts.
        self.assertTrue((research / ".git").exists(), research)


class DatabaseTest(unittest.TestCase):
    def test_verification_closes_both_databases_even_on_failure(self):
        connections = []
        connect = sqlite3.connect

        def track(*args, **kwargs):
            db = connect(*args, **kwargs)
            connections.append(db)
            return db

        with tempfile.TemporaryDirectory() as tmp:
            schema = Path(tmp) / "schema.sql"
            schema.write_text("PRAGMA page_size=4096; CREATE TABLE item(id INTEGER PRIMARY KEY);")
            path = Path(tmp) / "pack #1.db"
            db = connect(path)
            db.executescript(schema.read_text())
            db.close()
            with (
                unittest.mock.patch.object(sqlite3, "connect", track),
                self.assertRaisesRegex(build_data.CheckFailed, "item has 0 rows"),
            ):
                build_data.verify_db(path, schema, {"item": 1}, build_data.Report())
            self.assertEqual(len(connections), 2)
            for db in connections:
                with self.assertRaises(sqlite3.ProgrammingError):
                    db.execute("SELECT 1")


class ChecksTest(unittest.TestCase):
    def test_check_raises_with_the_message(self):
        with self.assertRaisesRegex(build_data.CheckFailed, "pages: 603"):
            build_data.check(False, "pages: 603")
        build_data.check(True, "never raised")


if __name__ == "__main__":
    unittest.main()
