---
paths:
  - "shared/ui/src/commonMain/kotlin/reader/Reader{Screen,ViewModel,Mode,Position,Pages,Panels,Controls,Layout}.kt"
  - "shared/ui/src/commonMain/kotlin/reader/Reader{Bars,BottomBar,Toolbar,Rails}.kt"
  - "shared/ui/src/commonMain/kotlin/reader/{PagesInMode,MushafPager,MushafPageView,AyahNumberNodes}.kt"
  - "shared/ui/src/commonMain/kotlin/reader/{PageRoom,CompactSpread,RailTools,SurahCard,PageSlider}.kt"
  - "shared/ui/src/commonMain/kotlin/reader/Surah{Presses,Request,Sheets}.kt"
  - "shared/ui/src/commonMain/kotlin/study/SurahInfo{Sheet,ViewModel}.kt"
  - "shared/ui/src/commonMain/kotlin/reader/{DisplaySheet,SystemBars,VolumeButtons,DoNotDisturbHost}.kt"
  - "shared/ui/src/commonMain/kotlin/reader/rendering/{PageDrawing,PageGeometry,PageHitTest,PageGuide,SurahPlace}.kt"
  - "shared/ui/src/commonMain/kotlin/reader/rendering/{SavedMarks,HighlightOutlines}.kt"
  - "shared/ui/src/commonMain/kotlin/designsystem/WindowShape.kt"
  - "shared/ui/src/commonMain/kotlin/designsystem/components/{ModalSheet,SheetColumns}.kt"
  - "shared/ui/src/commonMain/kotlin/settings/DoNotDisturbRow.kt"
  - "shared/ui/src/androidMain/kotlin/reader/{ReaderVolumeButtons,SystemBars.android}.kt"
  - "shared/ui/src/androidMain/kotlin/designsystem/WindowShape.android.kt"
  - "shared/ui/src/iosMain/kotlin/{reader/SystemBars.ios,designsystem/IosFold}.kt"
  - "apps/android/src/main/kotlin/com/haithamassoli/aywabayan/reading/AndroidDoNotDisturb.kt"
  - "apps/web/src/reader/{reader,pager,pages,mushaf,chrome*,mode-*,display,sheet,page-size,page-slider*,surah-info}.tsx"
  - "apps/web/src/reader/{window-shape,turns,marker-target,word-press,chrome-parts}.ts"
  - "apps/web/src/reader/reader.css"
---

# The reader

The app opens on the mushaf, at the page last read. [Tajweed](tajweed.md), the [text mushaf](text-mushaf.md) and the
[tafsir mode](tafsir.md) build on it.

## What each window shows

The layout follows the window's size and fold, never the device's name.

| Window | Android and iOS | Web |
| --- | --- | --- |
| Upright phone | One page, top bar and toolbar | The same |
| Cover screen of a folding phone | One page, all rails at the right edge | By size alone |
| A narrow window lower than that | One page, a rail at each side | By size alone |
| Phone on its side | A wide page that scrolls, or two (below); rails | A wide page that scrolls; rails |
| At least 600 wide | One page, rails | The same |
| Landscape, at least 900 × 600 | Two facing pages, rails | The same, once «أفقية» is chosen |
| Folding phone open, flat or like a book | Two pages that meet at the fold | By size alone |
| Folding phone bent like a laptop | Page above the fold, controls below | By size alone |

- «صفحتان في الوضع الأفقي» (Android and iOS, off at first) gives a phone on its side two pages. Not on tablets.
- «عمودية» and the memorization show one page in every window, on the web beside the panel of the memorization in a
  landscape one. On Android and iOS the scrolling page stops growing at the width its image is sharp at, so a tablet
  on its side shows most of a page, clear of the rails.

## What a layout change must keep

- **The bars never move the page.** Only the row of a recitation, the automatic scroll or the voice takes room from
  it.
- **Nothing crosses the fold**: no line of text, no button. A running session keeps to the left half.
- **Turning, folding and resizing keep the page, the mode and the recitation.** Of two pages, the one asked for or
  recited is the one a narrower window shows. What scrolls keeps the lines it was at.
- **The page number and its hizb never stand over the lines.** They stay under the last one, also where the page
  scrolls, or beside them on two pages of a phone on its side.
- The odd page is on the right. The top bar is laid out left to right on purpose ([rtl.md](../internals/rtl.md)).

## Marks and presses

- One tint wins on an ayah: just opened, then recited, bookmark, note, star, topic.
- An ayah opened by a link or a search hides the bars, because a tap to hide them would clear its highlight.
- «التفصيل الموضوعي» (off at first) shades the topics, in the plain and the tajweed mushaf alone.
- A tap on an ayah number opens the [ayah sheet](ayah.md), a long press on a word (or a mouse click, on the web) its
  study, any other tap the bars.
- TalkBack and VoiceOver offer the sheet and the study as actions of each ayah number, except while memorizing.

## The card of a surah

A tap or a long press on a surah's name, over its first ayah or at the top of the page, opens a card: where it was
revealed, its ayahs, its place in the order of revelation and its aim in a sentence. From there it is recited from its
first ayah, or «علوم السورة» opens in the [study](ayah.md).

- The names in the [text mushaf](text-mushaf.md) and the [tafsir mode](tafsir.md) open it too, and so does the button of
  each surah in the [index](index-and-marks.md).
- The names on the page do not answer while memorizing, and the card from the index offers no recitation then.
- While the page scrolls by itself a tap on a name is for the bars, and only a long press opens the card.
- On the web without a connection the card may come without the aim.

## Bars, slider and «العرض»

- **The menu of the modes holds how the page looks, «الأدوات» what the reader does.** A new feature goes by that rule.
  On the phones the button says «الأدوات» only where the longest name of a surah leaves it room, and while no ring of
  «وردي» stands beside it.
- On the phones the bars stay until the reader has hidden them once, and leave by themselves at later launches. On the
  web they do so on touch screens. The tafsir mode keeps them.
- The slider opens a page only when let go. On the phones it names the juz that starts on a page: on 121 and 201, one
  more than the page's header.
- «العرض» and the settings change the same choices. «حركة الصفحات» starts as «أفقية» on the phones and «عمودية» on the
  web.

## Sheets

- On Android and iOS a pull closes a sheet, from its header or from content scrolled to the top.
- In landscape from 900 × 600 a sheet about the page stands in the left half, or in the right one for an ayah of the
  left page, and the page beside it stays readable. The web leaves that page in use beside an ayah, a word or a tafsir
  (not while memorizing): see [below](#beside-a-panel-on-the-web). «العرض» stands off the text whose size it sets. The
  memorization's sheets stand over its panel.

### Beside a panel, on the web

- A press on another word or number goes on in the same panel. Beside a tafsir a number shows the tafsir of that ayah,
  from the same book. The panel changes its edge only when it would cover what was pressed.
- A press on the rest of the page is for the bars, and leaves the panel open. So does turning the page. Going to an ayah
  closes it.
- The keys turn the page once the reader has pressed it, and are the panel's while the focus is there. Escape closes
  the panel from both.
- Turning the window makes the panel modal or frees the page again. A note being written stays on top, with its text.

## The phone while reading

- **«إبقاء الشاشة مضاءة»** is on at first on the phones and off on the web.
- **«التحكم بأزرار الصوت»** (Android, on at first): volume up is the next page, or the next step while memorizing. The
  system has them while a recitation plays, a take listens or something covers the page.
- **«عدم الإزعاج أثناء القراءة»** (Android 10 and later, off at first). While the mushaf is on screen the phone is in
  a mode of its own that silences notifications, not calls, alarms or the recitation. It ends when another screen
  covers the mushaf or the phone locks, and never ends a Do Not Disturb the reader turned on. The app's own reminders
  are silenced too, except those allowed in silent mode. The choice stays on the device, out of the backup.

## Keys, wheel and zoom

- The wheel (web), Space, Page Down and the up and down arrows scroll with «عمودية» and turn pages with «أفقية». The
  left arrow is always the next page.
- On Android and iOS the keys work on a hardware keyboard, and scroll a page of text before they turn it. They are the
  page's until Tab moves to a button, and do nothing in the memorization.
- «حجم الصفحة» (web) is a button of the rails, apart from «حركة الصفحات». «صفحة كاملة» and «صفحة مكبّرة» keep the motion;
  «صفحتان متقابلتان» needs a window with room for two and switches to «أفقية», which ends the automatic scroll.
  - A size that would hardly change the page is not offered, and with one left there is no button.
  - It lasts for the visit. A phone on its side opens enlarged in both motions.
  - A change keeps the page, its place in the window and an automatic scroll.

## Check

- Show and hide the bars on an iPhone without a notch and on an iPad: the page stays still.
- Fold or turn the phone while an ayah of the left page is recited: the single page is that one.
- Turn a phone on its side while memorizing: the page does not become 604.
- On an iPad on its side, open an ayah of each of the two pages: the sheet never covers it.
- On page 604, open the card of each of the three surahs by its name at the top: each opens its own.
- With a hardware keyboard, close a sheet and the search: the arrows turn the page again.
- On iOS, pull a long sheet down by its content: it follows, and a flick closes it.
- On the web, write half a note beside the page and turn a tablet: Escape then closes the note alone.
- Take the Do Not Disturb access away: the switch shows off, and turns on again once it is back.
