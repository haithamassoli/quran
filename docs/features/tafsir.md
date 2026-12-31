---
paths:
  - "shared/ui/src/commonMain/kotlin/study/tafsir/{Tafsir*,PinnedTabs}.kt"
  - "shared/ui/src/commonMain/kotlin/study/SwipePlaces.kt"
  - "shared/ui/src/commonMain/kotlin/study/{StudyChunks,StudySegmentLayer,StudyText*,PassageText}.kt"
  - "shared/ui/src/commonMain/kotlin/annotations/*.kt"
  - "shared/data/src/commonMain/kotlin/study/{DownloadedTafsir*,DefaultDownloaded*,Tafsir*,Wahy*,Quranpedia*,Hosted*}.kt"
  - "shared/data/src/commonMain/kotlin/annotations/*.kt"
  - "shared/core/src/commonMain/kotlin/study/{DownloadableTafsir*,HostedTafsir,Tafsir*,StudySegments,AnnotationColor}.kt"
  - "apps/web/src/reader/study/{commentary,library,manager,marks,picker}.tsx"
  - "apps/web/src/reader/study/{books,catalog,choices,downloads,shelves,tafsir-db,wahy,quranpedia,hosted,unpack,segments}.ts"
  - "apps/web/src/reader/annotations/*"
---

# Tafsirs

The reader reads the tafsirs of one ayah, or of a page in a mode of its own, and highlights passages in them.
«تفسير الآية» in the [sheet of an ayah](ayah.md) opens the first, «وضع التفسير» in the menu of the modes the second.

## The tafsirs of an ayah

- A tab for each book, and for «إعراب الآية» and «أسباب النزول» where the ayah has them. A downloaded book without
  text for the ayah has no tab.
- **A swipe over the text goes to the next tab**, to the right as in the mushaf, and back the other way. On the phones
  each tab keeps its line while the screen is open. On the web only a finger swipes, and the next text opens at its
  top.
- The phones open on the tab picked last since the app started, the web always on المختصر. A mark or a search result
  opens its own book. When that was deleted, the screen says so and offers the download, never another book in its
  place.

## The tafsir mode

- It shows the ayahs that end on the page, each followed by the chosen tafsirs in the reader's order. A tafsir without
  text for an ayah is left out.
- The title opens the picker. Before any choice المختصر is chosen; with none chosen the mode leads to the picker.
- The choice is in the backup and not synced. On the phones a deleted book keeps its place in it for when it is
  downloaded again; the web forgets it with the next change.
- The page beside the text on wide windows, and the size of the text, are in [text-mushaf.md](text-mushaf.md).

## Books

- The phones ship with المختصر, the web with six books. The rest are in «التفاسير الإضافية», reached from the picker
  and from the tabs, and need no connection once downloaded. Their sources are in
  [books-and-reciters.md](../internals/books-and-reciters.md).
- One download runs at a time and the others wait. It outlives the screen, but not the app or the browser's tab.
- **A short time without a connection does not end a download.** Of a book that comes surah by surah, only what is
  missing is asked for again. One that is a single file goes on where it stopped on the phones, and fails on the web.
- A book is checked whole before it replaces anything. A failed download leaves the earlier file as it was.
- **Deleting a book deletes nothing the reader wrote in it.** Marks and highlights stay in the index and are back in
  the text after the next download.

## What a mark belongs to

- A star, a note or a bookmark set beside a tafsir belongs to that book on that ayah. The ayah's own star and note are
  others.
- A highlight and its note belong to a passage of one book, apart from the note on the tafsir as a whole.
- All are in the backup and [synced](../internals/sync.md). Their lists are in
  [index-and-marks.md](index-and-marks.md).

## Highlights and notes on passages

- A tap selects a passage, about a clause long, which never ends inside a quotation from the Quran. A tap on another
  one extends the selection up to it. A tap on a highlight selects all of it.
- A selection stays in one book and one ayah, crosses no other highlight and takes no footnotes.
- A colour is saved at once, and the same colour again takes it off. With neither colour nor note nothing is kept. The
  four colours have fixed meanings.
- Dragging, pinching, swiping and selecting text to copy select no passage.
- Undoing the deletion of a note brings back the note alone, and never over a newer one.

What a tap does differs:

| Tap | Android and iOS | Web |
| --- | --- | --- |
| Outside a selected highlight | The highlight grows up to there | Selects that passage alone |
| Past another highlight | Selects the highlight in the way | Selects that passage alone |
| Inside a selection of several | Closes it | Keeps it |

## When the text changed

- A highlight keeps the words it was made on and is looked for by them. Spaces, brackets and the form of digits do not
  matter. Its neighbours decide between two places with the same words.
- **When the place is gone or uncertain, it is not drawn, and it never moves to other words.** «التظليلات» in the
  index then says «تغيّر النص», and it can be deleted there.
- If two highlights now overlap, one is drawn: the phones take the one changed last, the web the older.

## Check

- With several books, swipe through the tabs of a long ayah and back, also from the middle of a text, then scroll from
  the ayah on into the text: the tabs stay under the bar. A short ayah over a short text does not scroll.
- Turn the phone on its side and back in the middle of a tafsir: the tabs stay under the bar. On its side, with the
  ayah in sight, tap a passage near the bottom: it scrolls clear of the toolbar.
- Highlight a passage, then select towards it from both sides: the selection never crosses it.
- Delete a book with a highlight, open the highlight from the index, download the book: the highlight is in its place.
- Open a highlight from the index: the text scrolls to it and points it out once, and not again after a rotation.
- Cut the connection in the middle of a download with another one waiting, then connect again.
- Select a passage in the tafsir mode and turn the page: the selection is gone.
