---
paths:
  - "shared/ui/src/commonMain/kotlin/reader/Tajweed*.kt"
  - "shared/ui/src/{commonMain,androidMain,iosMain}/kotlin/reader/rendering/{TajweedPicture,PageFont*,RunInk}.kt"
  - "shared/ui/src/commonMain/kotlin/downloads/Tajweed*.kt"
  - "shared/ui/src/commonMain/composeResources/files/tajweed*.txt"
  - "shared/data/src/commonMain/kotlin/{mushaf/TajweedFonts,settings/TajweedFocus}.kt"
  - "apps/web/src/reader/tajweed/*"
  - "apps/web/src/reader/{qcf.ts,qcf-runs.tsx}"
  - "apps/web/src/app/api/tajweed/*/route.ts"
  - "tools/quran-data/tajweed_index.py"
---

# The tajweed mushaf

«المصحف المجوّد» in the menu of the modes is the [mushaf page](reader.md) with its letters coloured by tajweed rule.
Only the letters differ: presses, marks, the recited ayah, two pages and both directions work as on the plain page.

## The colours of a page

- Each page has a colour font of its own, downloaded when the page is first opened, with its neighbours. On the phones
  the page on screen goes first, then the next, then the one before. A page opened once works offline; on the phones the
  system may clear it, unless it was downloaded to keep.
- While a font loads, and when it cannot, the plain page stands in and stays usable. The message with «إعادة المحاولة»
  belongs to one page: of two facing pages each has its own.
- **A font counts only if its digest matches the index in the app.** The same character codes stand for other words on
  every page, so a wrong font would print wrong words. When the server corrects a font, its page stays plain until an
  update of the app brings the new digest ([how the index is made](../../tools/quran-data/README.md)).
- On the web the plain page is drawn with the same fonts, their colours hidden: a change to how they are loaded or
  checked reaches ordinary reading too.
- The memorization, and the page beside a tafsir or the text mushaf, are always plain.

## «مفتاح ألوان التجويد»

The palette beside the mode opens it. It explains the colours and chooses which the page keeps.

- «كل الأحكام», «كل المدود» or a single rule: the other letters take the ink of the page. A dot on the palette says
  that a choice is on, because most pages have no word of a rare rule and would look like a failure.
- The numbers count words of the page, or of both facing pages. A word can have several rules, so «كل المدود» is not
  the sum of the four madds.
- A letter has one colour in the fonts: a heavy letter that also bounces is coloured as qalqalah alone.
- After a new choice the page keeps its old colours until the new ones are ready.
- The choice is kept for the next launch and is in the backup.

## Keeping all the pages

On Android and iOS the key and «إدارة التنزيلات» show the same download of the whole tajweed mushaf. It goes on when
the key closes, waits out a short time without a connection, and after a failure or a cancel it continues from the
pages it has. A page opened meanwhile goes before it. Only «إدارة التنزيلات» deletes it.
The web has no such download, and its offline copy leaves these fonts out: only pages opened before have colours
offline.

## Check

- Open a page for the first time without a connection: the plain page, the message, and colours after a retry online.
  Two pages at once show two messages, clear of the fold and the rails.
- Change the background or the theme with a single rule chosen: the ink and the swatches of the key follow the page.
- Page 32 on a dark background: no letter disappears. The fonts keep parts of one of its words in a black of their
  own.
- In a browser without COLRv1 fonts the page stays plain and says why once, not on every page.
