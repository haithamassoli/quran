"""Unit tests of the helpers of build_data.py (no inputs needed).

python3 -I tools/quran-data/test_build_data.py
"""

import hashlib
import importlib.util
import json
import os
import sqlite3
import sys
import tempfile
import unittest
import unittest.mock
from pathlib import Path

# `python3 -I` does not put the script's directory on sys.path, so load the builder by file name.
_spec = importlib.util.spec_from_file_location("build_data", Path(__file__).with_name("build_data.py"))
build_data = importlib.util.module_from_spec(_spec)
sys.modules["build_data"] = build_data  # dataclasses look their module up here
_spec.loader.exec_module(build_data)


_mobile = importlib.util.spec_from_file_location("mobile_pack", Path(__file__).with_name("mobile_pack.py"))
mobile_pack = importlib.util.module_from_spec(_mobile)
_mobile.loader.exec_module(mobile_pack)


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
                INSERT INTO word_text VALUES (1, 'preserved');
            """)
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
            self.assertEqual(db.execute("SELECT body FROM word_text").fetchone(), ("preserved",))
            db.close()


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

    def test_rect_pages_stay_on_the_start_page(self):
        self.assertEqual(build_data.assign_rect_pages(10, [2, 3, 4]), [10, 10, 10])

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
