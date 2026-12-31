---
paths:
  - "shared/ui/src/commonMain/kotlin/similar/*.kt"
  - "shared/ui/src/commonMain/kotlin/reader/{SimilarSheet,AyahCards,PageComparisons,ComparisonBody}.kt"
  - "shared/ui/src/commonMain/kotlin/settings/SimilarMarksRows.kt"
  - "shared/ui/src/commonMain/composeResources/files/search/similar.tsv"
  - "shared/core/src/commonMain/kotlin/search/{SimilarTable,SimilarPassages}.kt"
  - "apps/web/src/reader/similar/*"
  - "apps/web/src/reader/practice/similar.tsx"
  - "apps/web/src/app/api/similar/**"
  - "apps/web/src/app/api/mushaf/similar/**"
---

# Similar passages

«المتشابهات» sets ayahs that are easily confused beside each other, with what tells them apart. The cards come from a
table by scholars that ships with the app; the wording alone suggests more.

## Ways in

- **While reading**: «المتشابهات» in the sheet of an ayah, only for an ayah the table has; or a tap on an underlined
  word.
- **While memorizing**: hold the number of an ayah, or choose «المتشابهات ومعينات الحفظ» in the tools, which lists the
  ayahs of the page by name without showing their text. On the phones also from the card of a held word. Nothing opens
  it during a take: it would be the answer.
- «حفظي» gathers those within what is memorized and brings back the ones the reader mixes ([hifz.md](hifz.md)). The
  review of a take shows those it mixed ([recitation.md](recitation.md)).

## The lines under words

- «المتشابهات» in «العرض» or the settings, off at first. A line runs under the words that tell an ayah from up to
  three others, never under the words they share, and not for a phrase the Quran repeats in more places.
- They show in the mushaf, the tajweed mushaf and the text mushaf. They never show in the tafsir mode, while
  memorizing or while a voice is followed.
- A tap on such a word opens its cards, those of that word first. A long press studies the word as ever.
- Once something is memorized in «حفظي», only what resembles another memorized ayah is underlined. «نطاق المتشابهات»
  brings back the whole Quran; it is offered only to a reader who memorized something and has the lines on.

## The cards of an ayah

- Entries of the table about the very same ayahs are one card, with a note for each. Cards of fewer places come first.
- «الضابط» is in sight; «التوجيه» is folded, with its reference.
- Cards with another memorized place come first, under «في محفوظك», and show the memorized places before the rest. The
  other cards are folded, unless what the reader touched is only there. Without a record of memorization there is one
  plain list.
- What the wording alone found stands apart under «اقتراح آلي حسب تشابه الألفاظ», in a comparison as well: the reader
  has to know what no scholar has looked at.

## Comparing and saving

- A tap on another place compares the two. «اختبر نفسك» hides the words that differ, and «الضابط» and the reader's
  note with them, since both name the answer.
- Two ayahs with the same words have nothing to hide. They open as a question instead: which ayah comes next in each
  place?
- «حفظ للمراجعة» keeps the pair, with a note if the reader wants one. It is the same pair from either ayah. It waits
  in «للمراجعة», on every page, and opens there as a test.
- Saving a pair counts both ayahs as not mastered again among the weak spots of the [memorization](memorization.md).
- Saved pairs are in the backup and synced. The choices for the lines are in the backup only.

## On the web

While reading, the cards come with the server's answer for their page, which the sheet of an ayah asks for ahead, but
not for a reader who saves data. Everything else, «للمراجعة» among it, needs the whole table and every ayah. The offline
copy has these two and not the answers for the pages: the cards fall back on them. When the table cannot be loaded, the
sheet says so, offers another try and still shows the suggestions of the wording.

## Check

- البقرة 58 with الأعراف 161: the two phrases that changed places are both highlighted.
- الرحمن 13: the table does not have it, so its sheet offers nothing while reading. While memorizing, holding its
  number opens a comparison at once, as a question.
- Turn the lines on and memorize one ayah of a pair: its line goes. It is back once the other is memorized too.
- With something memorized and «في القرآن كله» chosen, touch a word whose card has no memorized place: that card is in
  sight, not folded.
- Come back from a comparison: the cards are where they were.
- Start a test, then look at the page with a screen reader: the hidden words are not read out.
