# The search in the tafsirs

The one search field of the reader also searches the text of the tafsirs. A reader asks in today's words («اكتئاب»,
«حقوق الجار», «من هي أول من آمن؟») and gets the ayahs whose tafsirs speak of it, each with the sentence that matched. A
tap opens the tafsir at that sentence.

It finds places in books. It never writes an answer: no summary, no ruling, no generated text. The heading says «في
التفاسير» and the empty state says what was searched.

## What the reader sees

- **Two groups** after the ones the search has: «الموضوعات» (subjects of the Quran with their ayahs, from the index of
  الموسوعة القرآنية) and «في التفاسير».
- **A result** is an ayah: its reference, the book, a snippet of up to three lines with the matched words marked in bold
  as well as in colour, and «وفي ٣ تفاسير أخرى» when other books agree. A topic opens in place to its ayahs.
- **«بحثنا أيضًا عن: الغم، ضيق الصدر»** names the words the dictionary added, with one button to search without them.
- **«هل تقصد: الصلاة؟»** when a word is in no book and one a slip away is.
- **Filters**: the chips of the groups (the kind of result), and with «في التفاسير» chosen, the books and the surah.
- **Landscape and two panes**: the search keeps to its pane as before. The filters are the first row of the
  results and scroll away with them, so a phone on its side keeps its height for results.

## How it works

`shared/core`, package `tafsirsearch`, used by Android, iOS, the server and the browser:

| Part | What it does |
|---|---|
| `SearchWords` | Reads words: tashkeel off, spellings folded, a light stem (one prefix, two suffixes) |
| `TafsirPassages` | Cuts an entry into passages of about 700 characters, and makes the snippets |
| `TafsirIndexWriter`, `TafsirIndex` | The index of one book, one file |
| `SearchDictionary` | `dictionary.txt`: words of today → words of the tafsirs |
| `QuranTopics` | `topics.tsv`: a group of results, and one more «book» about every ayah |
| `TafsirRanking`, `TafsirTextSearch` | BM25 over all the chosen books as one, books that agree raise an ayah |

### Why not Meilisearch, SQLite FTS5 or a language model

- **Meilisearch** needs a server, so no search offline, and it found fewer answers (below).
- **FTS5** was the first plan. It has one ranking per table, so books kept in separate files cannot be ranked together,
  and the browser has no FTS5 for the books a reader downloads there without a WebAssembly build of SQLite. The engine
  here is one implementation for the four places it runs, and its files are smaller.
- **A semantic model** (EmbeddingGemma, about 200 MB on a phone) found a little more on a sample: 96 of 100 against 92.
  It is left for later.

### Where the index comes from

- **Phones** build it: the bundled book and the topics when the search is first opened, a downloaded book after it is
  installed, and the books of an earlier version of the app at the same first opening, the small ones first
  (`shared/data`, package `tafsirsearch`). The files are out of the
  backup, one per book, and go with the book. A new `TafsirIndex.FORMAT` builds them again.
- **The website** builds the six books' indexes when it is deployed (`apps/web/scripts/`). The browser builds one for
  each book the reader downloads, in a worker.

## Measured

The share of questions whose answer is the first result, and among the first ten. 100 questions of five kinds, written
without looking at the search; `TafsirTextSearchQualityTest` runs them on the shipped code and keeps the floor.

| | First | First ten |
|---|---|---|
| Phrase search, three books | – | 14 % |
| Meilisearch 1.55 with stop words, three books | – | 56 % |
| FTS5 with the stemmer, three books | – | 75 % |
| Shipped: المختصر | 49 % | 80 % |
| Shipped: the six books of the web | 56 % | 87 % |

On 213 questions of QuranQA 2023, which nothing was tuned on (prototype, three books): MAP@10 0.27 with FTS5, 0.38 with
this ranking.

Index files, and the time to build each on an Apple silicon Mac (JVM):

| Book | Size | Built in |
|---|---|---|
| المختصر | 0.8 MB | 0.2–0.5 s |
| السعدي | 1.9 MB | 0.5 s |
| ابن كثير | 4.4 MB | 2.3 s |
| الطبري | 6.5 MB | 4.4 s |

The largest download, موسوعة التفسير البلاغي (163 MB), makes an index of 46 MB. In the release build on an Android
emulator that gives an app 192 MB it took 81 seconds, with at most 146 MB in use after a collection; holding the finished
index in memory before writing it took 172 MB, and an earlier writer ran out. In a browser's worker it takes about 51
seconds on the same Mac.

## The dictionary

`shared/ui/src/commonMain/composeResources/files/search/dictionary.txt` is one line per meaning, `asked = said`, and is
meant to be read and corrected by a scholar without touching code. Its first section, «يُراجع أولًا», holds the subjects
where a mapping could be mistaken for a ruling. All of it is active.

**It has to be reviewed before the release that ships this search.**
