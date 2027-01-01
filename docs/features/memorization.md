---
paths:
  - "shared/ui/src/commonMain/kotlin/reader/{Memorization,Practice*,ToolsSheet,WordCard,Drill,QuestionSheet}.kt"
  - "shared/ui/src/commonMain/kotlin/reader/{ReviewBook,Listen*,PassageEnd}.kt"
  - "shared/ui/src/commonMain/kotlin/reader/rendering/{Practice*,ListenLook}.kt"
  - "shared/ui/src/commonMain/kotlin/settings/MemorizationSettings.kt"
  - "shared/core/src/commonMain/kotlin/practice/{Review,RepeatStep}.kt"
  - "shared/data/src/commonMain/kotlin/settings/{MemorizationPreferences,PracticeReport}.kt"
  - "apps/web/src/reader/practice/{index,gestures,exercise,marks,tools,weak,listen,repeat,passage,settings,progress}.{ts,tsx}"
  - "apps/web/src/reader/{settings-memorization,ink,lines}.{ts,tsx}"
---

# The memorization mode

«وضع الحفظ», from the menu of the modes, hides the words of a page so that the reader recites them from memory and
uncovers them to check. It only hides and shows: listening to the reader is [«سمّع»](recitation.md), which runs inside
it, and the record of what is memorized, with what to review today, is [«حفظي»](hifz.md).

## Hidden words

- **A hint is not a reveal.** A tap on a hidden word shows it for two seconds and counts as help. The ayah's number, ＋
  and − and the eye «أظهر الصفحة كاملة» show words until they are hidden again. A hint that runs out never hides a
  revealed word.
- **A drag across words** is a hint on the phones. On the web it reveals them for good and does not count as help.
- A page the reader turns to starts hidden. A visit to another screen leaves the exercise as it was.
- ＋ and − step by ayah or by word («خطوة الإظهار», the same choice as «إظهار كلمة كلمة» in the settings); held, they
  take the whole page. Once the page is whole, the ＋ of the slim bar turns to the next one; with two panes or bent
  like a laptop the page arrows do.
- «إخفاء الخطوط تحت الآيات» and «إخفاء أرقام الآيات», both off at first, leave no sign of how long an ayah is. A
  hidden number takes no touch until its whole ayah shows.

## The page and its controls

- It is always one page of the printed mushaf, and it never changes its size or place while the window stays the
  same: not when controls come or go, nor when a take starts or ends.
- A tap on the text is a hint, so the slim bar under the page always stays. The other controls come with
  «بقية أزرار الحفظ» or a tap off the text, and leave as the reader goes on.
- On the web a landscape window has the controls in a panel at the left, where they stay. On a phone on its side the
  page takes the rest of the width and scrolls: a finger that moves up or down there reveals nothing, one that moves
  across the words does.
- With two panes, on a phone on its side or bent like a laptop, nothing hides and nothing crosses the fold. Folding or
  turning keeps the page, the revealed words, a take and the open sheet.
- The phones draw the page without a node per word. A screen reader reaches the card of a word through an action of ＋,
  «خيارات الكلمة المخفية التالية».

## Marks and weak spots

- A double tap marks a word in «اللون الأساسي للعلامات»; holding it opens its card with the other colours. A mark
  shows on a hidden word too, and stays until the reader removes it.
- «راجع مواضع ضعفي» asks about one ayah at a time. An ayah joins by a mark, a saved comparison, the same word hinted
  twice, its number used twice to show it, a repeated take that went wrong in it, the reader's own word, or a miss in
  a test of «حفظي».
- «أتقنته» retires the ayah until new trouble. Its marks stay on the page, and the record of «حفظي» does not change:
  to master an ayah says nothing of its page.

## «استمع وردّد»

- It repeats each ayah of a passage, then the passage, with a pause to repeat after the reciter, and hides more words
  each time. A screen reader does not find the hidden ones either.
- The passage is chosen on the page itself, by its two handles or a tap on an ayah, and the page can be turned
  meanwhile. A handle waits at the edge when its end is on another page. The name opens the choice of any surah and
  ayahs.
- It takes the whole screen and turns its own pages. On the phones the page slides under the controls, so that every
  ayah can be reached without the page changing its size. Closing it leaves the reader on the page they came from, and
  no page seen in it counts as read.
- «حفظي» opens it on the portion of the day. «سمّع» at its end then goes back to that portion, now hidden, wherever
  the passage was led; otherwise it recites what was heard.
- Leaving the app, or the tab on the web, or another sound pauses it. It goes on only when asked, from the beginning of
  the ayah, so that none is skipped. Back returns to the choice of the passage, and from there closes it.

## What is kept

- The mode is remembered for the next launch, unless a link opened it ([getting around](getting-around.md)).
- Marks, weak spots and «النتائج المحفوظة» are in the backup and in the account. A result is there only when the
  reader saved it, as numbers and places, without sound.
- Data that cannot be read is set aside, not overwritten.

## Check

- Turn on «إخفاء أرقام الآيات» and step by word: the number comes with the last word of the ayah. On the web it also
  shows while the keyboard's focus is on it.
- Reveal a whole page with fast taps on ＋: the page does not turn. On page 604 ＋ never offers another.
- Bring the controls, then start and end a take: the page has not moved.
- Hint at the same word twice, with the hint gone in between: its ayah is in «راجع مواضع ضعفي», also after a restart.
- Enter the mode while a recitation plays or the page scrolls: either ends.
