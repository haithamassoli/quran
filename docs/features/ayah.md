---
paths:
  - "shared/ui/src/commonMain/kotlin/study/{actions,panel,share}/*.kt"
  - "shared/ui/src/{androidMain,iosMain}/kotlin/study/{panel,share}/*.kt"
  - "shared/ui/src/commonMain/kotlin/study/{StudySession,StudySheets,SwipePlaces}.kt"
  - "shared/data/src/commonMain/kotlin/settings/SharePreferences.kt"
  - "apps/web/src/reader/navigation/{actions,tiles}.tsx"
  - "apps/web/src/reader/study/{index.tsx,panel.tsx,tabs.ts,copy.ts}"
  - "apps/web/src/reader/word-press.ts"
  - "apps/web/src/reader/share/*"
  - "apps/web/src/app/api/share/**/*"
---

# An ayah: its sheet, the study of a word, sharing

What the reader can do with one ayah starts in its sheet. The study panel explains a word, its ayah, its page and its
surah. The share page makes a picture or a text of one ayah or several.

## Ways in

- **The sheet, on Android and iOS**: a tap on the ayah's number, or a long press on it or beside the words. On the
  drawn page the tap works only where the page stands alone; beside a text it is for the bars.
- **The sheet, on the web**: a click or a tap on the number.
- **The sheet, in the [tafsir mode](tafsir.md)**: on the ayah's text, a long press on the phones, a click on the web.
- **A word**: a long press. On the web a mouse click or Enter does it too; a finger's tap is for the bars. A tap on an
  underlined word is for the [similar passages](similar-passages.md).
- While memorizing, presses on the page belong to the [exercise](memorization.md).

## The sheet

- Placing a bookmark, copying, listening and opening the tafsir close it. The star and the note leave it open.
- A tap on a bookmark that is already on the ayah takes it off. One on a tafsir of the ayah moves to the ayah itself.
- **A bookmark never loses its place in silence.** The row says before the tap what it does and which place it takes it
  from, and a notice after it offers «تراجع», also over a panel that stays open. That brings back the place, its tafsir
  and its time, unless the bookmark was changed since. A first place is not told.
- «المتشابهات» needs an entry in the scholars' table. That is known a moment later, so it stands last and moves
  nothing.
- Neither «استمع» nor «المتشابهات» may be offered over the memorization: they would give the answer.

What a mark is and where it is listed is in [index-and-marks.md](index-and-marks.md).

## The study of a word

- It opens on «الكلمة», and from the [card of a surah](reader.md#the-card-of-a-surah) on «السورة». The arrows step by
  what is open: a word (on into the next ayah), an ayah, a page or a surah. The mushaf follows.
- Only tabs with something to show are there. The tab, the tafsir and the book of i'rab picked last stay until the app
  or the web page is closed, also past an ayah that lacks them.
- **A swipe over the text goes through all the tabs as one row**, to the right for the next one, as in the mushaf, and
  over the last tab of a segment to the first of the next. A tap on a segment opens the tab picked last in it. On the
  web only a finger swipes.
- On the phones «التفسير» is there only when a downloaded tafsir has text for the ayah. المختصر has a tab of its own.
- The tafsirs here take no highlights and no marks, unlike the [tafsir screen](tafsir.md).
- The bookmark in the header is the one used last when the panel opened. It stays that one while the panel is open,
  also after it was taken off, so a second tap undoes the first.
- «خيارات الآية» turns the panel into the sheet of the ayah it shows. Back returns to the same tab and scroll
  position.
- The sound of a word is streamed, on every platform. It pauses a recitation, and stops when the reader moves on.

## Sharing

- The range starts as the opened ayah and stays inside its surah. Moving one end past the other takes it along.
- The choices are kept for next time, except the range and «فتح الرابط بالوضع الحالي».
- **The preview is the picture itself**, the same on every device and text size. It is always in the Uthmani script,
  has its own light and dark, and wears the ornaments chosen for the mushaf.
- The basmala is added only from ayah 1, never for al-Fatihah or at-Tawbah.
- Too much text for a picture (about two pages) or for a message turns the buttons off and says why. Phones and web
  have the same limits.
- A shared tafsir loses its footnotes; «نسخ النص» beside a tafsir keeps them. When the chosen tafsir was deleted, the
  ayahs are shared without it.
- The link goes under a text and beside a picture. An app that accepts only one of the two drops the other. What it
  opens is in [links.md](links.md).
- A browser that cannot share files copies the picture, or else the text. When that fails too, it shows the text.

## Check

- Hold a word, a number and the space between words, in the drawn page and in the text mushaf.
- Step past the last word of a page: the mushaf turns and points out the ayah.
- Pick a tab, step to an ayah without it, then on: the tab is back.
- Swipe from «المعنى» to the last tab of «السورة» and back, also from the middle of a long text. The row of tafsirs
  scrolls under the finger, and a pull down still closes the sheet.
- From the panel open «خيارات الآية», then the share page, and go back twice: tab and scroll are as they were.
- Tap the header's bookmark twice quickly: it is as it was, and no other bookmark moved.
- Move a bookmark from a tafsir to an ayah of another page and undo it after turning the page: it is on that tafsir.
- Lengthen a range as a picture until the warning shows.
- Save a picture for the first time on iOS and on Android 8 or 9: they ask for access. Refuse it once.
