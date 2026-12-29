---
paths:
  - "shared/ui/src/commonMain/kotlin/search/*.kt"
  - "shared/ui/src/commonMain/composeResources/files/search/{dictionary.txt,topics.tsv}"
  - "shared/data/src/commonMain/kotlin/{search,tafsirsearch}/*.kt"
  - "shared/core/src/commonMain/kotlin/search/{QuranSearch,SurahSearch}.kt"
  - "shared/core/src/commonMain/kotlin/tafsirsearch/*.kt"
  - "apps/web/src/reader/navigation/search*"
  - "apps/web/src/reader/search.ts"
  - "apps/web/src/reader/tafsir-search/*.ts"
---

# Search

One field finds a page, a surah, an ayah, a subject of the Quran and what the tafsirs say. «البحث» is in the reader's
bars; on the web the `/` key opens it too. Neither is there while memorizing. The settings and the list of tafsirs
have searches of their own.

## What a query finds

- **A number**: the page, the surah, the juz and the hizb of that number, as far as each exists. The keyboard's search
  key, or Enter, opens the page at once.
- **A place named in full**, such as `2:255`, `البقرة ٢٥٥`, `صفحة ٥٠`, `جزء عم` or `حزب ٥`: that place alone, not the
  words in the text or in the tafsirs. The search key opens it at once. A place that does not exist is searched as text.
- **Latin letters**: surahs only, by their transliterated name or its English meaning. The results still name them in
  Arabic alone.
- **Arabic words**: surahs, the ayahs with the text anywhere, also inside a word, then «الموضوعات» and «في التفاسير».
  Tashkeel and the variants of alef, yeh and teh marbuta do not matter.
- Digits may be Arabic or Western. A page number never waits for the text of the mushaf or for the tafsirs.

## The results

- On the web the field does not move while one types: the sheet has its full height from the start.
- The tafsirs answer on their own, after the rest and without holding it up. «الكل» shows only their first results;
  the chip of a group shows all of it.
- The filters by book and by surah belong to «في التفاسير», and leaving that group clears them.
- On the phones «في التفاسير» and its filters stay while the words are refined. On the web every change of the words
  goes back to «الكل».
- An ayah opens its page and is pointed out there. A place in a tafsir opens that book at the sentence found, which
  flashes.
- On the phones Back from the tafsir returns to the results where they were, without the keyboard, and the search
  opens again with the last words. On the web the tafsir takes the place of the search, which then starts empty.

## In the tafsirs

It finds places in books, in their own words. It never writes an answer, and must not look as if it did. How it works,
and why, is in [tafsir-search.md](../internals/tafsir-search.md).

- An ayah is one result, however many books speak of it: the best passage, and how many other books agree. One found
  by its subjects alone shows the start of a tafsir, with nothing marked in it.
- Words the dictionary added are always named. «ابحث بكلماتي فقط» leaves them out, for this query only. A slip of the
  pen is searched as repaired, and the repair is offered as a query.
- «إعراب الآية» and «أسباب النزول» are not searched.
- **Phones**: every book on the device, without a connection. The device builds the index of each book from the first
  time the search opens. A new book can be read before it can be searched; until then a line says it is being
  prepared, and its results join by themselves.
- **Web**: the server searches the six books of the site and the subjects, the browser the downloaded books, and the
  two answers are one list. Without a connection only the downloaded books are searched, and a line says so.
- A web server without the index says that the six books and the subjects are not available, and the rest works.
  [DEVELOPMENT.md](../../DEVELOPMENT.md#web) has the command that builds it. Run it again after a change to the
  engine, the dictionary or the subjects.

## Check

- `اكتئاب` names the words added; `الصلاه الوسطي` finds البقرة 238 in spite of its spelling; `الشيطن` offers a
  correction.
- `حمل الأمانة` finds الأحزاب 72 first and is not widened to words of pregnancy.
- A Latin name and a number show neither «الموضوعات» nor «في التفاسير».
- Choose a downloaded book as a filter, then delete it: the filter lets go of it.
- Search right after downloading a tafsir: its results arrive without typing again.
- Tap a result with a finger that moves a little: it still opens.
- On two panes a tap on the page closes the search and does not turn the page.
