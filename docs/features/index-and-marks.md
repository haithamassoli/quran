---
paths:
  - "shared/ui/src/commonMain/kotlin/{index,bookmarks,saved}/*.kt"
  - "shared/ui/src/commonMain/kotlin/reader/{IndexDrawerHost,ReadingSessionTracker}.kt"
  - "shared/ui/src/commonMain/kotlin/reader/rendering/SavedMarks.kt"
  - "shared/data/src/commonMain/kotlin/{bookmarks,saved,history}/*.kt"
  - "apps/web/src/reader/navigation/{index,library,marks,bookmarks,saved,notes,note-groups,mark-groups,mark-order,highlights}*"
---

# The index, bookmarks, favorites and notes

«الفهرس» leads to every surah, juz and quarter, and lists what the reader marked and the last places they read. It
opens from the reader's bars or, while they show, with a swipe from the right edge. The memorization has its own
button for it and no swipe. The marks themselves are made in the [sheet of an ayah](ayah.md) and beside a
[tafsir](tafsir.md).

## Where a row leads

- To the page. The button in the row of a surah opens its [card](reader.md#the-card-of-a-surah) instead.
- The web also points out the ayah of a mark there; the phones only open the page.
- A mark on a tafsir names its book and opens that tafsir instead. The page turns to the ayah as well, so that the
  reader is there when the tafsir closes.
- Every surah and quarter with an ayah on the page counts as current, so several rows can be. A juz that begins inside
  a surah has a header and no surahs under it.
- On two panes the drawer keeps to the right one. The page beside it stays readable, and a tap there closes the
  drawer.

## «الفواصل»

- A new install has four bookmarks, none of them placed. An unplaced one is listed and opens nothing.
- A bookmark marks one ayah, or one tafsir of an ayah. Placing it elsewhere moves it, which the web can
  [undo](ayah.md#the-sheet).
- Without a name it is called after its colour. Several may share a colour.
- «تحرير» deletes a bookmark, or a place of «آخر القراءات», at once and without asking. Rows open nothing meanwhile.

## «المفضلة» and «الملاحظات»

- An ayah can have a star and a note, and so can each of its tafsirs, all apart from each other. Taking a star off
  happens at once and leaves the note; deleting a note asks first, and cancelling that brings the draft back.
- «الملاحظات» also lists the notes on passages of the tafsirs, which «التظليلات» has too: one note, two lists. Such a
  note is changed in the tafsir. The lists can delete it only once the tafsir no longer shows its passage
  («تغيّر النص»).
- «الملاحظات» can be narrowed to «الآيات» or «التفاسير», and these to one book. A note on a passage counts as one on its
  tafsir. A filter that has nothing to tell apart is not shown, and a choice falls away with the last note it fits, so
  the list never stands empty while there are notes.
- «الملاحظات» and «التظليلات» come newest first, in the order of the mushaf or by colour, each in its own order. The
  colour of a note is that of the highlight it belongs to, so only notes on passages have one, and a list offers
  «حسب اللون» only once something in it has a colour.
- The days of the lists go by the local day of the last change, not the day a note was written.

## On the page

- An ayah shows one mark: a bookmark wins over a note, and a note over a star. Of two bookmarks the one placed last
  wins.
- A star or a note on a tafsir leaves the ayah unmarked. A bookmark on a tafsir marks it: that is where the reader
  stopped.

## «آخر القراءات»

- It lists the last three places without the page now open. Turning pages carries a place on, a jump begins another,
  and coming back to a page takes up its place again.
- A place reached by a jump and left within seconds, with no page turned, was a glance and is dropped. The page the
  app opened on, and a place read before, never are.

## What is kept

- Bookmarks, stars and notes are in the backup and synced. When a device first meets an account, a bookmark placed on
  both becomes two; two texts of one note are joined ([sync.md](../internals/sync.md)).
- The reading history is in the backup but belongs to the device: it is not synced.
- A change that cannot be saved says so, and an open note keeps its draft.

## Check

- Open the index and tap a surah as soon as the drawer stands: the tap must not be lost to the end of the slide.
- Open it over the memorization on a phone: the tabs stay clear of the camera and the status bar.
- Put a star, a note and a bookmark on one ayah, then take them off one by one from the strongest: the next one shows.
- Open a mark on a tafsir and go back: the drawer is closed and the page is that of the ayah.
- Turn the phone or open a folding one with a list scrolled: tab and place stay.
- Delete a downloaded tafsir that has a highlight: the row stays. The phones say «الكتاب غير محمّل», the web says
  nothing.
- Order the notes by colour with a note on an ayah, one on a passage without a colour and one on a coloured passage:
  the first two come last, under «بلا لون».
- With large text on a narrow phone «الملاحظات» still fits its tab.
