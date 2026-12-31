-- quran-study.db: word-by-word study, ayah study, tafsir, surah study and page benefits. Read-only on the device.
-- Long texts are stored as plain TEXT here and for the web; the phones get a copy with them deflated (mobile_pack.py).
-- word_key = surah*1000000 + ayah*1000 + word, ayah_key = surah*1000 + ayah.

PRAGMA page_size = 4096;

CREATE TABLE meta(
  key   TEXT PRIMARY KEY,
  value TEXT NOT NULL
) WITHOUT ROWID;
-- keys: schema_version ("2"), built_at,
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
  root            TEXT,                   -- word_statistics.root, the root the root_* counts are about; «أم/ما» for two roots
  meaning_id      INTEGER REFERENCES word_text(id),   -- المعنى
  irab_id         INTEGER REFERENCES word_text(id),   -- الإعراب
  sarf_id         INTEGER REFERENCES word_text(id),   -- التصريف
  rasm_id         INTEGER REFERENCES word_text(id),   -- الرسم
  qiraat_id       INTEGER REFERENCES word_text(id),   -- القراءات
  qiraat_note_id  INTEGER REFERENCES word_text(id),
  location_url    TEXT,
  -- Statistics of the word form and of its root. The root ones are NULL for the words with two roots
  -- (e.g. «أم/ما»), for which the source lists one value per root.
  word_freq       INTEGER,                -- occurrences of this word form in the Quran
  word_surahs     INTEGER,                -- surahs in which the word form occurs
  word_ayahs      INTEGER,                -- ayahs in which the word form occurs
  word_rank       INTEGER,                -- 1-based position of this occurrence among them, in mushaf order
  root_freq       INTEGER,                -- occurrences of the root in the Quran
  root_surahs     INTEGER,                -- surahs in which the root occurs
  root_ayahs      INTEGER,                -- ayahs in which the root occurs
  root_rank       INTEGER                 -- 1-based position of this word among the words of the root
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

-- علوم السورة and إحصائيات السورة, one row per surah. Texts and list values are NULL when the source has none.
-- Long texts keep the source markup, which the app parses: {…} quotations, ¬…¥ footnotes, *…* heading lines, _…_.
-- List values keep the source's "/" separators, e.g. "ز/ض/ظ".
CREATE TABLE surah_study(
  surah                 INTEGER PRIMARY KEY,  -- 1..114
  names                 TEXT,                 -- أسماء السورة
  revelation            TEXT,                 -- نزول السورة
  virtues               TEXT,                 -- فضائل السورة
  goals                 TEXT,                 -- مقاصد السورة
  ayah_count_dani       TEXT,                 -- عدد آيات السورة after البيان في عد آي القرآن (الداني)
  ayah_count_jabari     TEXT,                 -- عدد آيات السورة after حسن المدد في فن العدد (الجعبري)
  revelation_order      INTEGER NOT NULL,     -- ترتيب السورة في النزول, 1..114
  period                TEXT    NOT NULL,     -- "مكية" or "مدنية"
  length_class          TEXT,                 -- نوع السورة من حيث الطول, e.g. "أوساط المفصل"
  opening               TEXT,                 -- نوع بداية السورة, e.g. "خبر"
  ayah_count            INTEGER NOT NULL,
  unique_ayah_count     INTEGER,              -- ayahs whose text does not repeat inside the surah
  repeated_ayahs        TEXT,                 -- numbers of the repeated ayahs, e.g. "47/122/134/141"
  word_count            INTEGER,
  longest_word          TEXT,
  most_frequent_words   TEXT,
  letter_count          INTEGER,
  letters_missing       TEXT,                 -- letters that do not occur in the surah
  letters_in_every_ayah TEXT,
  most_frequent_letter  TEXT,
  harakat_count         INTEGER,
  harakat_missing       TEXT,
  harakat_in_every_ayah TEXT
);

-- الفوائد of المختصر في التفسير, shown per mushaf page; every page has at least one.
CREATE TABLE page_benefit(
  page     INTEGER NOT NULL,              -- 1..604
  position INTEGER NOT NULL,              -- 1-based, in source order within the page
  text     TEXT    NOT NULL,              -- without the leading "•" bullet
  PRIMARY KEY(page, position)
) WITHOUT ROWID;
