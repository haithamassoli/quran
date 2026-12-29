---
paths:
  - "shared/ui/src/commonMain/kotlin/study/tafsir/{TextColumn,TextColumnContent,CurrentTextPage}.kt"
  - "shared/ui/src/commonMain/kotlin/study/tafsir/{TafsirReadingContent,AyahText,AyahPresses,TextWords}.kt"
  - "shared/ui/src/commonMain/kotlin/reader/Tafsir{Panes,Layout}.kt"
  - "shared/ui/src/commonMain/kotlin/designsystem/TextZoom.kt"
  - "shared/ui/src/commonMain/kotlin/designsystem/components/PinchTip.kt"
  - "apps/web/src/reader/study/{text-mushaf,text-column,text-page,text-rows,pinch-tip}.tsx"
  - "apps/web/src/reader/study/{text-zoom,use-text-zoom,page-text}.ts"
  - "apps/web/src/reader/study/text-pages.css"
  - "apps/web/src/reader/text-size.tsx"
---

# The text mushaf and the size of its text

«المصحف النصي» in the menu of the modes shows the ayahs as text that wraps, for readers who need larger letters than
the [drawn page](reader.md) has. The pinch that sizes its text also sizes the [tafsir mode](tafsir.md).

## The text

- It keeps the pages of the mushaf: the slider, the index, links and the reading history mean the same pages.
- «حركة الصفحات» works here too. «أفقية» turns one page of text at a time. «عمودية» is one text of the whole Quran in
  which a line with a number marks each page; the page in the middle of the screen is the current one.
- It answers to the presses of the drawn page: a word, an ayah's number, an underlined word, and any other tap for the
  bars.
- Bookmarks, stars, notes and topics do not show in the text. The ayah just opened and the recited ayah do.
- The text goes with a recitation from «استماع»: it moves only when the recited ayah leaves the screen, in both
  directions and beside the page. A reader who scrolled or turned away is left there, and «عُد إلى موضع التلاوة» brings
  the ayah back. The [automatic scroll and the voice](automatic-scroll.md) come before it.
- Al-Fatihah and at-Tawbah have no basmala under their name: in the first it is ayah 1, the second has none.
- On the web the text is fetched as it is read: without a connection the next visit opens on «المصحف».

## Beside the page

Wherever the reader would show two facing pages, the drawn page stands in the right half and the text in the left, and
neither crosses the fold, in both directions. A phone on its side has the text alone, whatever
«صفحتان في الوضع الأفقي» says.

- The two turn together, whichever the reader moves.
- On Android and iOS a long press on the page takes the text to that ayah; a tap there is for the bars. On the web a
  click on a word or a number does it. A surah's name opens its [card](reader.md#the-card-of-a-surah) there too.

## The size

- 80% to 250%, in steps: by two fingers, or by «حجم النص» in «العرض». The text mushaf and the tafsir mode each keep
  their own size, for the next launch and in the backup.
- On Android and iOS a tablet's text is a little larger at the same percentage, being read from farther away. Alone in
  a wide window it keeps to a column that widens with the text, up to the rails, so that larger text keeps its lines.
- **The line under the fingers stays where it is.** Between two steps the text is only drawn larger, and springs back
  to the step it reached.
- Two fingers never turn a page, scroll or open a word, also when one is lifted before the other.
- A screen reader has «تكبير النص» and «تصغير النص»: actions of every ayah on the phones, buttons on the web.
- On the web Ctrl (⌘) with the wheel, a trackpad pinch, and + and − while the text has the focus do the same. Ctrl (⌘)
  with + and − stays the browser's own zoom.
- A tip teaches the pinch once in each of the two modes. In the text mushaf the tip about words and numbers waits for
  it.

## Check

- Pinch in the middle of a long ayah, in both directions and beside the page: the line under the fingers stays.
- With «عمودية», open the settings and come back: the same line is at the top, not the top of the page.
- With «عمودية» and small text on a tablet, open the last pages from the slider: the toolbar names the page asked for,
  although another reaches the middle of the screen.
- On the web, scroll «عمودية» upwards fast, and turn the device in the middle of a page: the text does not jump as
  pages join above it.
- Play a recitation with «عمودية» and scroll away while it goes on to the next ayah and the next page: the text stays.
- On the web, lose the connection while scrolling: the page that is missing offers «إعادة المحاولة» in its place.
