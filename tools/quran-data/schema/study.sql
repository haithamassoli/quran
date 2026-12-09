-- quran-study.db: word-by-word study, ayah study and tafsir. Read-only on the device.
-- Long texts are stored as plain TEXT (no compression) so every platform can read them directly.
-- word_key = surah*1000000 + ayah*1000 + word, ayah_key = surah*1000 + ayah.

PRAGMA page_size = 4096;

CREATE TABLE meta(
  key   TEXT PRIMARY KEY,
  value TEXT NOT NULL
) WITHOUT ROWID;
-- keys: schema_version ("1"), built_at,
--       word_audio_base    = "https://resources.surahpedia.com/"
--       word_audio_pattern = "Word_by-Word/{surah}/{surah:03d}{ayah:03d}{word:03d}.mp3"

-- De-duplicated long word texts (the same i'rab/sarf/meaning text repeats across many words).
CREATE TABLE word_text(
  id   INTEGER PRIMARY KEY,
  body TEXT NOT NULL
);

CREATE TABLE word(
  word_key        INTEGER PRIMARY KEY,
  word_index      INTEGER NOT NULL,       -- 1..77436
  surah           INTEGER NOT NULL,
  ayah            INTEGER NOT NULL,
  word            INTEGER NOT NULL,
  text            TEXT    NOT NULL,       -- with harakat (shown as the title of the word sheet)
  text_uthmani    TEXT,
  text_plain      TEXT    NOT NULL,
  text_normalized TEXT    NOT NULL,
  root            TEXT,
  translation_en  TEXT,
  meaning_id      INTEGER REFERENCES word_text(id),   -- المعنى
  irab_id         INTEGER REFERENCES word_text(id),   -- الإعراب
  sarf_id         INTEGER REFERENCES word_text(id),   -- التصريف
  rasm_id         INTEGER REFERENCES word_text(id),   -- الرسم
  qiraat_id       INTEGER REFERENCES word_text(id),   -- القراءات
  qiraat_note_id  INTEGER REFERENCES word_text(id),
  location_url    TEXT,
  word_freq       INTEGER,                -- occurrences of this word form in the Quran
  root_freq       INTEGER                 -- occurrences of the root in the Quran
);
CREATE INDEX word_root ON word(root) WHERE root IS NOT NULL;

CREATE TABLE ayah_study(
  ayah_key      INTEGER PRIMARY KEY,
  irab          TEXT,                     -- إعراب الآية
  nozool        TEXT,                     -- أسباب النزول (201 ayahs)
  tajweed_notes TEXT
);

CREATE TABLE tafsir_book(
  book      INTEGER PRIMARY KEY,          -- 1 mokhtasar, 2 moyassar, 3 saadi, 4 baghawy, 5 katheer, 6 tabary
  slug      TEXT NOT NULL UNIQUE,
  name_ar   TEXT NOT NULL,
  author_ar TEXT NOT NULL
);

CREATE TABLE tafsir(
  ayah_key INTEGER NOT NULL,
  book     INTEGER NOT NULL REFERENCES tafsir_book(book),
  text     TEXT    NOT NULL,
  PRIMARY KEY(ayah_key, book)
);
