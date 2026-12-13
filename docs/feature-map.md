# Feature map

What a reader can do in each app, how to get there from launch, and what correct looks like. The `verify-web`,
`verify-android` and `verify-ios` skills use it twice: to find the screens a change reaches, and as the list a
PASS is measured against. When you add, move or rename a screen, a control or a theme, update this file in the same
change.

Labels are quoted as the app shows them; on the native app they are also the accessibility labels, so a UI tree or
`agent-device` finds controls by them. Native strings live in `shared/ui/src/commonMain/composeResources/values`,
web strings in `apps/web/messages/ar.json`.

## Which screens a change reaches

| Changed | Look at |
| --- | --- |
| `shared/ui/.../designsystem/theme` | every native screen below, in the three native themes |
| `shared/ui/.../designsystem/components` | the screens that use the component (search for its name) |
| `shared/ui/.../reader`, `reader/rendering` | reader, bars, page slider, index drawer edge, ayah highlights |
| `shared/ui/.../index`, `bookmarks` | index drawer: all four tabs, date and page filters, edit mode, bookmark dialog |
| `shared/ui/.../search` | search overlay, opening each kind of result |
| `shared/ui/.../study` | ayah sheet, word study panel, tafsir screen, tafsir mode, tafsir picker, tafsir manager |
| `shared/ui/.../settings` | settings screen, inline theme selector, about dialog, and the reader in the theme you chose |
| `shared/ui/.../app`, `pack`, `tour` | launch, pack gate (also without the pack), tour and replay from Settings |
| `shared/core`, `shared/data` | the screens that show the changed data (search results, index, bookmarks, tafsir) |
| `apps/web`, `packages/ui` | the web pages below that render the changed component, in the four web themes |

## Native app (Android and iOS)

### Material 3 Expressive

Android and iOS share the app palette and Material's expressive motion scheme. Check that the bars slide and
fade without moving the page, and that reversing a transition midway leaves controls usable. Buttons change
shape on press. Connected choices in Settings, the index and the word study sheet show one filled selection
and follow RTL order. With a keyboard, Tab moves an inset focus ring between interactive Material controls.
Waiting for content shows a morphing indicator. While installing the pack, the wavy
progress ring and Arabic percentage show determinate progress.

### Getting around

- **Launch** shows the pack gate until the data pack is ready, then «جولة في التطبيق» once, then the
  reader on the last page read (page 1 on a fresh install). A build without a pack stops at
  «لا تتضمن هذه النسخة بيانات المصحف».
- **App tour.** On first launch with this version, even after the former memorization tips. Swipe right or tap
  «التالي» through six examples. Tap the page to show the bars, the magnifier for a page search, hold the ayah
  number for bookmarks, tap «وضع القراءة» for the modes, tap a blank for a two-second peek or twice for a mark,
  then tap the microphone for a sample review. These are optional previews with no saved marks or microphone use.
  «السابق» and Back go to the previous step. «تخطّي الجولة» or «افتح المصحف» dismisses the tour across launches.
  Settings › «جولة في التطبيق» opens a replay immediately. «إنهاء الجولة» or skipping returns to Settings.
- **The bars hide by themselves** one second after opening the reader. Tap the page to bring them back.
- **There are no deep links or launch arguments.** The fastest way to a page: tap the page, tap «البحث», type the
  page number, press the keyboard's search key. The reader saves the page half a second after it settles, so the
  next launch opens there.
- **Tafsir mode is remembered.** If the last session left it on, the app opens in it; tap «وضع التفسير» and choose «وضع القراءة» before checking the mushaf.

### Screens

- **Reader.** 604 pages, page 1 at the right: swipe from left to right for the next page. A tap shows or hides the
  bars. Bookmarked ayahs are tinted in their bookmark's colour; with «التفصيل الموضوعي» on (the default), the
  topics of a page are shaded in turn.
  Enable «التمرير العمودي» under «الإعدادات» › «الواجهة» for continuous upward swipes across pages. The page at
  the centre is saved when scrolling stops. Disable it to resume horizontal turns on that page. The preference
  survives relaunch and applies only to reading, leaving tafsir and memorization gestures unchanged.
- **Top bar.** Laid out left to right on purpose (docs/rtl.md): «الإعدادات» and «البحث» on the left, «الفهرس» on
  the right. The current mode in the middle opens a menu: «وضع القراءة», «وضع التفسير», «وضع الحفظ», the chosen
  one ticked. In tafsir mode the mode shows as its icon only, next to the tafsir title, which still opens the book
  picker.
- **Memorization (Android and iOS).** Choose «وضع الحفظ» from the mode menu. Full screen: no top bar, no system
  bars, the same page width and line spacing as reading in portrait when space permits. Only the bottom bar stays.
  Tap a blank word for a two-second peek, drawn in the tint colour; double-tap to mark or unmark it; hold a
  word for a colour pill above it (four swatches, and a cross on a marked word). Marks are soft highlights behind
  the word, hidden or shown. Tap an ayah number to toggle that ayah, drag across words to reveal them. The page
  stays fixed and the drawer gesture is off. The bar, from the right: the pills ＋ «إظهار الآية التالية» and −
  «إخفاء آخر آية» (hold either for the whole page; «…الكلمة…» when stepping by word), the «التسميع» microphone, ▶ «الإظهار التلقائي», the
  two page arrows and ⋯ «قائمة الحفظ». On narrow screens, scroll the controls horizontally while the menu stays pinned.
  ▶ starts at once. While it plays the pills give way to «أبطأ», the interval
  («١ ث») and «أسرع», and ▶ becomes ⏸. The menu: «الفهرس», «مواضع الضعف» (a sheet of marked words in mushaf
  order: the word, «سورة … · الآية … · الصفحة …», a cross to remove), «إخفاء الصفحة كاملة», «إعدادات الحفظ» and
  «إنهاء وضع الحفظ». Back also leaves the mode. Page turns start hidden; marks persist locally.
- **Recitation (Android and iOS).** In «وضع الحفظ», tap the microphone «التسميع». Pick the surah on a
  multi-surah page and the first and last ayahs. «بدء التسميع» requests microphone permission and prepares
  [Tilawa](https://github.com/yazinsai/tilawa) lite. The first download is about 34 MB. The SDK caches its
  model and reference locally. It processes audio on the device with telemetry and recording disabled.
  Only the selected passage resets when listening starts. Words appear within the detected span, with
  the current word tinted. A red underline marks a possible mistake. «إنهاء التسميع» drains the final decisions
  and opens «مراجعة التسميع» with the words and locations to review, or a separate message if no position was
  recognized. «تسميع جديد» returns to the picker. Closing the review clears the temporary warnings, leaving
  the reader’s saved marks intact. Leaving practice or backgrounding the app cancels the take. A cancelled
  initial download may still finish caching. Permission and loading errors offer another attempt.
- **Bottom bar.** The floating slider «الانتقال إلى صفحة» fills from page 1 at its right end.
  While dragging, a card shows the surah names over «الصفحة ٥٠ · الجزء ٣», and lifting the finger opens that page.
- **Index drawer.** «الفهرس», or a swipe in from the right edge while the bars show and search is closed. It slides
  in from the right over a dark scrim and closes once a row is chosen. A short navigation bar has four tabs:
  - «السور»: a switch between «السور» and «الأرباع». Juz headers («الجزء الأول») and rows, scrolled to the current
    page; the current surah has a filled badge. Each row and each juz header opens its page.
  - «الفواصل»: the six bookmarks (a placed one opens its page; an empty one does nothing), then «آخر القراءات».
    «تحرير» shows delete buttons, an ⓘ per bookmark and «فاصل جديد…»; «تم» ends it.
  - «المفضلة» and «الملاحظات» list saved ayahs, newest first. «التاريخ» filters by local day of the last
    change. «الصفحات» lists in mushaf order and filters by page. Tap the dropdown to pick a value or show all.
    Tap a row to read its page, the star to unstar, or the note icon to edit or confirm deletion.
    In the multi-line note field, a blank draft disables «حفظ». Cancelling deletion keeps the draft.
- **Bookmark dialog.** From the drawer's edit mode, or from the ayah sheet's «فاصل آخر…» › «فاصل جديد…». «فاصل جديد»
  and «تعديل الفاصل» show «اسم الفاصل» inside the field. A blank name previews the chosen colour's name.
  Pick one of six colours and save with «تم» or the keyboard, or dismiss with «إلغاء».
- **Search.** «البحث» turns the top bar into a back arrow and the field «ابحث أو أدخل رقم صفحة». Results are
  grouped: «الصفحات»، «السور»، «الأجزاء»، «الآيات»، «الأرباع». When more than one group matches, swipe the
  horizontal filter row, choose a group to see only its matches, or choose «الكل» to restore the full list.
  A new result set starts at the top with all groups visible. The keyboard's search key still opens a typed page
  number directly. An ayah result highlights the ayah and hides the bars. Nothing found: «لا توجد نتائج».
  Back or a tap on the empty search backdrop («إغلاق البحث») closes it.
- **Ayah sheet.** Long-press an ayah's number medallion, or a part of the ayah outside a word. The title
  («البقرة: ٦٧») with «مشاركة», a bookmark card (the last bookmark used, «فاصل آخر…») and «المكتبة». The star and note actions save independently, with one editable note per ayah. Placing a
  bookmark closes the sheet and tints the ayah.
- **Word study panel.** Long-press a word. A tall sheet with «الكلمة | الآية | الصفحة | علوم السورة», tabs for the
  sections that have content, and «السابق»، «التالي»، «إغلاق». Word audio («استماع إلى الكلمة») needs the network.
- **Tafsir screen.** Ayah sheet › «المكتبة». Title «تفسير البقرة: ٦٧», the ayah, then a tab per book with its text,
  and «+» («المزيد من التفاسير») to the tafsir manager.
- **Tafsir mode.** Choose «وضع التفسير» in the mode menu. The same pager, but each page is a scrolling list: each ayah
  followed by the chosen tafsirs. Quran quotations in the cards are green in light mode and teal in dark and
  black modes. The bars stay. Nothing chosen: «لم تختر أي تفسير بعد.» and «اختيار التفاسير».
- **Tafsir picker.** The title button of tafsir mode. «نص القرآن» first, then «التفاسير المختارة» (checkboxes, drag
  handles) and «تفاسير أخرى», and «تحميل المزيد من التفاسير» at the end. With «نص القرآن» ticked the other rows
  are dimmed.
- **Tafsir manager.** «التفاسير الإضافية» lists 29 books. Tap ＋ to download one from Wahy. The circle shows
  progress and a second book waits its turn. The installed book appears in the picker and the library and
  remains readable offline after relaunch. A connection error offers another attempt. Deletion asks for
  confirmation and restores the download action. Development builds may supply some books locally.
- **Settings.** «الإعدادات» in the top bar. «الواجهة»: «المظهر» (inline, applied immediately: «حسب النظام»، «فاتح»، «داكن») and the
  full-row switches «خلفية سوداء للمظهر الداكن», «إبقاء الشاشة مضاءة» and «التمرير العمودي»; «مظهر الخط»: «التفصيل
  الموضوعي»; «الحفظ»: «اللون الأساسي للعلامات» (four swatches), «مدة الإظهار التلقائي» (＋ and −, half a second
  each) and «إظهار كلمة كلمة». «أخرى» includes «جولة في التطبيق» and «عن التطبيق».

### Themes

Three backgrounds: **light**, **dark**, and **black** (dark with «خلفية سوداء للمظهر الداكن» on). With «حسب
النظام» the app follows the system (`adb shell cmd uimode night yes`, `xcrun simctl ui <UDID> appearance dark`);
«فاتح» and «داكن» ignore it. Black can only be set in the app. The theme is stored with the app's data, so write
down the settings you found and set them back when you are done.

## Web app

There is no mushaf on the web yet: it is the surah index and a page per surah. Every page has the skip link «انتقل
إلى المحتوى», a header with the home link and the theme button «المظهر», and a footer.

- **`/`, the surah index.** «فهرس السور», the count of surahs and ayahs, the search field «ابحث عن سورة» and 114
  rows from الفاتحة to الناس. Search takes an Arabic name without diacritics, a number or a Latin name; «امسح
  البحث» and Esc clear it; a status line counts the results. Nothing found: «لا توجد سورة تطابق «…»» with a hint.
- **`/surah/1` to `/surah/114`.** «سورة البقرة», its details («ترتيبها في المصحف»، «عدد آياتها»، «نزولها»), a card
  saying the ayah text is not published yet (expected), and «السورة السابقة» / «السورة التالية». Surah 1 has no
  previous link and surah 114 no next link: check both ends when you touch the pager.
- **Anything else**, `/surah/115` included: «الصفحة غير موجودة» with a 404 status.
- **Redirects.** `/ar`, `/en` and anything under them go to the same path without the prefix.
- **Themes.** «حسب النظام» (the default), «فاتح», «داكن» and «ورقي» (sepia), from the theme button. next-themes keeps
  the choice in `localStorage` under `theme`.
