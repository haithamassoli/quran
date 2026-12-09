-- quran-core.db: everything needed to draw and navigate the mushaf pages.
-- Built by tools/quran-data/build_data.py. Read-only on the device.
-- Conventions:
--   * Pages are 1..604 (Madani mushaf, 1441 AH edition — the edition of the line images).
--   * Lines are 1..15, top to bottom, on every table.
--   * Horizontal positions are fractions of the full line-image width, 0.0 = left edge, 1.0 = right edge.
--   * Vertical centres are fractions of the line-image height (0.0 = top of the line image).
--   * ayah_key = surah * 1000 + ayah.

PRAGMA page_size = 4096;

CREATE TABLE meta(
  key   TEXT PRIMARY KEY,
  value TEXT NOT NULL
) WITHOUT ROWID;
-- keys: schema_version (integer as text, currently "2"), built_at (ISO-8601), mushaf ("madani-1441")

CREATE TABLE surah(
  surah            INTEGER PRIMARY KEY,   -- 1..114
  name_ar          TEXT    NOT NULL,      -- "البقرة"
  name_en          TEXT    NOT NULL,      -- "Al-Baqarah"
  revelation_place INTEGER NOT NULL,      -- 0 makki, 1 madani
  revelation_order INTEGER NOT NULL,
  ayah_count       INTEGER NOT NULL,
  start_page       INTEGER NOT NULL,
  end_page         INTEGER NOT NULL,
  title_code_point INTEGER NOT NULL       -- glyph in fonts/quran_titles.ttf spelling "سورة <name>"
);

CREATE TABLE juz(
  juz     INTEGER PRIMARY KEY,            -- 1..30
  name_ar TEXT    NOT NULL,               -- "الجزء الأول"
  surah   INTEGER NOT NULL,
  ayah    INTEGER NOT NULL,
  page    INTEGER NOT NULL
);

CREATE TABLE quarter(                     -- rub' al-hizb
  quarter         INTEGER PRIMARY KEY,    -- 1..240
  juz             INTEGER NOT NULL,
  hizb            INTEGER NOT NULL,       -- 1..60
  quarter_in_hizb INTEGER NOT NULL,       -- 1..4
  title_ar        TEXT    NOT NULL,       -- "١/٤ الحزب ١" (footer frame / index title)
  surah           INTEGER NOT NULL,
  ayah            INTEGER NOT NULL,
  page            INTEGER NOT NULL,
  start_text      TEXT    NOT NULL        -- opening words of the quarter (uthmani), for the index
);

CREATE TABLE page(
  page          INTEGER PRIMARY KEY,      -- 1..604
  juz           INTEGER NOT NULL,         -- juz named in the header
  quarter       INTEGER,                  -- quarter that STARTS on this page (footer shows its title), else NULL
  is_right      INTEGER NOT NULL,         -- 1 on odd (right-hand) pages
  header_surahs TEXT    NOT NULL,         -- surah numbers named in the header, comma-separated, e.g. "2" or "89,90"
  first_surah   INTEGER NOT NULL,
  first_ayah    INTEGER NOT NULL,
  last_surah    INTEGER NOT NULL,
  last_ayah     INTEGER NOT NULL
);

CREATE TABLE page_line(
  page     INTEGER NOT NULL,
  line     INTEGER NOT NULL,              -- 1..15
  type     INTEGER NOT NULL,              -- 1 surah header, 2 basmala, 3 text
  is_empty INTEGER NOT NULL,              -- 1 => no image is shipped for this line
  PRIMARY KEY(page, line)
) WITHOUT ROWID;

-- Tap boxes of the words (Surah app layout, re-based from the page's inner width to the full image width).
CREATE TABLE word_box(
  page  INTEGER NOT NULL,
  line  INTEGER NOT NULL,                 -- 1..15
  pos   INTEGER NOT NULL,                 -- order in the line, right to left, 1-based
  surah INTEGER NOT NULL,
  ayah  INTEGER NOT NULL,
  word  INTEGER NOT NULL,                 -- 1-based word number in the ayah (2:1 => basmala words 1..4, "الم" is 5)
  left  REAL    NOT NULL,                 -- 0..1, left < right
  right REAL    NOT NULL,
  PRIMARY KEY(page, line, pos)
) WITHOUT ROWID;
CREATE INDEX word_box_saw ON word_box(surah, ayah, word);

CREATE TABLE ayah(
  ayah_key        INTEGER PRIMARY KEY,    -- surah*1000+ayah
  surah           INTEGER NOT NULL,
  ayah            INTEGER NOT NULL,
  ayah_index      INTEGER NOT NULL,       -- 1..6236
  page            INTEGER NOT NULL,       -- page where the ayah starts
  juz             INTEGER NOT NULL,
  quarter         INTEGER NOT NULL,       -- 1..240
  section         INTEGER NOT NULL,       -- Ayah app topic section id 0..1324; shaded when section % 2 == 0
  text_uthmani    TEXT    NOT NULL,
  text_imlaei     TEXT    NOT NULL,
  text_plain      TEXT    NOT NULL,
  text_normalized TEXT    NOT NULL
);
CREATE INDEX ayah_page ON ayah(page);

-- Highlight rectangles of each ayah, one per (page, line) segment. Used for section shading, selection,
-- bookmarks and hit-testing whole ayahs. Vertically a rect covers the whole line slot.
CREATE TABLE ayah_rect(
  page     INTEGER NOT NULL,
  line     INTEGER NOT NULL,              -- 1..15
  ayah_key INTEGER NOT NULL,
  left     REAL    NOT NULL,              -- 0..1, left < right
  right    REAL    NOT NULL,
  PRIMARY KEY(page, line, ayah_key)
) WITHOUT ROWID;

-- Ornate end-of-ayah marker positions.
CREATE TABLE ayah_marker(
  ayah_key INTEGER PRIMARY KEY,
  page     INTEGER NOT NULL,
  line     INTEGER NOT NULL,              -- 1..15
  center_x REAL    NOT NULL,              -- fraction of the line width
  center_y REAL    NOT NULL               -- fraction of the line-image height
);
CREATE INDEX ayah_marker_page ON ayah_marker(page);

-- Ornamental frame drawn under each surah title line.
CREATE TABLE surah_header(
  surah    INTEGER PRIMARY KEY,
  page     INTEGER NOT NULL,
  line     INTEGER NOT NULL,              -- 1..15
  center_y REAL    NOT NULL               -- fraction of the line-image height
);
CREATE INDEX surah_header_page ON surah_header(page);

CREATE TABLE sajdah(
  sajdah INTEGER PRIMARY KEY,             -- 1..15
  surah  INTEGER NOT NULL,
  ayah   INTEGER NOT NULL,
  page   INTEGER NOT NULL
);
