# quran-data: the offline data pack

The app reads the mushaf and everything around it from a data pack: two read-only SQLite databases, the line
images of the mushaf pages, a few ornament bitmaps and fonts. `build_data.py` builds that pack from the data of
two existing apps:

- **Surah** (com.surahapp, [surahapp.com](https://surahapp.com)): ayah and word texts, the word-by-word study
  (meaning, i'rab, sarf, rasm, qiraat, word and root statistics), six tafsirs, the surah study (names,
  revelation, virtues, goals, ayah counts, statistics), the benefits of each page, quarters, sajdahs, and the word
  tap boxes of its mushaf layout.
- **Ayah** (com.ayah): the mushaf line images, the marker, bookmark badge, title and page-number frames and the number
  and title fonts (from its APK), and the page geometry of the 1441 AH edition (from an export of its `quran.realm`): highlight rects,
  ayah markers, surah title frames, topic sections, and the juz, surah and quarter titles of the page header and
  footer.

The Surah app also supplies `Hafs_18.ttf` (KFGQPC HAFS Uthmanic Script v0.18), the font of the Quran text shown
outside the page images.

## Phone builds

Android and iOS run `mobile_pack.py` with Python 3 and SQLite when a pack is present. The build stages
a separate copy with only المختصر, compacts the study database and updates its manifest. In that copy the long
texts of the study are deflated one by one with a common dictionary, and the apps unpack the ones they read: a packed
text is a BLOB, a plain one TEXT. The web reader continues to use the original pack. The five other phone editions
come from Wahy on request and may differ from the original texts. Existing selections use the same slugs after
downloading.

Local downloads alongside the databases are ignored. For offline testing only, Debug builds accept
`-Paywabayan.tafsirsDir=build/downloadable-tafsirs` or the Xcode setting `QURAN_TAFSIRS_DIR` explicitly.

## Sharing the pack

Surah and Ayah provided permission to share the data. To prepare a GitHub Release asset, run these
commands from the repository root after building the pack. Use a fresh archive so removed files do not
carry over from an earlier build.

```sh
(cd build/quran-pack && zip -qrFS ../quran-pack.zip quran-data -x '*/.*' 'quran-data/downloadable-tafsirs/*')
unzip -tq build/quran-pack.zip
```

Attach `build/quran-pack.zip` to the release. To install it in a fresh checkout, run
`unzip quran-pack.zip -d build/quran-pack` from the repository root. The manifest should then be at
`build/quran-pack/quran-data/manifest.json`.

## Inputs

| Option | Default | What |
|---|---|---|
| `--research-dir` | `$QURAN_RESEARCH_DIR`, else the main checkout | the folder holding `surahapp-re/` and `ayahapp-re/`; written `…` below |
| `--surah-db` | `…/surahapp-re/01-database/surah_app_v34_decoded.db` | Surah app database with the decoded layout table `WordCoordinateDecoded` |
| `--hafs-font` | `…/surahapp-re/03-assets/fonts/Hafs_18.ttf` | Surah app Quran text font |
| `--ayah-apk` | `…/ayahapp-re/00-original/apk/base.apk` | Ayah app APK: `assets/quran-images/{page}/{line}.png` and `assets/*.ttf` |
| `--ayah-split-apk` | `…/ayahapp-re/00-original/apk/split_config.xxhdpi.apk` | Ayah xxhdpi split: the frame bitmaps (day and night) |
| `--realm-dump` | `…/ayahapp-re/04-realm/ayah_realm_dump.json` | JSON export of Ayah's `quran.realm`; see [realm/README.md](realm/README.md) to regenerate it |
| `--surahs-kt` | `shared/core/src/commonMain/kotlin/Surahs.kt` | the transliterated surah names (`Al-Baqarah`), so the app has one list of them |
| `--out` | `build/quran-pack` | the pack is written to `<out>/quran-data/` |

`…` is the research dir: `--research-dir`, else the `QURAN_RESEARCH_DIR` environment variable, else the main
checkout of this repository (found through git, so a build from a git worktree uses the folders of the main
checkout). A missing input stops the build with a message naming the option to set. The inputs are opened
read-only.

## Run

Python 3.11 or newer, and Pillow with WebP support for the web's copies of the surah frame. `-I` ignores the
user's site-packages, so install Pillow into the interpreter itself, not with `pip --user`. The unit tests of that
step skip themselves without it:

```sh
python3 -I tools/quran-data/build_data.py                  # all defaults
python3 -I tools/quran-data/build_data.py --out /some/dir  # elsewhere
python3 -I tools/quran-data/test_build_data.py             # unit tests of the helpers
```

A build takes a few seconds. `built_at` is the current UTC time; set `SOURCE_DATE_EPOCH` to get
byte-identical databases from the same inputs.

The Android app packs `<aywabayan.packDir>/quran-data` as APK assets when that folder exists. `aywabayan.packDir` is a
Gradle property, resolved against the repository root, and defaults to `build/quran-pack`, so after a default build
nothing else is needed. From a git worktree, point it at the pack of the main checkout:

```sh
./gradlew :apps:android:assembleDebug -Paywabayan.packDir=<main-checkout>/build/quran-pack
```

The iOS app gets the pack from the Xcode build phase "Bundle Quran data pack", which copies
`build/quran-pack/quran-data` into the app bundle as `quran-data/`. Set `QURAN_PACK_DIR` (in the environment of
`xcodebuild` or as a build setting) to the `quran-data` folder, or the folder holding it, to use another pack.

Without a pack both apps still build; they then report the pack as missing.

The `shared/data` JVM tests check the pack in `<aywabayan.packDir>/quran-data`, or in the folder named by the
`QURAN_PACK_DIR` environment variable (the `quran-data` folder itself). They are skipped when the default folder
has no pack and fail when a pack named with either setting is not there.

## Output

```
<out>/quran-data/
  manifest.json                 {"schema_version": 2, "built_at": …,
                                 "files": {"<path>": {"bytes": n, "sha256": "…"}},   databases, ornaments, fonts
                                 "directories": {"lines": {"files": n, "bytes": n}}} the line images, as a group
  quran-core.db                 schema/core.sql      ~10 MB
  quran-study.db                schema/study.sql     ~156 MB (plain TEXT, no compression)
  lines/{page}/{line}.png       9,046 Ayah line images, 1440×232, byte-identical (~100 MB)
  ornaments/{name}.png          verse_marker, chapter_header, page_marker, quarter_marker_left, quarter_marker_right,
                                verse_marker_outline and verse_marker_bookmark_symbol (the badge of a bookmarked ayah)
  ornaments/{name}_night.png    the night variant of each frame; the badge files have none. The painted themes
                                are painted from the day files by their exact colours (shared/core PaintedFrames.kt); the apps show the green by default
  ornaments/chapter_header{,_night}.webp  lossless WebP copies of the surah frame for the web reader (same pixels,
                                less than half the bytes); the phone packs leave them out
  fonts/{name}.ttf              quran_numbers, quran_titles (Ayah), Hafs_18 (Surah)
```

The databases are created by executing the frozen schema files in `schema/`, then filled and `VACUUM`ed
(page size 4096). The pack is assembled in `<out>/.quran-data.partial` and swapped in only when every check
passed, so a failed build leaves the previous pack in place.

### Where each table comes from

| Table | Source |
|---|---|
| `surah` | names and title glyphs: realm chapters; transliteration: `Surahs.kt`; revelation, ayah count, pages: Surah `surah_stats`, `SurahMatrix` |
| `juz` | titles: realm parts; start: first quarter of the juz |
| `quarter` | Surah `QuranNajm` (two rows corrected, see below); titles: realm quarters; `start_text`: the first words of the ayah's uthmani text |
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
| `surah_study` | texts: Surah `surah_content` (`surahNameInfo`, `surahNujoolInfo`, `surahFadael`, `surahGoals`, `surahAyahCount0` after الداني, `surahAyahCount1` after الجعبري), line ends made LF; statistics: `surah_stats` |
| `page_benefit` | Surah `mokhtasar_fawaed`, numbered per page in rowid order, without the leading `•` |

Source quirks the builder handles:

- **2:1** is stored as the basmala (words 1–4) plus «الم» (word 5). The four basmala words have no study rows; they
  get the study data of 1:1:1–4, except `word_rank` and `root_rank` (NULL), which place the occurrence at 1:1.
  They sit on the basmala line, which Ayah does not highlight as part of 2:1.
- **`qeraat_info`** has 50:35:3 twice and lacks 43:20:3. The second row is the imala note of «شَاءَ» and is
  re-keyed to 43:20:3. Rows are joined by key, never by order.
- `wordWithOutHaraqah` is missing for 9 words; their plain text is derived by stripping the harakat.
- **`word_statistics`** lists two counts for the 956 words with two roots (root «أم/ما», counts «أم: 137، ما:
  2591»). Their root counts are stored as NULL; the word-form counts are numbers for every word. The pack's `root`
  is `word_statistics.root`, the root those counts are about, not `QuranWordInfo.Root`, which analyses 38,002 words
  differently (1:1:1 «سمو» against «سمي») and has no root for 27,466.
- **`surah_stats`** says "none" in several ways: «لا يوجد», `0`, and a bar of tatweels for the most frequent word
  of 95 and 108 (their words all occur once). All are stored as NULL (314 values). `surah_content` and `surah_stats`
  texts keep their markup (`{…}`, `¬…¥` footnotes, `*…*` headings), which the app parses; `surah_content` uses
  CRLF line ends in 3 of its columns, stored as LF.
- **`mokhtasar_fawaed`** is grouped by page except for two rows (pages 145 and 598) that follow a row of the next
  page. Rows are numbered within their page in rowid order.
- **`QuranNajm`** names the start of a quarter twice, as `najmStart` (surah-ayah) and `FirstAyahNoOfRub3` (the
  ayah's number in mushaf order), and the two disagree for quarters 82 and 149. The rub' el-hizb sign ۞ that opens
  a quarter's first ayah settles it: quarter 82 starts at 9:111 (`FirstAyahNoOfRub3` says 9:110) and quarter 149 at
  26:111 (`najmStart` says 26:102, on the same page). `QUARTER_START_OVERRIDES` in `build_data.py` corrects both,
  and fails the build when the source no longer has the wrong value.
- Ayah lines are 0-based, the pack's are 1-based. Horizontal fractions stay 0 = left … 1 = right.

## Checks

The build stops with exit status 1 and `CHECK FAILED: …` when any of these does not hold:

- counts: 604 pages, 9,060 line slots, 14 empty line images (exactly the slots without layout items),
  9,046 copied images, 114 surahs and surah headers, 30 juz, 240 quarters, 15 sajdahs, 6,236 ayahs, markers
  and sections, 77,436 words and word boxes, 77,432 rows in every word study table, 6 × 6,236 tafsir rows with
  text, 6,236 `ayah_study` rows, 114 `surah_study` rows, 2,212 page benefits with at least one on every page;
- word statistics are numbers, except the root counts of words with two roots; every page benefit starts with
  the `•` bullet;
- `surah_content` and `surah_stats` have exactly the surahs 1–114, the revelation order is 1–114, the period is
  «مكية» or «مدنية», and `surah_stats` gives every surah the ayah count of the pack;
- every page has at least one `ayah_rect`, every rect lands on a page that has words of its ayah, and each
  ayah's marker is on its last rect's line, where Surah has its ayah-end item;
- Surah and Ayah agree on every ayah's start page, every marker's page and line, every surah header's page and
  line, every quarter's page (Surah, realm footer and ayah page), every page's juz and ayah range
  (`PageMatrix`), and every surah's page range and ayah count;
- ayah number glyphs are `U+E900 + ayah − 1`; quarter numbers match the realm titles;
- both `QuranNajm` columns name the same ayah for every quarter (after the corrections above), and the quarters
  that do not open a surah start exactly at the ayahs whose text opens with ۞;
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

### Native tajweed index

The optional coloured reader uses [Quran Foundation’s QCF 4 fonts and colour key](https://api-docs.quran.com/docs/tutorials/fonts/font-rendering/).
The app downloads the King Fahd Complex page fonts on demand. The existing pack supplies word boxes, markers,
surah titles and unnumbered basmalas. Neither the pack format nor a normal build needs a new input.

To audit or refresh `shared/ui/src/commonMain/composeResources/files/tajweed.txt`, save these two responses
for every page `N` from 1 to 604 in a scratch directory outside the repository.

- `fonts/N.ttf` from `https://verses.quran.foundation/fonts/quran/hafs/v4/colrv1/ttf/pN.ttf`
- `pages/N.json` from `https://api.quran.com/api/v4/verses/by_page/N?words=true&word_fields=code_v2&per_page=50&mushaf=19`

```sh
python3 -I tools/quran-data/tajweed_index.py /path/to/scratch build/quran-pack/quran-data/quran-core.db > /tmp/tajweed.txt
diff -u shared/ui/src/commonMain/composeResources/files/tajweed.txt /tmp/tajweed.txt
```

Each row records the page, SHA-256, byte offset of the first CPAL colour and 15 comma-separated lines.
Numbers count successive glyphs starting at U+FC41. Each `+` skips one ayah marker drawn by the app, and
`0` keeps the original line. Review any font changes against the page, including the palette order and glyph
coverage, before updating hashes. A changed font fails closed to the ordinary page until reviewed.

`tajweed_words.txt`, beside it, says how many words of each page the colour key counts for each rule. It is made from
the same scratch directory, with `--words`, whenever a font changes:

```sh
python3 -I tools/quran-data/tajweed_index.py /path/to/scratch build/quran-pack/quran-data/quran-core.db --words > /tmp/tajweed_words.txt
```

A row is the page, then the words with any madd, then those with each rule: normal, permitted, connected and necessary
madd, ghunnah, qalqalah, heavy, silent (`TajweedFocus`, in its order). A word with two rules counts for both, and a
pause sign for none.

### Similar passages

`shared/ui/src/commonMain/composeResources/files/search/similar.tsv` is the scholars' table of similar passages
(«المتشابهات») of [Wahy](https://web.wahy.net), an app of مركز تفسير للدراسات القرآنية, which lets other apps carry it.
The apps name the source wherever they show it. To refresh it, give a scratch directory outside the repository, which
keeps every answer of Wahy's API:

```sh
python3 -I tools/quran-data/similar.py /path/to/scratch build/quran-pack/quran-data/quran-core.db
git diff --stat shared/ui/src/commonMain/composeResources/files/search/similar.tsv
```

A row is the id of the entry, its places, «الضابط» (how to tell them apart), «التوجيه» (why they differ) and the book
that says so. A place is `surah:ayah:first-last/word.word`: the words that resemble, numbered as the page prints them,
then those that some other place lacks. The script stops at an entry that does not fit the mushaf, and `RealPackTest`
checks the words that differ against the comparison the apps draw. Slips of the source are corrected in `CORRECTED`.

### Topics of the Quran

`shared/ui/src/commonMain/composeResources/files/search/topics.tsv` is the topical index of الموسوعة القرآنية
([Quranpedia](https://quranpedia.net)) that the search uses. A row is the id of a topic, its parent's, its name and its
ayahs. The licence asks for the credit and the version in the first lines of the file, and for a current copy: refresh
it before a release.

```sh
python3 -I tools/quran-data/topics.py
git diff --stat shared/ui/src/commonMain/composeResources/files/search/topics.tsv
```

### التفسير المحرر

«التفسير المحرر» of [مؤسسة الدرر السنية](https://dorar.net/tafseer), which lets the apps carry it, is not in the pack:
the apps download it from our own copy. The file is made from what the app of the foundation shows on an Android phone,
which takes about an hour, and nobody can use the phone meanwhile:

```sh
python3 -I tools/quran-data/muharrar.py read /path/to/scratch --serial <phone>
python3 -I tools/quran-data/muharrar.py build /path/to/scratch build/quran-pack/quran-data/quran-core.db
npx wrangler r2 object put aywabayan-models/tafsirs/<name> --remote --file /path/to/scratch/muharrar.jsonl.gz \
  --content-type application/gzip --cache-control 'public, max-age=31536000, immutable'
```

The build stops unless every ayah is in one section and no other, under the words of its ayahs, and it stops where the
text has a word lost, a note, or something else than an ayah between the signs of one. Slips of the source are corrected
in the tables at the top of the script, after a look at the section. A file that was published is never replaced: a
corrected one gets the next number.
Then name the file in `DownloadableTafsirs`, with the sizes of the file and of the installed book
([books-and-reciters.md](../../docs/internals/books-and-reciters.md#tafsirs)).

### البحر المحيط

The apps download this book of الموسوعة القرآنية ([Quranpedia](https://quranpedia.net)) from our own copy too, made from
its dump by the import the apps use for the other books of that source. The first command needs the JDK, and the second
downloads the dump into the scratch directory unless it is there:

```sh
pnpm --filter @aywabayan/core build
node tools/quran-data/quranpedia.mjs 10322 /path/to/scratch build/quran-pack/quran-data/quran-core.db
npx wrangler r2 object put aywabayan-models/tafsirs/<name> --remote --file /path/to/scratch/<name> \
  --content-type application/gzip --cache-control 'public, max-age=31536000, immutable'
```

The file has the name `QuranpediaCatalog.kt` gives it. To refresh the book, raise the number in that name first, run the
commands with an empty scratch directory, and set the size of the file there. Do it before a release when
`https://quranpedia.net/api/v2/changes?since=<date>` names book 322 under `book_texts`, for the day after the version
in the first line of the file.
