# quran-data: the offline data pack

The app reads the mushaf and everything around it from a data pack: two read-only SQLite databases, the line
images of the mushaf pages, a few ornament bitmaps and fonts. `build_data.py` builds that pack from the data of
two existing apps:

- **Surah** (com.surahapp, [surahapp.com](https://surahapp.com)): ayah and word texts, the word-by-word study
  (meaning, i'rab, sarf, rasm, qiraat, translation), six tafsirs, quarters, sajdahs, and the word tap boxes of
  its mushaf layout.
- **Ayah** (com.ayah): the mushaf line images, the marker, title and page-number frames and the fonts (from its
  APK), and the page geometry of the 1441 AH edition (from an export of its `quran.realm`): highlight rects,
  ayah markers, surah title frames, topic sections, and the juz, surah and quarter titles of the page header and
  footer.

## Licensing

The pack contains material from the Surah app (surahapp.com) and the Ayah app, used with the permission of their
owners for this app. It is **not** open data. The pack, its inputs and anything derived from them must never be
committed to this public repository. The default output folder `build/` is git-ignored, and so is
`realm/work/`. Only the build tools and the schemas live here.

## Inputs

| Option | Default | What |
|---|---|---|
| `--surah-db` | `…/surahapp-re/01-database/surah_app_v34_decoded.db` | Surah app database with the decoded layout table `WordCoordinateDecoded` |
| `--ayah-apk` | `…/ayahapp-re/00-original/apk/base.apk` | Ayah app APK: `assets/quran-images/{page}/{line}.png` and `assets/*.ttf` |
| `--ayah-split-apk` | `…/ayahapp-re/00-original/apk/split_config.xxhdpi.apk` | Ayah xxhdpi split: the frame bitmaps (day and night) |
| `--realm-dump` | `…/ayahapp-re/04-realm/ayah_realm_dump.json` | JSON export of Ayah's `quran.realm`; see [realm/README.md](realm/README.md) to regenerate it |
| `--surahs-kt` | `shared/core/…/core/Surahs.kt` | the transliterated surah names (`Al-Baqarah`), so the app has one list of them |
| `--out` | `build/quran-pack` | the pack is written to `<out>/quran-data/` |

`…` is `/Users/goldentik/Documents/quran`, the research checkout. The inputs are opened read-only.

## Run

Python 3.11 or newer, standard library only:

```sh
python3 -I tools/quran-data/build_data.py                  # all defaults
python3 -I tools/quran-data/build_data.py --out /some/dir  # elsewhere
python3 -I tools/quran-data/test_build_data.py             # unit tests of the helpers
```

A build takes a few seconds. `built_at` is the current UTC time; set `SOURCE_DATE_EPOCH` to get
byte-identical databases from the same inputs.

The Android app packs `<quran.packDir>/quran-data` as APK assets when that folder exists. `quran.packDir` is a
Gradle property and defaults to `build/quran-pack` of the repository, so after a default build nothing else is
needed. From a git worktree, point it at the pack of the main checkout:

```sh
./gradlew :apps:android:assembleDebug -Pquran.packDir=/Users/goldentik/Documents/quran/build/quran-pack
```

Without a pack the APK still builds; the app then reports the pack as missing.

## Output

```
<out>/quran-data/
  manifest.json                 {"schema_version": 1, "built_at": …,
                                 "files": {"<path>": {"bytes": n, "sha256": "…"}},   databases, ornaments, fonts
                                 "directories": {"lines": {"files": n, "bytes": n}}} the line images, as a group
  quran-core.db                 schema/core.sql      ~10 MB
  quran-study.db                schema/study.sql     ~150 MB (plain TEXT, no compression)
  lines/{page}/{line}.png       9,046 Ayah line images, 1440×232, byte-identical (~100 MB)
  ornaments/{name}.png          verse_marker, chapter_header, page_marker, quarter_marker_left, quarter_marker_right
  ornaments/{name}_night.png    the night variant of each of them
  fonts/{name}.ttf              quran_numbers, quran_titles, hafs_smart_08
```

The databases are created by executing the frozen schema files in `schema/`, then filled and `VACUUM`ed
(page size 4096). The pack is assembled in `<out>/.quran-data.partial` and swapped in only when every check
passed, so a failed build leaves the previous pack in place.

### Where each table comes from

| Table | Source |
|---|---|
| `surah` | names and title glyphs: realm chapters; transliteration: `Surahs.kt`; revelation, ayah count, pages: Surah `surah_stats`, `SurahMatrix` |
| `juz` | titles: realm parts; start: first quarter of the juz |
| `quarter` | Surah `QuranNajm`; titles: realm quarters; `start_text`: the first words of the ayah's uthmani text |
| `page` | realm pages (header juz, header surahs, the quarter that starts on the page); first and last ayah from the ayahs on the page |
| `page_line` | type: Surah `pageLineInfo`; `is_empty`: the 14 transparent 148-byte images (pages 1 and 2) |
| `word_box` | Surah `WordCoordinateDecoded` (words only), x re-based from the page's inner width to the full line: `(pad_left + pct/100 × (1080 − pad_left − pad_right)) / 1080` with the page's `linePaddingLR` |
| `ayah` | texts: Surah `QuranWordInfo`; page, section: realm verses; juz, quarter: `QuranNajm` boundaries |
| `ayah_rect` | realm `h1441`; lines made 1-based; the page of each rect is found by walking the rects from the ayah's start page |
| `ayah_marker`, `surah_header` | realm `m1441`, `chapterHeaders["1441"]` |
| `sajdah` | Surah `sajdah_info` |
| `word`, `word_text` | Surah `QuranWordInfo`, `word_statistics`, `word_content_*`, `qeraat_info`; long texts de-duplicated |
| `ayah_study` | Surah `ayah_content_irab`, `ayah_content_nozool`, `ayah_content_tajweed` |
| `tafsir_book`, `tafsir` | Surah `QuranTafseer.Mukhtasarar` and `tafsir_{moyassar,saadi,baghawy,katheer,tabary}` |

Source quirks the builder handles:

- **2:1** is stored as the basmala (words 1–4) plus «الم» (word 5). The four basmala words have no study rows; they
  get the study data of 1:1:1–4. They sit on the basmala line, which Ayah does not highlight as part of 2:1.
- **`qeraat_info`** has 50:35:3 twice and lacks 43:20:3. The second row is the imala note of «شَاءَ» and is
  re-keyed to 43:20:3. Rows are joined by key, never by order.
- `wordWithOutHaraqah` is missing for 9 words; their plain text is derived by stripping the harakat.
- Ayah lines are 0-based, the pack's are 1-based. Horizontal fractions stay 0 = left … 1 = right.

## Checks

The build stops with exit status 1 and `CHECK FAILED: …` when any of these does not hold:

- counts: 604 pages, 9,060 line slots, 14 empty line images (exactly the slots without layout items),
  9,046 copied images, 114 surahs and surah headers, 30 juz, 240 quarters, 15 sajdahs, 6,236 ayahs, markers
  and sections, 77,436 words and word boxes, 77,432 rows in every word study table, 6 × 6,236 tafsir rows with
  text, 6,236 `ayah_study` rows;
- every page has at least one `ayah_rect`, every rect lands on a page that has words of its ayah, and each
  ayah's marker is on its last rect's line, where Surah has its ayah-end item;
- Surah and Ayah agree on every ayah's start page, every marker's page and line, every surah header's page and
  line, every quarter's page (Surah, realm footer and ayah page), every page's juz and ayah range
  (`PageMatrix`), and every surah's page range and ayah count;
- ayah number glyphs are `U+E900 + ayah − 1`; quarter numbers match the realm titles;
- Surah's `normalizedText` equals its plain text with أ إ آ folded, for all ayahs;
- word boxes: every word's centre lies inside its ayah's rects on the same page and line, and at most 0.5 % of
  the boxes stick out by more than 0.005 of the line width (Surah boxes overlap their neighbours slightly);
  Surah's ayah-end boxes are on average within 0.002 of Ayah's marker centres;
- each database has exactly the schema of its `schema/*.sql` file, page size 4096, passes `integrity_check`
  and `foreign_key_check`, and has no NULL in a NOT NULL column.

## Looking at a page

`render_page.py` draws one page from a built pack only (section shading, marker frames and numbers, surah title
frames, line images, footer frame), with the Ayah app's geometry on a 1080×2340 screen. `--boxes` outlines the
word boxes and ayah rects. It needs Pillow:

```sh
python3 -I tools/quran-data/render_page.py 50 --pack build/quran-pack --out /tmp/page50.png --boxes
```
