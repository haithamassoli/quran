---
paths:
  - "shared/core/src/*/kotlin/tafsirsearch/**"
  - "shared/data/src/*/kotlin/tafsirsearch/**"
  - "shared/data/src/jvmTest/kotlin/search/TafsirTextSearchQualityTest.kt"
  - "shared/ui/src/commonMain/composeResources/files/search/{dictionary.txt,topics.tsv}"
  - "apps/web/src/reader/tafsir-search/**"
  - "apps/web/scripts/build-tafsir-index.mjs"
---

# The search in the tafsirs

A reader asks in today's words («اكتئاب», «حقوق الجار») and gets the ayahs whose tafsirs speak of it, each with the
sentence that matched. What the screens do is in [search.md](../features/search.md).

**It finds places in books and never writes an answer**: no summary, no ruling, no generated text. What the dictionary
added to a query is always named, and the reader can search without it.

## How it works

One engine in `shared/core` (`tafsirsearch`) runs on Android, iOS, the server and in the browser. It reads words
(tashkeel off, spellings folded, a light stem), cuts each entry into passages, and ranks the passages of all chosen
books together (BM25), so books that agree raise an ayah. The subjects of the Quran, from the index of الموسوعة
القرآنية, are a group of results and one more book about every ayah.

- **The phones** build the index of a book on the device, the first time the search opens or once a book is installed.
  There is a file for each book, outside the backup, and it goes with the book.
- **The website** builds the indexes of its six books when it is deployed. The browser builds one for each book the
  reader downloads, in a worker. So two engines answer there, each with a ranking of its own, and `merge.ts` joins the
  two by ayah and score. Only the server knows the subjects.
  The first search of a server process does several times the work of the next one, so the search asks for
  `tafsir-search/ready` as it opens and the server does that work while the reader types.
- **Raise `TafsirIndex.FORMAT`** when the engine reads or writes something else: every index is then built again. The
  site's index has to be written again after a change to the engine, the dictionary or the subjects
  ([DEVELOPMENT.md](../../DEVELOPMENT.md#web)).

## Why not something ready-made

- **Meilisearch** needs a server, so there would be no search offline, and it found fewer answers.
- **SQLite FTS5** ranks each table apart, so books in files of their own cannot be ranked together, and the browser
  has no FTS5 without a WebAssembly build of SQLite.
- **A semantic model** (EmbeddingGemma, about 200 MB on a phone) found a little more in a sample, 96 of 100 against
  92. It is left for later.

## Measured

100 questions of five kinds, written without looking at the search: how many have their answer first, and among the
first ten. `TafsirTextSearchQualityTest` asks them on the shipped code and keeps a floor under the last two rows.

| | First | First ten |
| --- | --- | --- |
| Phrase search, three books | – | 14% |
| Meilisearch 1.55 with stop words, three books | – | 56% |
| FTS5 with the stemmer, three books | – | 75% |
| This engine, المختصر alone (the phones' first book) | 49% | 80% |
| This engine, the six books of the web | 56% | 87% |

On the 213 questions of QuranQA 2023, which nothing was tuned on, this ranking reached a MAP@10 of 0.38 and FTS5 0.27
(prototype, three books).

**Memory is the limit, not time.** The largest download (163 MB) makes an index of 46 MB. On an Android emulator that
gives an app 192 MB, the release build took 81 seconds for it, with at most 146 MB in use after a collection, because
the index is written in parts. Holding the finished index in memory took 172 MB, and a writer before that ran out.
Keep it so.

## The dictionary

`dictionary.txt` has a line for each meaning, `asked = said`, and is meant to be corrected by a scholar without
touching code. Its first section, «يُراجع أولًا», holds the subjects where a mapping could be mistaken for a ruling.
All of it is active.

**No scholar has reviewed it yet.** The site has it, and the apps ship it from 1.5.0 on. The review is still owed,
the first section above all.
