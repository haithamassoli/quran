"""Unit tests of the pure helpers of build_data.py (no inputs needed).

    python3 -I tools/quran-data/test_build_data.py
"""

import importlib.util
import sys
import unittest
from pathlib import Path

# `python3 -I` does not put the script's directory on sys.path, so load the builder by file name.
_spec = importlib.util.spec_from_file_location("build_data", Path(__file__).with_name("build_data.py"))
build_data = importlib.util.module_from_spec(_spec)
sys.modules["build_data"] = build_data  # dataclasses look their module up here
_spec.loader.exec_module(build_data)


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


class ChecksTest(unittest.TestCase):
    def test_check_raises_with_the_message(self):
        with self.assertRaisesRegex(build_data.CheckFailed, "pages: 603"):
            build_data.check(False, "pages: 603")
        build_data.check(True, "never raised")


if __name__ == "__main__":
    unittest.main()
