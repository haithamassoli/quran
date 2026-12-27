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
| `shared/ui/.../designsystem/theme` | every native screen below, on the four backgrounds («Themes» below) and in each «السمة» |
| `shared/ui/.../designsystem/components` | the screens that use the component (search for its name) |
| `shared/ui/.../listening` | listening mode, system playback controls, Android Auto and CarPlay, downloads and backgrounds |
| `shared/ui/.../reader`, `reader/rendering` | reader, bars, page slider, index drawer edge, ayah highlights |
| `shared/ui/.../index`, `bookmarks` | index drawer: all five tabs, date and page filters, edit mode, bookmark dialog |
| `shared/ui/.../wird`, `shared/core/.../wird` | «وردي» and its sheets, the ring in the reader's bars, its notification and its widget, and the counting itself: read a page for a minute and see it there |
| `shared/ui/.../search` | search overlay, opening each kind of result |
| `shared/ui/.../study` | ayah sheet, word study panel, tafsir screen, tafsir mode, tafsir picker, tafsir manager |
| `shared/ui/.../annotations` | tafsir highlights and notes in tafsir mode and on the tafsir screen, «التظليلات» in the index |
| `shared/ui/.../reminders`, native reminder hosts and widgets | prayer times, notification settings, widget picker, home screen, Lock Screen and Dynamic Island |
| `shared/ui/.../downloads` | «إدارة التنزيلات» from Settings, from «التلاوات المحفوظة» in listening mode and from the tafsir manager, upright and sideways, and the tajweed colour key, which has the row of the tajweed mushaf |
| `shared/ui/.../backup`, `shared/data/.../backup`, `shared/core/.../backup` | «النسخ الاحتياطي والنقل» in Settings on the phones and the web, and a file carried between them both ways |
| `shared/ui/.../account`, `shared/data/.../account`, `shared/core/.../sync`, `packages/backend` | «الحساب والمزامنة» on the phones and the web, and one change carried between two devices both ways, a deletion too |
| `shared/ui/.../settings` | settings directory, its sections and its search (list and detail on a wide window), «الإشعارات والأذان», «أدوات الشاشة الرئيسية» and «إدارة التنزيلات» as places a search result opens, and the current values of «وردي» and «خطة الحفظ», and the reader in the theme you chose |
| `navigation/AppShortcuts.kt`, `apps/android/.../shortcuts`, `PhoneSceneDelegate.swift`, `ReadingIntents.swift` | the app icon's shortcuts, the same from Spotlight and the Shortcuts app, the reading widgets' links and the site's addresses («Links»), from a running app and from a cold start |
| `settings/AppIcons.kt`, `apps/android/.../icons`, the manifest's `activity-alias` entries, `AppIcon-*` in the asset catalog | «أيقونة التطبيق» in «المظهر والألوان» («Settings»), the icon on the home screen, its shortcuts and the app opened from it |
| `shared/core/.../links`, `apps/web/src/lib/address.ts`, `reader/ReaderShortcuts.kt` | «Links» below, on the web and in both apps |
| `shared/ui/.../widgets`, `apps/android/.../widgets`, `ReadingWidgets.swift` | the widgets «الفواصل», «وردي», «ورد الحفظ» and «آية اليوم», their samples in «أدوات الشاشة الرئيسية» |
| `shared/ui/.../app`, `pack`, `tour` | launch, pack gate (also without the pack), tour and replay from Settings, «ما الجديد» of a reader from before it |
| `shared/core`, `shared/data` | the screens that show the changed data (search results, index, bookmarks, tafsir) |
| `apps/web`, `packages/ui` | the web pages below that render the changed component, in all web themes; `reader/ornaments/themes.css`: all of them, in each «السمة» |

## Links

One address names a place in the mushaf on the web and in the apps (`QuranLink` in `shared/core`). It shows its place
and never acts: no sound, no microphone, nothing saved but the last page read.

| Address | Opens |
| --- | --- |
| `/surah/2` | the page the surah starts on |
| `/surah/2/255`, `/surah/2/255-257` | the ayah or the ayahs, tinted on their page until a tap or a page turn |
| `/page/50`, `/juz/30`, `/hizb/59` | the page, or the one the juz or the hizb starts on |

| Query | Adds |
| --- | --- |
| `mode=reading`, `tajweed`, `text`, `tafsir`, `practice` or `listening` | the mode for this visit; the next launch opens in the reader's own, and so does closing the memorization or listening on the web. `listening` waits, paused, on the ayah |
| `tafsir=saadi` (a book's slug, `irab` or `nozool`) | the ayah's tafsir in that book; the apps offer «تحميل» for a book that is not on the device. With `mode=tafsir` the web reads the whole page in that book, and the apps open the ayah's tafsir over their tafsir mode, whose books stay the reader's. Without an ayah the apps leave it out |
| `word=2` | the word study on that word of the one ayah |
| `reciter=alafasy` | that voice, with `mode=listening` |

- An unknown query, or one out of range, is left out and the place still opens. `/surah/115`, `/page/605` and
  `/surah/2/287` answer 404 on the web; the Android app hands them to the browser and so does iOS.
- The preview of a link (`og:url`) names its place without the query, because the pages are static: a tap on the card
  that Facebook or LinkedIn draws opens the ayah in the reader's own mode.
- Older links (`/#ayah-2255`, `/#page-50`, `/surah/2#page-50`) still open, and the web rewrites them to the new form.
- **In the apps.** Android verifies `/.well-known/assetlinks.json` for the release build alone. To open links in a debug
  build: `adb shell pm set-app-links --package com.haithamassoli.aywabayan.debug 2 quran.assoli.site`, then
  `adb shell pm set-app-links-user-selection --user 0 --package com.haithamassoli.aywabayan.debug true quran.assoli.site`.
  iOS needs a signed build and `/.well-known/apple-app-site-association` on the live site; on a simulator, open
  `aywabayan://open?link=<the address, percent-encoded>`, which takes the same path from `AppShortcuts` on.
- A link closes the screens and sheets over the reader, like an icon shortcut. On a first launch it shows the ayah and
  leaves «جولة في التطبيق» for the next one.

## Native app (Android and iOS)

### Material 3 Expressive

Android and iOS share the app palette and Material's expressive motion scheme. Check that the bars slide and
fade without moving the page, and that reversing a transition midway leaves controls usable. Content that
arrives in an open sheet or list fades in with a small rise. Buttons change
shape on press. Connected choices in Settings, the index and the word study sheet show one filled selection
and follow RTL order. With a keyboard, Tab moves an inset focus ring between interactive Material controls.
Waiting for content shows a morphing indicator. While installing the pack, the wavy
progress ring and Arabic percentage show determinate progress.

### Getting around

- **Launch** shows the pack gate until the data pack is ready, then «جولة في التطبيق» once, then the
  reader on the last page read (page 1 on a fresh install). A build without a pack stops at
  «لا تتضمن هذه النسخة بيانات المصحف».
- **Update offer.** At launch, past the pack gate and the tour, when the store has a newer version. Android: Google
  Play's own flexible-update sheet (only for an app installed from Play); the download runs while the reader reads,
  then a message «نُزّل التحديث. أعد تشغيل التطبيق لتثبيته.» with «أعد التشغيل», again at each return to the app
  until it is installed. iOS: a dialog «يتوفّر إصدار جديد» («الإصدار ١.٤.٠ من آي وبيان متاح الآن في متجر
  التطبيقات.») with «تحديث», which opens the app's App Store page over the app (the App Store app if it cannot
  load), and «لاحقًا». Only the published app, for a version out for a day that the device's iOS can run. Declining
  puts that version off for three days; a newer one is offered at once.
- **App tour.** On first launch with this version, even after the former memorization tips. Seven pages in a pager
  that swipes like the mushaf (the next page comes in from the left), with a dot per page (the current one wider)
  that screen readers hear as «الخطوة N من ٧». The first six picture what the app does and react to nothing but
  the swipe: a still copy of a reader surface in the current theme, a title and two lines.
  1. «أهلًا بك في آي وبيان»: a pattern of eight-pointed stars from the top of the screen down to the title, around a
     large star with the «آي» of the app icon, which turns an eighth into place once (still under reduced motion;
     no large star on a phone on its side). It leaves with the page. Its button reads «لنبدأ». On a first launch,
     signed out and in a build with accounts, «لديك حساب؟ استعد بياناتك» under the words ends the tour and opens
     «الحساب والمزامنة» over the reader.
  2. «المس الصفحة لإخفاء الأدوات أو إظهارها»: a page with its bar and the result of a search for page 50.
  3. «المس رقم الآية لتقرأ تفسيرها»: an ayah with the bookmark colours, a tafsir card, and «اضغط مطوّلًا على كلمة».
  4. «اجعل لك وردًا كل يوم»: the ring of «وردي» at ten minutes of fifteen, its week, and «قرأت من مصحفي».
  5. «اختبر حفظك في «وضع الحفظ»»: hidden words with one peeked and one marked, and «الآية التالية».
  6. «استمع، وسمّع من حفظك»: three reciter chips over a still wavy line (flat under reduced motion), and the
     recitation check with a skipped word over a dashed red line.
  7. «اختر ما يريحك في القراءة»: a page preview, the theme (حسب الجهاز، فاتح، داكن), «السمة» as the strip of frames
     of the display sheet, page motion (أفقية، عمودية) and «إبقاء الشاشة مضاءة». These write the same settings as
     Settings and the display sheet.

  «تخطَّ» (top left, pages 1 to 6) jumps to the setup page; the first launch ends only with «افتح المصحف» on it, or
  with the account link.
  The back button (top right, from page 2) and Back go to the previous page; Back on the welcome does nothing on
  first launch. The Quran text of the pictures is Al-Fatiha from the pack in the Hafs font, or abstract lines
  without it. Settings › «المساعدة وعن التطبيق» › «جولة في التطبيق» replays the tour; its first page has a back button and Back returns to
  Settings, and the last button reads «إنهاء الجولة».
- **«ما الجديد».** Once, to a reader who finished the tour in a version before it: a sheet over the mushaf just after a
  launch, with «وردي», «حفظي» and, signed out, «الحساب والمزامنة»; each opens its screen, and Back returns to the
  reader. A row, a swipe or a tap outside ends it for good. A new reader never sees it, and a launch that leads
  elsewhere (a shortcut, a widget, a link, the listening screen or a memorization left open) keeps it for the next one.
- **The bars hide by themselves** one second after opening the reader. Tap the page to bring them back. On a fresh
  install they stay until the first tap on the page hides them, so a new reader can see what they offer.
- **Study tip (Android and iOS).** Once, over the page of the reading, tajweed or text mushaf mode, a card «تلميح» with a
  still hand icon settles under the top bar (into its place while the bars are hidden): «اضغط مطوّلًا على كلمة
  لدراستها، والمس رقم الآية لخياراتها.» and ✕ «إغلاق التلميح». It waits while the search, the drawer, a sheet, the
  auto-scroll or «تتبّع قراءتي» is over the page, while an ayah a link or a search opened is tinted, and in the text mushaf until its own tip about the size of the text is over with. It never shows in memorization or the tafsir mode. It leaves for
  good when closed, or once a long press or a tap on a number opens the word study or the ayah sheet from the page.
- **Reader navigation.** Widgets and reminders open «الإشعارات والأذان». The fastest way to a page is a link («Links»
  above); by hand, tap the page, tap «البحث», type the page number, press the keyboard's search key. The reader saves the page half a second after it settles, so the
  next launch opens there.
- **App icon shortcuts (Android and iOS).** A long press on the app's icon lists four:
  1. «بحث» («ابحث في القرآن»).
  2. «وردي» («ورد القراءة والختمة»), or during a khatma «تابع ختمتي» with the page it goes on from («تابع ختمتي، ص ١٤٧»;
     on iOS «الصفحة ١٤٧» is its subtitle). A khatma that has not begun yet or is finished shows «وردي»; a paused one
     keeps «تابع ختمتي».
  3. «حفظي» («احفظ وراجع») once there is a plan of memorization, else «استمع» («تابع الاستماع»).
  4. The bookmark placed last with its ayah («الفاصل الأحمر، البقرة: ٢٥٥»; on iOS the ayah is its subtitle), else the one
     of «استمع» and «حفظي» that is not in the third place.

  They appear after the first launch and follow the khatma, the plan and the bookmarks while the app is on screen: read a
  page of the khatma, leave at once, and the label names the next page. «استمع» opens «وضع الاستماع» over the current
  screen and resumes the recitation, as the player widget does; «وردي» and «حفظي» open over it too. The others close the
  screens and sheets over the reader first: «بحث» opens the search over the page, «تابع ختمتي» turns to the page the khatma
  is on by then, which is further than the label says after the + of the widget, and the bookmark turns to its page and
  shows its ayah, or opens the tafsir it marks. «تابع ختمتي» pinned to an Android home screen opens «وردي» after the
  khatma. Check each with the app running (from Settings, and over a sheet of the memorization) and after ending it. On
  Android the reader stays one activity: start the app from a shortcut, open a screen, go home and tap the icon, and that
  screen is still there.
- **Siri, Spotlight and the Action button (iOS).** «تابع ختمتي», «استمع», «وردي», «حفظي» and «بحث» are App Shortcuts, there from
  the installation on for every reader («تابع ختمتي» opens «وردي» without a khatma): in the Shortcuts app under the app's
  name, in Spotlight, as the shortcut of an iPhone's Action button, and by voice to an Arabic Siri with the
  app's name, «تابع ختمتي في آي وبيان». Each opens the app where the icon's shortcut does. A simulator hears no Siri, and
  the debug build is called «آي وبيان (تطوير)» there too.
- **Tafsir mode and the text mushaf are remembered.** If the last session left one on, the app opens in it; tap the
  mode («وضع التفسير» or «المصحف النصي») and choose «المصحف» before checking the mushaf. A tafsir mode saved
  with the former «نص القرآن» choice of the tafsir picker opens as «المصحف النصي».
- **Memorization and listening are remembered too.** An app closed in «وضع الحفظ» opens in it again, on the last
  page, every word hidden; one closed on «وضع الاستماع» opens on that screen, paused, with the reader under it for
  «رجوع». Leaving either («إنهاء», «رجوع» or Back) returns to the view it covered, which the next launch opens.

### Screens

- **Reader.** 604 pages, page 1 at the right: swipe from left to right for the next page. A tap shows or hides the
  bars, except on an ayah number, which opens the ayah sheet. On Android and iOS a screen reader finds each ayah
  number of the page, in the order of the Quran, named «البقرة: ٦٢», whose action «خيارات الآية» opens the ayah
  sheet and whose action «دراسة الكلمات» the word study on its first word (not while memorizing or beside the
  tafsir or the text). Bookmarked ayahs are tinted in their bookmark's colour and their number medallion shows the bookmark.
  A favorite is tinted gold with a star in its medallion, an ayah with a note teal with the note symbol; a bookmark
  wins over both, and a note over a star. With «المتشابهات» on (off by default), a thin
  line runs under the words that tell an ayah from up to three others like it (البقرة ٥٨: «قلنا ادخلوا»), in every
  reading layout and in the text mushaf; a touch on one opens its similar passages, and a long press the word as ever.
  Once something is memorized in «حفظي» only what resembles another memorized ayah has the line, unless «العرض» ›
  «نطاق المتشابهات» says «في القرآن كله».
  It never shows in «وضع الحفظ» or while a voice is followed. With «التفصيل الموضوعي» on (off by default), the topics of a page are shaded
  in turn.
  Choose «عمودية» under «العرض» › «حركة الصفحات» («التمرير العمودي» in the settings is the same choice) for
  continuous upward swipes across pages. The page at the centre is saved when scrolling stops. Choose «أفقية» to
  resume horizontal turns on that page. The preference survives relaunch and applies to reading, tajweed and the
  text mushaf, leaving tafsir and memorization gestures unchanged.
- **Facing pages (Android and iOS).** In a landscape window of at least 900 × 600 dp, or on an open folding phone
  whose halves each hold a page at least 300 dp wide (iPhone Duo open, flat or half-open like a book; Pixel Fold
  open), reading and tajweed show two pages that meet at the spine, the odd page on the right. On a folding phone
  they meet at the fold, with a small gutter on each side so no line runs over the crease. A swipe turns the pair.
  The index, search and the slider still open an exact page, beside its neighbour. Showing or hiding the bars does
  not move the pages. Folding, unfolding or turning the device keeps the page, the mode and the recitation.
  Portrait, «عمودية» and memorization show one page; tafsir shows one page beside its tafsir.
- **Two pages on a phone on its side (Android and iOS).** A landscape window too low for facing pages but about
  1.6 times as wide as tall (a phone held sideways, Galaxy S23 or iPhone 11; not a fold, a tablet or a square
  window) shows one wide page that scrolls inside itself, the footer fixed, unless «صفحتان في الوضع الأفقي» is on
  (off by default). Then reading and tajweed show two facing pages, the odd page on the right, whose 15 lines fill
  the height on each side of the spine; each page's juz and surah names (one under the other, smaller when long,
  as «الإخلاص الفلق الناس» on page 604) and its footer frame with the page number and quarter stand in the outer
  margin, against the page and clear of a notch or Dynamic Island. A swipe turns the pair. «التمرير التلقائي»
  scrolls the single column and ends on the same pair; the docked player shrinks the pair above it. The rails
  float over the margins. Upright, «عمودية», memorization and tafsir show one page as before.
- **Side rails (Android and iOS).** In a window at least 600 dp wide, or a short one such as a folding phone's cover
  screen or a phone on its side, the page starts below the status bar, so the time never lies on the juz and surah
  names, and keeps that room while the bars are hidden; the top bar and the bottom toolbar become two floating rails
  that slide in from the left and right edges, each side in small groups apart, the lower ones ending at about three quarters of the
  height (at the foot of a phone on its side). Right side: «الفهرس», «البحث» and «الإعدادات» in the top corner; below,
  «الوضع» alone (the mode's icon over a small chevron, on the mode's tonal colours; in tajweed the palette and in
  tafsir «اختيار التفاسير» follow it), which opens the menu of the modes beside the rail. Left side: «ص ١» over a
  vertical page slider with page 1 at the top and a bar of a thumb (preview card beside the rail, a tick at each
  surah); below, «التمرير التلقائي», «تتبّع قراءتي», «العرض» and «استماع», filled. On a phone on its side ⋯ «الأدوات»
  stands for the first three and opens them with their names beside the rail (in tafsir «العرض» takes its place); a
  tap anywhere else or Back closes them. There the menu of the modes shows all six without scrolling and leaves out
  «حفظي», which is in «الأدوات» of «وضع الحفظ». An upright cover screen (iPhone Duo, 466 × 678) stacks both sides at
  the right edge, away from the rounded corners, and keeps the status bar hidden while they show: index, search and
  settings, then the mode, then page, slider, ⋯ and listen. A running recitation, automatic scroll or «تتبّع قراءتي» keeps one row at the foot,
  between the rails and in the left half of two pages, never across the fold. Long-press any rail icon for its name.
- **Every sheet (Android and iOS)** ends below the status bar and follows a finger dragging it down by its header or
  by its content scrolled to the top. Let go while moving down, it closes after about 56 dp, or at once with a flick;
  let go at rest, only past half its height. Dragged back up to where it was it stays open, and a list flung to its
  top does not close it. Each has a small handle over its title, on its inner pages too, upright and on a phone on
  its side, and no ✕: pulling it down, a tap beside it and Back close it. What a sheet changes applies at once, or
  as it closes (the method and the minutes of the prayers), so none has «تم»; only a draft (a note, a bookmark's
  name) ends with «حفظ» or «تم» beside «إلغاء» instead.
- **Sheets and tools on a phone on its side (Android and iOS).** A landscape window lower than 480 dp and at least
  560 dp wide (Galaxy S23 at 780 × 360, iPhone at 874 × 402) splits the sheets that stack sections into two columns,
  each scrolling on its own, with a lower header: the ayah sheet (the bookmarks on the
  right; the row of tiles and «تفسير الآية» on the left; «فاصل آخر…» keeps the whole width), the tafsir's
  «…» sheet, «القارئ والسرعة» (a smaller speed control on the right, the reciters on the left) and «أدوات الحفظ»
  («حفظي» and «تدرّب» as low cards with the icon beside the name on the right; «راجع» and the foot on the
  left). Memorization puts its panel in the left half and the page, full height, in the right half with ＋
  «التالية» over − «أخفِ» in a rail at the edge; the panel keeps the top row, «خطوة الإظهار» and the bar with
  «سمّع», and the tools stay in «الأدوات». In «وضع التفسير» and «تفسير الآية» the highlight toolbar shows icons
  only (long press or a screen reader names them), is narrower, and the text ends above it: a selected passage
  scrolls up clear of it. The «ملاحظة» sheet scrolls and the quote keeps to a shorter height.
- **Tabletop (Android and iOS).** A folding phone half-open on a horizontal fold (iPhone Duo held sideways and bent
  like a laptop) shows the page above the fold and the toolbar centred below it, with «الإعدادات», «البحث», the
  mode and «الفهرس» in a row above the toolbar's own.
- **Automatic scroll (Android and iOS).** «التمرير التلقائي» under ⋯ in the bottom bar (the left rail in a wide window) starts it from either direction in reading,
  tajweed and the text mushaf: a horizontal page turns vertical at the same page, the bars hide and one row of controls stays at the
  foot of the page. «أبطأ» and «أسرع» change the pace from ٠٫٥× to ٣× (١× is one page per minute), which the next
  session keeps. Pause with «إيقاف التمرير التلقائي» or drag the page. Tap the page to show or hide the bars above
  the controls. ✕ «إنهاء التمرير التلقائي», Back or another mode ends it, and a horizontal reader returns to
  horizontal turns on the page reached. Opening search, the index, a sheet or another screen pauses it, as does
  reaching the bottom of page 604. It never starts or resumes on its own. In the text mushaf the text of the page
  scrolls, one page's text a minute at ١× whatever its size, and once its last lines had their time the next page
  opens at its top and goes on; a drag on the text or a swipe to another page pauses it. In «عمودية» the text goes on
  through the pages without a stop. The tafsir mode does not offer it.
- **Following the voice (Android and iOS).** «تتبّع قراءتي» (a microphone, after «التمرير التلقائي» in the bottom
  bar and the left rail) in reading, tajweed and the text mushaf. The first time, a dialog «تتبّع قراءتي» explains it
  with «بدء التتبّع» and «إلغاء» (the same note as memorization's: the voice stays on the device), then the system
  asks for the microphone. The bars hide and one row stays at the foot: ✕ «إنهاء تتبّع قراءتي», the state
  («تنزيل ملفات التسميع ٧٠٪» the first time, «جارٍ تجهيز التتبّع…», «أستمع إليك… ابدأ القراءة», then «البقرة · الآية ٤»)
  and the microphone. Read aloud from anywhere: the memorization's model finds the place in the whole Quran, the
  ayah is highlighted as a recited ayah, its current word is tinted darker, and the page turns (or, two pages away
  or more, jumps) to follow the reader; in the text mushaf the word is tinted in the ayah's text and its line is
  scrolled into view (in «عمودية», kept in the upper half of the screen). The last word of a page opens the next one, so the reader sees how it begins before reading
  on: of two facing pages, the last word of the left page turns the pair; in «عمودية» of the drawn pages the next
  page scrolls to the top unless it is already the page in the middle, and the text mushaf scrolls on by itself; page 604 stays. Check: finishing 78:30, the last ayah of
  page 582, opens page 583 before 78:31 is read. While similar passages are told apart the last word stays and the page waits. A finger on the
  page is never fought: the next word turns again. ✕, Back, another session (listening, automatic scroll), the tafsir
  mode, memorization or leaving the app ends it. Nothing is recorded or kept. On an emulator the voice reaches the
  model only if the host's microphone is passed through.
- **Listening.** Tap «المصحف» › «وضع الاستماع». From the top: «رجوع», the surah's artwork in a cookie shape,
  the surah «سورة الكهف» over «الجزء ١٥ · مكية · ١١٠ آيات» (no juz without the pack) and «قائمة السور»; the ayah;
  the reciter card; the ayah slider with «الآية ١٠» and «من ١١٠» in pills under it; previous, play and next; «عشوائي»,
  «مؤقّت النوم», «التنزيلات» and «الخلفية», in two rows of two where a word would not fit in one (a 320 dp phone, or
  large text on a 360 dp one); the surah dial. Play the centred ayah, check its glow and the transition at the end, and scroll a
  long ayah such as 2:282: the ayah fades at the edges of its stage and never draws over the controls. The ayah is as
  large as its stage can hold, with even lines and no word broken, larger in a wide window (18:14, one line long, is
  no longer small on a tablet); the ayahs around it show only when that leaves it a comfortable size. While the
  voice is heard the heard part of the slider waves; paused, or with reduced motion set in the system, it lies
  flat. Drag the slider or step between ayahs. Scroll the surah dial without changing the audio, then tap a name
  to play it; a screen reader hears each surah on it as an option and which one is selected. Each surah
  remembers its own ayah. Changing the reciter keeps that ayah. After a surah, continue with the same voice in the
  next one. On a real phone, feel a light tick for each surah on the dial, along the ayah slider and on the
  buttons, and none when the audio moves on by itself.
  The end of «الناس» stops playback. Back, locking the screen or going Home keeps playing, and the reader shows the
  recitation's controls (next item). System media controls and headphones skip whole surahs.
  - **The surah's colours and artwork.** Each surah has one of twelve calm palettes (neighbouring surahs differ): the
    artwork, the play button, the heard part of the slider and the «ألوان السورة» background follow it, and move into
    the next surah's colours when the recitation does. The artwork is three cookies of nine soft lobes inside each
    other, without a corner, with «سورة …» in the mushaf's title font (the plain name without the pack) over the surah's
    number. The same artwork, square, is the cover of the system's media controls: the notification, the lock screen
    and, on Android 13 and later, the quick settings player, which fills its card with it and takes its colours from it;
    on iOS the lock screen and Control Centre.
  - The reciter card (a voice icon in a golden tile, «القارئ», the name, the speed and a chevron) opens «القارئ
    والسرعة». The speed is golden when it is not ١×. The sheet: «سرعة التلاوة», the speed large between − «أبطأ»
    and + «أسرع» (٠٫٠٥ a press, dimmed at the ends), a slider from ٠٫٥× at its right end to ٣× (a screen reader hears
    «سرعة التلاوة» and the speed), and the connected buttons ٠٫٧٥×، ١×، ١٫٥×، ٢× (none filled at a speed between
    them, such as ١٫٣٥×). Each change is heard at once from the same word, at the same pitch, and kept for the next
    ayahs and launches (change it while paused: nothing starts playing); a saved speed off the steps opens as ١×. Then «ابحث عن قارئ» (a field «اسم القارئ», any
    part of the name, with or without hamza and tashkeel, «عبدالله» as one word or two, «لا يوجد قارئ بهذا الاسم.» when nothing matches) and
    the 169 recitations, the one chosen when the sheet opened first, each with a radio, a tag
    after the name of a special recording («مجوّد», «المصحف المعلّم», «رواية ورش»; on the card the tag follows «القارئ») and «متاحة دون اتصال», «تنزيل ٦٢٪» while its download runs, or
    «تُبثّ من الإنترنت». Thirteen reciters play one file per ayah; the others play whole-surah
    files that the app cuts at each ayah's time (Wahy's or MP3Quran's timings). Eight of these recite Warsh, whose
    ayahs are moved to the count of the mushaf: with «محمود خليل الحصري» «رواية ورش», al-Fatihah starts with the
    basmala as ayah ١, and البقرة ١ and ٢ are heard as one. Check that a surah-file reciter such as «ماهر
    المعيقلي» starts on the chosen ayah, runs into the next ayah without a gap and follows it with the glow, and
    that speed, previous, next and the slider jump to the exact ayah.
  - «قائمة السور» opens «السور» at the surah being recited: a search field «اسم السورة أو رقمها» (a name with or
    without hamza and tashkeel, or a number in either digits), and 114 rows with the number, the name and
    «مكية · ١١٠ آيات», «توقّفت عند الآية ٢٣» for a surah left midway, or «تُتلى الآن · الآية ١٠» with three
    moving bars on the one heard (still under reduced motion). Typing scrolls the matches back to the top, and
    with the keyboard open the last match can still be scrolled into view above it. Tap a row to play it, as on
    the dial; tapping the surah being heard only closes the list, without starting its ayah over. The list keeps
    up when the recitation moves on to the next surah while it is open. Under the title stands «بصوت محمود خليل
    الحصري», and the button at the end of each row downloads that surah in that voice without playing it: a wavy ring
    around ✕ with «جارٍ التنزيل ٦٢٪», then a filled ✓. Press several: one downloads at a time, the others say «في
    الانتظار», and ✕ stops one and goes on with the next. ✓ asks «حذف سورة الكهف بصوت … من جهازك؟». Without a network the
    rows asked for say «تعذّر التنزيل. حاول مرة أخرى.», and a downloaded surah still plays.
  - **The sheets wear the scene's colours.** The reciter, surah, timer, download and background sheets (and their
    panes on two-pane windows) are the surah's darkest colour lifted a little, with pearl text, rows of pearl glass,
    the surah's accent for what is chosen and on the play-coloured buttons, whatever the app's theme; they move
    into the next surah's colours with the recitation. Check the text on every background, the sky at noon
    included. «القارئ والسرعة» opened from the reader's recitation row keeps the app's theme.
  - On a short phone and in half of a split screen the dial gives way to the ayah. A phone on its side puts the ayah beside the
    controls, without the dial; the controls scroll when they do not fit.
  - **Folding phones and tablets (Android and iOS).** Open flat or half open like a book (iPhone Duo, Pixel Fold),
    or a tablet on its side: the ayah fills the left of the fold, and the right holds, from the top, «رجوع», the
    surah and «قائمة السور», the reciter card, the slider, larger previous, play and next buttons, «عشوائي»,
    «مؤقّت النوم», «التنزيلات» and «الخلفية», and the dial when the height allows; that column scrolls when it does not fit.
    Nothing touches the fold. The reciter, surah, timer, download and background choices open in the right half in
    place of the controls, not across the fold; ✕ or Back returns to the controls. Bent like a laptop
    on a table (iPhone Duo held sideways), or across any horizontal fold: the surah and the ayah above the fold,
    the controls below it, with the dial if it fits. Folding, unfolding or turning the phone keeps the recitation,
    the ayah and an open sheet.
  - «عشوائي» opens «الاستماع العشوائي», four choices in two columns: «سورة عشوائية» (the reciter stays), «قارئ
    عشوائي» (the surah stays), «الكل عشوائي» and «بالترتيب» (at first). A shuffle plays its draw at once: another surah
    from where it was left, another reciter from the same ayah. It draws again when a surah ends, never what was just
    heard; a drawn reciter recites the riwaya of the one before, so a listener to Hafs never gets «رواية ورش» by lot.
    With «قارئ عشوائي» the surah starts over in the new voice, and «الناس» no longer stops. Choosing the same
    shuffle again draws again. The button turns golden and reads the shuffle, which is kept for the next launches and
    carried by a backup. Next surah in the system's controls, the widgets and headphones draws too, and previous goes
    back to what was heard before, unless a surah or a reciter was chosen since. A drawn reciter is streamed unless
    their surah is downloaded, so «قارئ عشوائي» and «الكل عشوائي» need a connection. «بالترتيب» lets the voice go on and follows with the next surah; «استماع» and «استمع
    من هنا» in the mushaf go back to it by themselves. «نهاية السورة» of the sleep timer stops before a draw.
  - «مؤقّت النوم» stops after the surah or the first complete ayah boundary after 15, 30 or 60 minutes. While one
    runs the button turns golden and reads «مؤقّت · ٢٤ د» or «مؤقّت · نهاية السورة»; a screen reader hears
    «مؤقّت النوم، يتبقى ٢٤ دقيقة». Its sheet shows a ring with the minutes or ayahs left, and the choices in two
    columns: «ربع ساعة», «نصف ساعة», «ساعة», «نهاية السورة» with the ayahs left, and «بدون مؤقّت» across both.
    Choosing the running timer again starts its time over.
  - «التنزيلات» opens «التلاوات المحفوظة», and reads «تنزيل ٦٢٪» in gold while a download runs. The same search
    field as the reciter sheet, then the chosen reciter, those downloaded or downloading, and the rest, with the same tag for a special recording. A reciter
    not yet downloaded shows its size, «نحو ٧٣٦ ميغابايت» or «نحو ٢٫٣ غيغابايت». «اختيار سور»
    shows the surahs of that reciter in the same sheet, as «السور» does, without changing the voice being heard: there a
    press anywhere on a row downloads, stops or deletes it, and the arrow or Back returns to the list where it was, its
    search included. «تنزيل التلاوة كاملة» downloads all 6,236 ayahs of
    a reciter (114 surah files with their timings for a surah-file reciter), one surah after the other; a surah picked
    meanwhile comes next. The card then reads «جارٍ التنزيل ٦٢٪» of what was asked for, «٣ سور على جهازك» with «تنزيل
    الباقي», or «متاحة دون اتصال». Interrupt, resume,
    test offline, then confirm removal. The 100 recent clips are kept separately. Under the hint, «إدارة التنزيلات»
    opens the downloads screen (not from the reader's «القارئ والسرعة»).
  - **At rest.** Eight seconds after the last touch, while the voice is heard and no sheet is open, the header and the
    controls fade away with the ayah, which comes back alone in the middle of the screen, as large as the screen can
    hold, over a faint line «الكهف · الآية ١٤» at the bottom (beside or above a fold it fills its own side only). The
    ayahs that follow arrive at that size, and even 2:282 shows whole on a phone. The next touch anywhere brings the
    header, the controls and the ayah on its stage back, and does nothing else: tap
    where the hidden pause button is, and the recitation goes on. A finger held on the slider keeps them; a pause,
    a failure and the end of the recitation bring them back. They never leave with TalkBack, VoiceOver or switches in
    use, nor while the keyboard's focus is on one of them, and stay longer with Android's "Time to take action"
    setting. Turned while it rests, the ayah fits the new window at once.
  - **The background lives while the voice is heard**, slowly: the lights of «ألوان السورة» wander, thin clouds pass
    over «السماء» and its stars twinkle, a light moves behind the gold lines of «الزخرفة»; «الحبر» is always still.
    A pause stops it where it is, without a jump, and so does a sheet over the whole screen until it closes. With
    reduced motion, and in the thumbnails, it is a still picture.
  - «الخلفية» opens «خلفية الاستماع», which remembers «ألوان السورة» (the default), «السماء» (the colours of the
    hour, with thin clouds and no sun or landscape, stars after sunset), «الزخرفة» (a faint gold star pattern on deep
    green) or «الحبر» (almost black). A former «الشفق القطبي» or «الكثبان» opens as «ألوان السورة». Sky colours follow
    approximate prayer times for the time zone's reference city, without requesting device location. Labels stay
    readable on every background, the sky at noon included.
- **Listening in the mushaf (Android and iOS).** «استماع», the play button beside the bottom bar (the left rail in a wide window) recites from the first ayah of the page,
  and «استمع من هنا» in the ayah sheet from that ayah, on into the following surahs. The recited ayah is highlighted
  and the page turns with it. One row stays at the foot of the page while the bars hide: ✕ «إنهاء التلاوة», the ayah
  over its reciter with ⌃ (tap for «وضع الاستماع», the full player, which continues the same recitation), the speed
  «القارئ والسرعة» (tap to change either), «الآية السابقة», play or pause, and «الآية التالية». A narrow
  phone or large text drops the ⌃, then «الآية السابقة», so that the ayah's number always shows. Turn to another page: the voice goes on, the
  page stays, and «عُد إلى موضع التلاوة» returns. In the tafsir mode the ayah is highlighted but pages never turn
  by themselves. Starting the automatic scroll or a word's audio pauses the recitation, and memorization ends it.
  Without a network: «تعذّر تشغيل الصوت», and play tries again.
- **Player widgets (Android and iOS).** Three home-screen sizes of the recitation, white over the surah's colours: «غلاف
  التلاوة» (Android 2×2, iOS small: the cover fills it, «الآية ٤» and the reciter over its lower edge, and play or
  pause), «شريط التلاوة» (4×2, iOS medium: the rounded cover beside «الفلق · الآية ٤», the reciter, the surah's progress
  filling from the right, and previous surah, play or pause, next surah) and «مسرح التلاوة» (4×4, iOS large: the cover
  large, the surah's name, the reciter, the progress with «الآية ٤» and «من ٥» under it, and the three buttons). On iOS
  they are the three sizes of «مشغّل التلاوة». Behind the bar and the stage the cover is blurred into a glass of its
  colours (Android 12 and later; a plain card before). Before any recitation they read «استمع إلى القرآن الكريم» over
  the app's green (on Android from 12, over the wallpaper's colour), with headphones on a cookie. The progress is a wave
  that lies flat while paused, play is round (a cookie on the cover) and pause square. The iOS bar, as a low one on
  Android, keeps everything beside the cover. The buttons work with the app closed: play starts the voice in the
  background where the reader left off, previous and next skip whole surahs (dimmed and inert at «الفاتحة» and «الناس»,
  unless the listening is shuffled), and the widget follows each ayah. Tap anywhere else to open «وضع الاستماع». Check:
  close the app from the recent apps and press play; end the app while it plays (the widget may still show pause) and
  press it: nothing starts and the button turns to play; a failed stream reads «تعذّر التشغيل. اضغط للمحاولة مجددًا».
  iPhone signing needs the same App Group as the other widgets.
- **Android widgets, all but the players.** From Android 12 each kind has its look, for all its copies together: «السمة»
  of the app by default, another theme or the colours of the wallpaper, always light, always dark or as the phone is,
  and a panel up to 30% see-through, whose tiles and texts stay solid, the texts on it then in a stronger colour. Before
  Android 12 they are in the app's green. The digits are ١٢٣ or 123 on every Android, also in the players, but not in
  «الفواصل» and «آية اليوم», nor in the countdown and the clock of the city, which are in the launcher's digits. Change
  a look and take it back: nothing of it stays. With the app closed, night mode recolours each, and a new wallpaper
  those that wear it; one made dark stays dark by day, its bookmarks and ripples too. A long press on a placed one
  offers its settings from Android 12: they open over the home screen, and Back returns there. They lay themselves out
  for their size: resize each between two cells and four, one high to four, and turn a phone whose home screen turns:
  each then shows the layout for its lower height. Check light, dark, another wallpaper, and the largest text of the
  system: nothing is cut and nothing stays empty. One cell high or two wide, «مواقيت الصلاة» drops the city and its live
  clock, and a screen reader names the next prayer.
- **iOS home-screen widgets, all but the player.** The design of the Android ones in the look chosen for each in the
  app («تخصيص الأداة»: colour, light or dark, digits), by default the theme of the app, light or dark as the phone is
  (`WidgetDesign.swift`, `WidgetProgress.swift`; the app hands the looks over in the App Group, `WidgetLooks.swift`): tiles on a panel, the next prayer and today in a pill, icons on
  cookies, a wavy ring and the 33 beads of the tasbih. «مواقيت الصلاة» is the next prayer alone when small and has the
  five of the day under it when medium; after Isha the first of them is tomorrow's Fajr. Check light, dark, a tinted and
  a clear Home Screen (iOS 18 and 26: every tile is see-through, all words still show, what is done stands out from what
  remains, and the cover keeps its colours as a tile), and the largest text. The Lock Screen's widgets and the Live
  Activity keep the system's look; the widgets there have digits of their own, and the Live Activity those common to all.
  From iOS 17 a long press on a placed widget offers «تعديل الأداة» (in the language of the phone), for that copy alone:
  «اللون», «المظهر» and «الأرقام», only those it shows (the player and the Lock Screen have digits alone, the bookmarks,
  the ayah, the dhikr and the dua no digits), each «كما في التطبيق» until changed (`WidgetEdit.swift`). Place two copies,
  edit one, then change the look in the app: only the other follows. After an update from a version whose
  widgets could not be edited, those already placed must stay, show today and can be edited.
- **Reading widgets (Android and iOS).** Beside the prayer widgets and in their style. «وردي» and «ورد الحفظ» have the
  digits chosen for them, their sentences too («من 15 دقيقة»); «الفواصل» and «آية اليوم» keep Arabic-Indic digits.
  - «الفواصل»: the bookmark placed last (iOS small), or up to four, the newest first: one or two with a row each, three
    or four in two columns read from the right. On Android up to six, as many as the size holds: a row each while they
    fit, then two in a row. Each opens its own bookmark, on its ayah or
    on the tafsir it marks, wherever it is by then. Place, move, rename and remove one: the widget follows. None
    placed: «ضع فاصلًا على آية لتعود إليها من هنا».
  - «وردي»: a ring with what is read today, what is asked («من ١٥ دقيقة», «أتممت وردك») and a +; when it is wide, the days
    of the week from Saturday (a check when done, a ring as far as it went, a dash on a day of rest or pause). The + adds
    a page or five minutes with the app closed and stays after the wird is done; a tap elsewhere opens «وردي». Without
    a wird: «ابدأ وردك». It turns at the phone's midnight without the app, for 40 days. Android: 4×2 by default, 2×2 (the ring and the + alone when it is low) at
    the least; kill the app and press +; switch night mode and look that the partial rings of the week stay. iOS
    (`DailyWirdWidget.swift`, iOS 17): small and medium, and on the Lock Screen a gauge, a line with a bar and a line of
    text. Its + counts in the App Group, and the app takes the count in the next time it runs.
  - The reminder «حان وردك» of «وردي» offers «قرأت من مصحفي» (when a part of it is read from a mushaf) and «إيقاف مؤقت».
    Each answer works with the app closed and puts its reply in the same place without a sound: «سُجّل ورد اليوم» with
    «تراجع», «وردك متوقف ٣ أيام» with «أسبوع» and «تراجع»; «تراجع» takes the answer back and removes the notification. A
    tap opens «وردي». On Android it stays until the end of its day.
  - «ورد الحفظ» (until «وردي» came, «ورد اليوم»): the ring «٢/٥» with «التالي: الكهف، ص ٢٩٨», that the portion is
    done or the day free, or «افتح «حفظي» ليُحسب لك ورد كل يوم» before the first use. A tap opens «حفظي». It starts a
    new day at the phone's midnight without the app, for 40 days, each counted as if the days before it were missed.
  - «آية اليوم»: one of 60 ayahs (`DailyAyahs.kt`) in the mushaf's font, a new one at the phone's midnight. A tap opens
    its page with the ayah shown as a search hit. Check a long and a short ayah in both sizes, light and dark.
  - Before the app first ran they read «افتح آي وبيان لتحديث الأداة».
- **Android Auto وCarPlay.** The car lists three tabs: «السور» (first «متابعة الاستماع» with the surah, ayah
  and reciter where the reader stopped, then the 114 surahs, the playing one marked «تُتلى الآن · الآية ٤» and
  the others with their ayah count or where they were stopped), «القرّاء» (the current reciter first) and
  «المنزّلة» (reciters whose whole recitation is downloaded; CarPlay reads «لا توجد تلاوات منزّلة.» without any). A
  surah plays in the current voice, a reciter takes over the current surah, and the car's own screen shows the cover,
  the ayah, play or pause and previous and next surah. On Android Auto a spoken request («شغّل سورة يس», a reciter's
  name) plays the best match; one that names nothing reads «لم نجد سورة أو قارئًا بهذا الاسم.» and changes nothing.
  The same request said to the Assistant on the phone opens «وضع الاستماع» on the match. A voice that cannot start
  or go on says why in the car: no connection (CarPlay only), a recording that would not load, a speaker held by a
  call or another app, or one that would not play. CarPlay puts «إعادة المحاولة» and «إغلاق» under it. On CarPlay the
  surahs come in groups of the size the car allows. Android Auto works from any install: check it with the Desktop
  Head Unit on a phone, or on an Android Automotive emulator. CarPlay runs only in an app signed with the
  `com.apple.developer.carplay-audio` entitlement, which Apple granted to the app's team. Xcode 27's Simulator has no
  CarPlay, so check it in a car or on an iPhone connected by USB, with Siri on: Device Hub › Device › CarPlay
  Simulator.
- **Volume buttons (Android).** «الإعدادات» › «القراءة والصفحات» › «التحكم بأزرار الصوت» starts on. Volume up advances
  one page and volume down goes back one, including vertical reading and tafsir. In memorization they act as
  ＋ and − with the selected ayah or word step. Holding a button does not repeat. Disable the switch to restore
  normal volume control. The system retains the buttons outside the reader, while an ayah plays in the mushaf and
  during recitation.
  iOS keeps its system volume controls ([App Review Guidelines 2.5.9](https://developer.apple.com/app-store/review/guidelines/#software-requirements)).
- **Do Not Disturb while reading (Android 10 and later).** «الإعدادات» › «القراءة والصفحات» › «عدم الإزعاج أثناء القراءة»
  is off at first, kept on the device and out of the backup. Turning it on asks for the system's access: a dialog says
  what for, «فتح الإعدادات» opens Android's list of apps, and back in the app the switch is on. Without the access, or
  once it is taken back, the switch shows off; the choice is kept, so giving the access again turns it on. While the
  mushaf is on screen, in any mode but «وضع الاستماع», which is a screen of its own, the phone is in the mode
  «قراءة القرآن», which Android lists among its own: notifications wait in the shade without a sound or a banner;
  every call, alarms and the recitation are heard, and so is an app the reader lets override Do Not Disturb in Android's
  settings. It ends when another screen or app covers the mushaf and when the
  phone is locked, and it never ends a Do Not Disturb the reader turned on themselves. Turned off from the shade while
  reading, it stays off until the mushaf is opened again. The app's own reminders are silenced too, the adhan among
  them, except those with «التنبيه في الوضع الصامت». If the app crashes over the mushaf, the mode ends within half an
  hour or when the app starts again. Turning the setting off takes the mode out of Android's list. iOS and the web
  do not offer it: neither lets an app silence the phone.
- **Top bar.** On a phone held upright; wide windows have side rails, the tabletop pose a row in the toolbar. Laid
  out left to right on purpose (docs/rtl.md): «الإعدادات» and «البحث» on the left, «الفهرس» at
  the right edge, on the drawer's side, and the current mode beside it. The mode opens a menu: «المصحف»,
  «المصحف المجوّد», «المصحف النصي» (with «نص يمكن تغيير حجمه» under it), «وضع التفسير», «وضع الحفظ», «وضع
  الاستماع», the chosen one ticked and highlighted in the same colours as the mode
  button, and under them «وردي» and «حفظي». The tajweed mushaf is the book with a small palette, the key of its colours the palette
  alone. In tafsir mode only the icon appears next to the tafsir title, which still opens the book picker.
- **Tajweed (Android and iOS).** Choose «المصحف المجوّد» from the mode menu. The page stays in place,
  with coloured letters and the usual ayah numbers, word actions, bookmarks and horizontal or vertical turns.
  Tap the palette beside the mode to open «مفتاح ألوان التجويد». Its swatches match the page in light, dark and
  black. When a page's colours cannot load, a message with «إعادة المحاولة» and ✕ stands over the foot of that page, in
  its own half of two pages and between the rails. Its rows are one choice: «كل الأحكام», «كل المدود» or one of the eight rules. Choosing one closes the key,
  leaves that rule its colour and draws the other letters in the ink of the page, which keeps its colours until the
  new ones are ready. Each row but the first says how many words of the page, or of the two facing pages, have the
  rule («لا يوجد» for none). While one is chosen, a dot in its colour stands on the palette, in the bar and in the
  rail. On a phone on its side the madds and the other rules stand side by side, each scrolling alone. The mode and
  the choice survive relaunch, and the choice is in the backup. Choose «المصحف» for the plain page.
  First use of each page downloads its QCF 4 font, including neighbouring pages the pager prepares. A cached
  page works offline until the system clears the cache. The row «المصحف المجوّد» in the key downloads all the
  pages to keep, the same download as in «إدارة التنزيلات», which also deletes it. While loading or on failure the
  ordinary page remains readable. «إعادة المحاولة» retries a failed download, and the close button dismisses the
  message.
- **Memorization (Android and iOS).** Choose «وضع الحفظ» from the mode menu. Full screen: no reader top bar, no
  system bars. On a phone held upright the page is as wide as in reading (on a short one, such as 360 × 640, as wide
  as the height over the bar allows), below the status bar's height and above one slim bar, and never changes its size or place: not when the other controls show over it, nor when a take starts or
  ends. The surah's name and the page's number are the ones the page prints. Tap a blank word for a two-second
  peek, drawn in the tint colour; double-tap to mark or unmark it in the default colour. Marks are soft highlights
  behind the word, hidden or shown. Drag across words to peek until two seconds after lifting your finger.
  Words fade in one after the other in reading order and leave from the last word back, also when the mode
  starts and ends. A page turned to in the mode starts blank, without a fade. Hints fade in and out. Tap the ayah number to keep its words visible, tap again to hide them. Expiring
  hints leave words revealed by the reciter, buttons or a later gesture alone. The page
  stays fixed and the drawer gesture is off. Back also leaves the mode. Page turns start hidden; marks persist locally.
  Two switches in the settings, off at first, leave nothing on the page that tells how long an ayah is. «إخفاء الخطوط
  تحت الآيات» removes the faint line under each hidden word (marks and recitation notes stay). «إخفاء أرقام الآيات»
  hides an ayah's number with its frame, or its bookmark, star or note badge, until the whole ayah shows; while hidden
  it takes no touch, so a tap there peeks at the word under it or does nothing. With either, the highlight of a saved
  ayah waits for the ayah too.
  - **Slim bar** under the page, always there, from the right: «سمّع» with a microphone (a filled pill, dimmed while
    the page loads; above 1.5× text size only its icon, which a long press and a screen reader name); a tonal pill
    «＋ الآية التالية» («＋ الكلمة التالية» when stepping by word); a round «−» (spoken «إظهار الآية التالية», «أخفِ
    آخر آية» and the word forms); and «⋯» «بقية أزرار الحفظ», tinted while the controls it brings show. Holding ＋ or
    − shows or hides the whole page; the hold is named «أظهر الصفحة كاملة» / «أخفِ الصفحة كاملة» for screen readers.
    A screen reader finds «خيارات الكلمة المخفية التالية» among the actions of «＋ الآية التالية»: it opens the word
    card of the next hidden word. Labels shrink instead of wrapping. Just over half a second after the whole page
    shows, ＋ becomes «الصفحة التالية» (not on page 604); quick taps before that stay on the page. There is no
    automatic reveal.
  - **Controls over the page**, brought by «⋯» or a tap off the text (the names above the page, its number, a surah's
    title, the room around the page), and sent away by «⋯», ＋, − (held too), a hint, a stroke, an ayah's number or a take; a tap
    between two words does nothing. They show on entering the mode. At the top, on the bars colour, from the right: ✕
    «إنهاء وضع الحفظ» leaves the mode; «وضع الحفظ» in the middle of the bar (a screen reader adds the
    surah and the page); the eye «أظهر الصفحة كاملة», a toggle that is on (tinted, squarer, an open eye) while every word of the page shows: a tap shows the
    whole page, or covers it all when it is already whole, and the controls stay; then «الفهرس» opens the index
    drawer. Over the slim bar: «الأدوات», and «الصفحة ٣٠٠» between the arrows «الصفحة السابقة» and «الصفحة التالية»,
    which keep the controls.
  - **Tools sheet «أدوات الحفظ»** (from «الأدوات»): a «حفظي» card with a ring of today's portion
    («٢/٥») and what is next, that it is done, or what «حفظي» is for before the first use (a smaller ring than the
    panel's); it opens «حفظي». «تدرّب»: «راجع مواضع ضعفي» across the sheet (tinted, with a badge «١٠ للمراجعة» counting the
    weak ayahs) over three equal tiles, «استمع وردّد», «تسميع مقطع» and «اختبر حفظي», which opens «حفظي» at
    «اختبارات» (Back returns to the page). «راجع»: «الكلمات المعلَّمة» (with «١٢ كلمة»;
    a sheet of marked words in mushaf order, opening at full height when the list is long: the word, «سورة … ·
    الآية … · الصفحة …», a cross to remove), «المتشابهات ومعينات الحفظ», «النتائج المحفوظة». «خطوة الإظهار»
    with «آية» / «كلمة» (spoken «خطوة الإظهار: آية»), the same setting as «إظهار كلمة كلمة» in the settings. At
    the foot «وضع المعلّم» with its switch and a line on what it does («يستمع إليك وأنت تسمّع: …»), then «إعدادات الحفظ» (the section «الحفظ والورد» of the settings; Back returns to the page) and «إنهاء وضع الحفظ» in red;
    the content scrolls down to the window's bottom edge, and these end clear of the navigation bar.
  - **Word card**: hold a word for a card beside it (above, or below near the top): the word in the Hafs font,
    «الآية ٥٦ · الكلمة ٣», a close button, «علّمها للمراجعة» with «برتقالي», «أزرق», «أخضر», «رمادي» (the
    chosen one filled, outlined and with a squarer dot; tapping it again unmarks, which a screen reader names
    «إزالة العلامة»), «أظهر الآية», «المتشابهات» (the similar passages of that ayah), and a line «اختصار: المس
    الكلمة مرّتين لتعليمها باللون البرتقالي.» that becomes «علّمتها للمراجعة. تجدها في «الكلمات المعلَّمة».». The
    card keeps a margin from the window's edges and scrolls when taller than the window. The page is drawn
    without a node per word, so screen readers open the card of the next hidden word from ＋.
  - **Two panes and tabletop.** On an open folding phone or a tablet on its side, the page is in the right half and
    a panel in the left half, neither crossing the fold: the top row of controls, the «حفظي» card, «تدرّب» (the four
    cards), «خطوة الإظهار» with «آية» / «كلمة», and a bar with «سمّع», the page arrows and «الأدوات». Nothing
    here hides; a take's card replaces «خطوة الإظهار» and the bar. ＋ «التالية»
    over − «أخفِ» stand in a rail at the right edge beside the page (same spoken names and hold as in the slim bar)
    and slide away during a take. «الأدوات» then omits «حفظي», «تدرّب» and «خطوة الإظهار», and the mode's
    sheets open over the panel's half. Bent like a laptop (tabletop), the page is above the fold and the top row,
    ＋ and −, and the bar below it, none of which hides; a take's card replaces ＋, − and the bar. A phone on its side has a smaller panel in the left half (see «Sheets and tools
    on a phone on its side»). A phone held upright and the cover screen have the slim bar.
    Folding, unfolding or turning keeps the page, the revealed words, a take and the open sheet.
- **Practice tools (Android, iOS and web).** In «وضع الحفظ» open «الأدوات» (on the web: «أدوات الحفظ»).
  - «راجع مواضع ضعفي» offers one prompt per ayah. An ayah missed in a test of «حفظي» joins them, one mastered before
    too. Peek at the same hidden word twice, allowing it
    to disappear between taps. Also try a manual mark, a repeated ayah, a saved comparison and a
    suggestion accepted after recitation. Choose «أحتاج إلى مراجعته» to keep the ayah or «أتقنته»
    to retire it. Reopen after a restart. Coloured marks remain on the page.
  - «استمع وردّد» plays per-ayah clips from [EveryAyah](https://everyayah.com/data/) or the ayah's part of a
    surah file from [Wahy](https://web.wahy.net/mushaf) or [MP3Quran](https://www.mp3quran.net/), downloaded or streamed. Choose one of the 169 recitations, a surah, and an inclusive range. Try البقرة ١–٥ with two plays per ayah and two rounds.
    With a reciter of «رواية ورش», ayahs heard as one (البقرة ١ and ٢) play that same stretch at each one's turn.
    Check pauses for repetition, progressive hiding, pause and resume, network failure and retry.
    Dismissal stops playback. Finishing offers microphone recitation of the same passage.
  - «النتائج المحفوظة» lists the latest 50 reports saved explicitly on this device. End a microphone
    session and check duration, distinct ayahs, hints and notes. Try «إعادة المقطع»,
    «مراجعة الملاحظات» and «حفظ النتيجة». Confirming a suggestion adds it to practice. The places
    the tracker hesitated between are listed nowhere: they say nothing of the reader. «المتشابهات في تلاوتك»
    names a place left for its twin («انتقلت من البقرة ٥٨ إلى الأعراف ١٦١») or a missed word that tells two places
    apart, with «الضابط», and a tap opens the card. It is in the review of the take only, not in a saved result.
    Where one of the two is memorized it says «سنعيدها عليك حتى تثبت.»; dismissing the note takes that back.
    Reciting two similar ayahs whole, one after the other, should not show it: the tracker still names the wrong
    place in a few such takes, and misses some real moves. A saved result holds no audio.
- **«حفظي», the record of memorization (Android and iOS).** From the menu of the modes, «الأدوات» in «وضع الحفظ», the app
  icon's shortcut and the widget. A screen of its own: swipe back, turn the phone, and end the process in the middle of
  a step. Look at it in light, dark and black, with large text, sideways and on a tablet.
  - The first time: «أين أنت من الحفظ؟» (four paths), «ماذا تحفظ؟» (ajza', surahs or pages, each with a strength; not when
    starting anew) and «كم وقتك؟». Pages recited whole before there was a record are chosen already.
  - «اليوم»: the ring, the minutes left, the portion under its parts with a reason for each, «ابدأ الورد» or «تابع الورد»
    and «يوم خفيف». One suggestion at a time. Also a day of rest, a paused plan, a goal and the finished day.
  - The portion is recited on the mushaf: the page of each item with its words hidden, the count, the reason, four grades,
    «سمّع» and «أظهر الصفحة». A grade goes to the next item; «السابق: …» changes the last one, and the page must not change
    its size when it appears. A lesson shows first, until «حفظته» hides it. What was graded stays after ✕.
  - «تقدّمي»: the pages by strength, the map of the ajza' (a juz opens its pages, a page its strength, last recitation and
    actions) and «أكثر ما تتعثّر فيه». A strength has a shape or a sign besides its colour; the pages not recited for
    long are pale.
  - «اختبارات»: «فحص دقيقتين», a juz, «محاكاة رسمية», «مواضع ضعفي», «تدريب محدّد» (joins, similar passages: the pairs of the scholars' table by their excerpts, with «الضابط» after the answer, order) and the
    last results. The answer is recited first, then shown and graded. Leaving a test asks first.
  - A question of similar passages is between two memorized ayahs. Where they begin alike it gives the beginning: «أكملها
    كما في سورة …», or, where the surah has these words twice, the ayah before it and «أكملها كما في سورة … بعد هذه الآية»;
    then both places, «الضابط», «أصبت» or «خلطت بينهما». Where they differ from the start the reader chooses between the
    two, as they always did; the phones show the ayah before when the surah they name has both. Of an ayah repeated word for word the other place is asked for («أين الموضع الآخر؟»), or
    all of them where there are more.
  - «متشابهات محفوظي» in «اختبارات»: «تخلط بينها», the pairs mixed in a take or a test with the day each comes back (after
    1, 3, 7 and 14 days, then it is settled), and the surahs, each opening its ayahs with a mark on those mixed or
    settled. A tap opens the cards, or of a mixed pair the two alone, and back closes them. «اختبر نفسك» asks about what
    is due, or of a surah about what is mixed first. With nothing similar the page says so.
  - «اليوم» offers up to three due pairs a day under «إن أحببت»: «ثبّت ما تخلط فيه». It is no part of the ring. A light
    day, a day of rest and a paused plan leave it out, and so does a day back after some away until something is recited.
  - A lesson that resembles something memorized says «يشبه ما تحفظه» while it is read. A tap compares the two.
  - A finished take of a memorized page proposes its grade in the review, to agree with or change. A page that is not
    memorized is offered to be added.
  - «إعدادات الخطة»: the time fields, the goal, «ما أحفظه», the pause, hiding the counts, starting over, and the reminder of
    the portion: off by default, after a prayer or at a time, silent on days off and once the portion is done. A tap on
    it opens «حفظي».
- **«وردي», the daily portions (Android and iOS).** From the menu of the modes, the ring in the reader's bars (only once
  there is a wird; a phone on its side has it behind ⋯), the notification and the widget. Look at it in light, dark and
  black, with large text, sideways and on a tablet.
  - The first time: «ابدأ وردك» with «القراءة», «الختمة», «التفسير» and «الحفظ». One tap begins each with a usual amount,
    and «الحفظ» opens «حفظي».
  - «اليوم»: the ring of the first wird (the khatma, else the reading, else the tafsir), its week from Saturday, the other
    wirds with a + each, and «حفظي» with its own state. «تابع القراءة» opens the page the khatma goes on from, or the
    page the reader is on, and the tafsir mode for the tafsir. Also a done day, a day of rest, a pause and a finished
    khatma. During the first week the reminder is offered here while it is off.
  - «من مصحفي» and the + : pages or minutes, large steps, «أتممت الورد» for the rest of today, what was added by hand and
    its removal. The message after it offers «تراجع».
  - «إيقاف مؤقت»: today, three days, a week or until resumed. The days are not judged, and both reminders fall silent.
  - «تعديل الأوراد»: the wirds, those to add and the reminder. An amount is in minutes, in pages or open, the same every day
    or each day its own, with what it comes to in a week. The khatma ends on a day (a month, two, Ramadan or any number of
    days) or takes so many pages a day. A changed amount leaves the days before as they were.
  - «تقدّمي»: a week, a month or a year of one wird, with the period before and after; the commitment as a count of days
    until there are seven, then as a percentage; how much of what was asked was read; the time and the pages; the khatma
    with the day it would end. A tap on a day opens it, and adds to it by hand.
  - What counts: the mushaf (also tajweed and text) or the tafsir in plain sight, for some minutes after the last touch.
    Not the memorization, a recitation playing, the search, the index or a sheet over the page. A page is read after some
    seconds on it. «أتممت وردك اليوم، تقبّل الله» shows once, as the day's last portion is done.
- **Similar passages (Android, iOS and web).** In «وضع الحفظ», hold an ayah number, choose
  «المتشابهات ومعينات الحفظ» in «الأدوات», or «المتشابهات» on a held word. While reading, choose «المتشابهات» among the
  options of an ayah (only where the scholars' table has it), or touch a word underlined by «المتشابهات» of «العرض».
  An ayah opens on the cards of the table, those of the touched word first: the places with the words that differ
  tinted and underlined, «الضابط», and «التوجيه» folded with its reference. A card of more than four places has
  «عرض كل المواضع». Pairs found by the wording alone follow under «اقتراح آلي حسب تشابه الألفاظ», and the last line
  names the source (Wahy, مركز تفسير). Once something is memorized the cards with another memorized place come first,
  under «في محفوظك», and show the memorized places alone until «عرض كل المواضع (N)»; the other cards fold under «مواضع
  أخرى (N)». A touch on another place compares the two. «آيات الصفحة» lists the ayahs without revealing
  the page. Compare البقرة ٥٨ with الأعراف ١٦١. Both reordered phrases should be highlighted. «اختبر نفسك»
  masks differences, «أظهر الإجابة» reveals them. Identical texts (e.g. الرحمن ١٣ and ١٦) ask what comes
  next, stopping at the end of the surah. Page through alternatives with «السابق» and «التالي».
  «حفظ للمراجعة» saves the pair locally with an optional mnemonic. Reopen «للمراجعة» from any page. The
  answer and note start hidden. Edit the note, cancel a removal, then confirm removal. Short taps still
  reveal ayahs and a long press on a word still opens its colours. No microphone or additional pack is needed.
- **Recitation (Android and iOS).** In «وضع الحفظ», tap «سمّع». It follows the voice across the
  mushaf and starts at once. Only the first time does a dialog explain the download and privacy, until
  «بدء التسميع» is tapped. «الأدوات» › «تسميع مقطع» limits a take to a passage: the surah on a multi-surah
  page and the first and last ayahs. Starting requests microphone permission and prepares
  [Tilawa](https://github.com/yazinsai/tilawa) 2.5.1: the v3 Lite tracker and the v5 word verifier. The first
  download is about 36 MB. The SDK caches its models and reference locally. «مستوى التحقّق» in
  the settings says what is checked: «سهل» the words only, «عادي» also the letters, vowels and madd, «دقيق» everything.
  The chips below it («المخارج», «الحركات والشدّة», «المدّ», «التفخيم», «الغنّة», «القلقلة») choose one by one. Above
  «سهل» the take also runs Tilawa's Pronunciation Mode: notes such as «خطأ في الحركة», «ترك الشدّة»,
  «خلط بين القاف والكاف», «مقدار المدّ», «الغنّة», «القلقلة» and «التفخيم والترقيق» appear like the
  memorization notes, live and in the review. It processes audio on the device with telemetry disabled.
  Listening resets the page in free mode or just the chosen passage. Start reciting on a different page
  in free mode. The reader waits for a lock, opens the matching page and follows the reciter across page
  turns without restarting the microphone. Only the observed span appears, with the current word tinted.
  When Tilawa offers several possible ayahs and one of them is on this page, its word shows there meanwhile.
  Otherwise the card lists them under «مواضع متشابهة» until the voice distinguishes them. While the take runs, nothing is left with the page but one bar, as high as the slim bar it replaces: a tile of moving bars («الميكروفون يستمع»; the loading indicator while preparing; still with reduced motion), the live status («الإسراء · الآية ٦٧»), and «إلغاء» while preparing or «إنهاء» (spoken «إنهاء التسميع ومراجعته») once the voice is heard. A live note takes the place of the status for four seconds, with a warning icon, its name and location. Beside the panel of two panes and below the fold, where the page loses nothing, the take keeps its larger card, whose note has a row with a dashed outline. A dashed red underline marks a possible
  omission in a selected passage, a solid one a confirmed note. Corrections remove retracted notes.
  «إنهاء» drains final decisions and opens «مراجعة التسميع» with the words and their surah,
  ayah and word numbers, or a separate message if no position was recognized. Ambiguous locations are
  shown with their ayah texts, separately from mistakes. «تسميع جديد» starts another take.
  - **How it went.** The review (Android, iOS and web) starts with a coloured card: the number of notes in a cookie of
    nine lobes, over what was heard («الفاتحة ٢–٧»), its ayahs, the time and the words uncovered, with «حفظ النتيجة».
    Without a note it wears the accent and a check, «لم نرصد ملاحظات»; when the last note is dismissed, «لم تبقَ ملاحظات».
    A take that only mixed similar places counts those, and one that was not recognized says how to try again and
    has nothing to save. While the similar places are still looked up it only says «نراجع تلاوتك». Then come the player, the notes, «المتشابهات في تلاوتك» and «في حفظي», with «إعادة المقطع» and
    «تسميع جديد» always at the foot. Try it with large text, where the two stand one over the other.
    On the web a step of today's portion, whose passage is settled, has «إعادة المقطع» alone.
  - **The recording.** Under that card is a player of the take: play, pause, a position to drag whose heard part waves
    while it plays, and «حفظ التسجيل», which hands the `.m4a` file to the system's file picker (a download on the web, `.webm` where the
    browser cannot record mp4). The recording is a temporary file. Closing the review deletes it, and so does the next
    start of the app if it was closed first. While it is not saved, closing asks «هل تحذف التسجيل؟» first (pull the sheet
    down, go back, Escape twice in a row on the web); «رجوع إلى المراجعة» finds the review as it was. «إعادة المقطع» and
    «تسميع جديد» do not ask.
  - **The notes.** Each says what was heard and what was expected («سُمعت ك والمطلوب ق») with one line on how the sound
    is made, when Tilawa gives the sounds. A madd cut short says about how long it was and what its rule asks for
    («سُمع المدّ نحو ٣ حركات والمطلوب ٤ أو ٥ حركات»), then which madd it is («مدّ متصل: …»). «ليس خطأً» dismisses a note: it leaves the counts, the red line, the saved
    copy and the map, and «تراجع» brings it back.
  Closing the review clears the temporary warnings, leaving
  the reader’s saved marks intact. Leaving practice cancels the take, and so does sending the app to the background
  unless «متابعة الاستماع والشاشة مقفلة» is on. A cancelled
  initial download may still finish caching. Permission and loading errors offer another attempt.
  - **Teacher mode** («وضع المعلّم» in the tools sheet and the settings, off at first). The take stops at a word
    left out or recited wrong: a sound and a vibration, the word and what follows it covered again, and the bar
    shows «أعد من هنا» with the ayah and the word beside «تجاوز». The microphone stays open. Reciting the word
    right goes on by itself; «تجاوز», or ten words recited past it, leaves it and goes on. Every word it stopped at
    is in the review, also when it was put right. Test it by leaving out a word in the middle of an ayah. It is
    experimental: Tilawa does not notice every wrong word, nor one left out before the place is found.
  - **«الاهتزاز عند الخطأ»** (settings, under «وضع المعلّم», on at first; absent on a device that cannot vibrate, such as
    an iPad). A word left out, added or changed is felt once, with one short vibration, as its note appears; the notes
    on pronunciation are not. The note on a word left out comes about two words later, as in teacher mode: a dashed line and
    «ربما تجاوزت هذا الموضع», since it may still be taken back; Tilawa alone decides on it only ayahs later. On Android it also vibrates on a silent phone. Off, it
    also takes the vibration of the teacher mode, which keeps its tones.
  - **«متابعة الاستماع والشاشة مقفلة»** (settings, off at first, kept on the device and out of the backup). The take
    goes on behind the lock screen and in another app, and the page follows. It ends with «إنهاء», or after five
    minutes without recitation; the review waits in the app. Android shows the notification «الميكروفون يستمع» with
    «إنهاء» and asks for the permission to show it (Android 13 and later). Without the permission the take goes on all
    the same, shown only by the system's microphone indicator, and ends from the app. iOS shows its microphone
    indicator; a call that does not give the microphone back ends the take.
- **Bottom bar (Android and iOS).** A toolbar floating above the foot of the screen, rounded at both ends, with the
  page showing around it, and beside it at the left «استماع», a filled play button, squarer than round and as tall
  as the toolbar. The toolbar holds two buttons. At the right, the page and its first surah as a chip, «٣٨٥ · القصص
  ⌃⌄», which opens a card above the bar: «السورة السابقة» and «السورة التالية» by name on either side (empty at the
  ends of the mushaf) of the surah names over «الصفحة ٥٠ · الجزء ٣», and below them the slider «الانتقال إلى صفحة»,
  which fills from page 1 at its right end. While dragging, the names and numbers follow the thumb, and lifting the
  finger opens that page. At the left, ⋯ «الأدوات» opens «التمرير التلقائي», «تتبّع قراءتي» and «العرض» with their
  names, stacked above it and popping in from the bottom; in the tafsir mode only «العرض» is left, and its icon
  takes the place of ⋯. A tap anywhere else or Back closes the card or the menu, and a long press names an icon. A
  tap beside the toolbar reaches the page and toggles the bars. What runs over the page (the recitation, the
  automatic scroll, the voice follow) floats as its own rounded row above the toolbar. When the recitation starts,
  the play button shrinks out of the row and moves into the recitation's play button between «الآية السابقة» and
  «الآية التالية», and the toolbar takes its width; ✕ brings it back.
- **Display sheet (Android and iOS).** «العرض» under ⋯ in the bottom bar, in the left rail or under its ⋯: «حركة الصفحات» («أفقية» or «عمودية»), on a phone
  «صفحتان في الوضع الأفقي», the theme, the background of the theme in use («خلفية بيضاء» while light, «خلفية سوداء» while dark),
  «التفصيل الموضوعي», «المتشابهات» (once something is memorized, with «نطاق المتشابهات»: «في محفوظي» or «في القرآن كله») and
  «السمة», the nine frames in one line that scrolls sideways and opens on the chosen one:
  applied at once and shared with the settings, where «خلفية كريمية للمظهر الفاتح» stays. The tafsir mode and the text
  mushaf omit the two pages and the topic sections, which do not reach their lists, the tafsir mode the direction too,
  and both start with «حجم النص»: ＋ «تكبير النص» and − «تصغير النص» step the size the pinch sets (٨٠٪ to ٢٥٠٪, shown
  under the title), and the page behind the sheet follows at once.
- **Index drawer.** «الفهرس» in the top bar, or a swipe in from the right edge while the bars show and search is closed. It slides
  in from the right over a dark scrim, takes taps and scrolls as soon as it stands, and closes once a row is chosen.
  The status bar shows while it is open, over memorization too (not on iPhone Duo's cover screen, where the bar would
  lie over the tabs), and its tabs always start below the bar and the camera.
  On a wide or short window (an open folding phone, its cover screen, a phone on its side, a tablet) the five tabs
  are a rail at the right edge, icon over label, the selected one filled; under a horizontal fold the rail sits
  below it. On two panes the drawer fills the right half up to the fold, over a light scrim: the page stays readable
  beside it, and a tap on it closes the
  drawer. Its button and the «السور» tab share one list
  icon, bullets on the right. Five tabs with icons sit at its top, with room under them before each tab's switch:
  - «السور»: a switch between «السور» and «الأرباع». Juz headers («الجزء الأول») and rows, scrolled to the current
    page; the current surah has a filled badge. Each row and each juz header opens its page.
  - «الفواصل»: the bookmarks, four at first (a placed one opens its page; an empty one does nothing), then «آخر القراءات».
    A bookmark placed on a tafsir names the book under its place, in the tint, and opens that tafsir.
    «تحرير» shows delete buttons, an ⓘ per bookmark and «فاصل جديد…»; «تم» ends it.
  - «المفضلة» and «الملاحظات» list saved ayahs and tafsirs, newest first; a tafsir's row names its book in the
    tint and opens that tafsir. «التاريخ» filters by local day of the last
    change. «الصفحات» lists in mushaf order and filters by page. Tap the dropdown to pick a value or show all.
    «الملاحظات» also holds the notes on passages of the tafsirs, each with its book and the passage; such a row opens
    the tafsir at the passage, where the note is edited. When the tafsir no longer has the passage, the row says «تغيّر النص» and has
    a delete button. «التظليلات» lists them too. Tap any other row to read its page, the star to unstar, or the note icon to edit or confirm deletion.
    In the multi-line note field, a blank draft disables «حفظ». Cancelling deletion keeps the draft.
  - «التظليلات»: the tafsir highlights and notes (below), newest first, under the chips «الكل»، «فائدة»، «تدبّر»،
    «سؤال»، «مراجعة» (one at a time). Each row: its colour, reference, the passage on its tint, the book in the tint
    and the note under a rule. A row opens «تفسير الآية» on that book, scrolled to the passage, which flashes (a
    steady tint with reduced motion). A passage the book no longer reads the same shows «تغيّر النص», greyed, with a
    «حذف التظليل»; a book removed from the device shows «الكتاب غير محمّل», and one that could not be read
    «تعذّرت قراءة الكتاب». Nothing yet: «لا تظليلات بعد» and «معاني الألوان»; a colour with none: «لا تظليلات بهذا
    اللون.».
- **Bookmark dialog.** From the drawer's edit mode, or from the ayah sheet's «فاصل آخر…» › «فاصل جديد…». «فاصل جديد»
  and «تعديل الفاصل» show «اسم الفاصل» inside the field. A blank name previews the chosen colour's name.
  Pick one of six colours and save with «تم» or the keyboard, or dismiss with «إلغاء».
- **Search.** «البحث» turns the top bar into a back arrow and the field «ابحث أو أدخل رقم صفحة». Results are
  grouped: «الصفحات»، «السور»، «الأجزاء»، «الآيات»، «الأرباع», then for Arabic words «الموضوعات» and «في التفاسير».
  Swipe the horizontal filter row and choose a group to see only its matches, or «الكل» to restore the full list, which
  shows the first five ayahs, three topics and five places in the tafsirs, each with «عرض الكل».
  A new result set starts at the top with all groups visible, but «في التفاسير» stays chosen while the words are
  refined. The keyboard's search key still opens a typed page number directly; scrolling the results hides the
  keyboard. An ayah result highlights the ayah and hides the bars. Nothing found: «لا توجد نتائج».
  Back or a tap on the empty search backdrop («إغلاق البحث») closes it. On two panes (an open folding phone, a
  tablet or a phone on its side) the search fills the right half only; the page stays in sight on the left under a
  light scrim, and a tap there closes the search.
- **Search in the tafsirs** ([tafsir-search-plan.md](tafsir-search-plan.md)). «الموضوعات»: a row opens in place to its
  ayahs, 24 and «بقية الآيات»; an ayah opens its page. «في التفاسير»: an ayah, the book, the sentence with the words
  found in bold and «وفي تفسير آخر» when other books agree. A row opens «تفسير الآية» on that book, scrolled to the
  sentence, which flashes; Back returns to the results where they were, without the keyboard. «بحثنا أيضًا عن: …»
  names the words added, «ابحث بكلماتي فقط» leaves them out and «أضف الكلمات القريبة» brings them back.
  «هل تقصد: …؟» after a slip. With «في التفاسير» chosen, «كل الكتب» (several at once; «تحميل كتب أخرى…» opens the
  tafsir manager) and «كل السور» narrow the results; leaving the group clears them. Every book on the device is
  searched, a new one a moment after its download: «نجهّز كتابًا للبحث فيه…» until then. Nothing found: «لم نجد ما
  بحثت عنه في الكتب التي على جهازك», or «… في ما اخترته من الكتب والسور». Offline, all of it works. Try «علي بن أبي
  طالب», «الماء» and «حمل الأمانة» (not about a pregnancy) besides the queries of the web below.
- **Ayah sheet.** Tap or long-press an ayah's number medallion, or long-press a part of the ayah outside a word.
  The tap works in the reading, tajweed and text mushaf modes (not on the page beside the text or the tafsir, or while
  memorizing) and also lands on the free space around the medallion, about a finger wide, inside its line; a word next to it
  still takes its own tap. The title
  («البقرة: ٦٧») with «نسخ الآية» (the ayah in ﴿﴾ and its reference; «نُسخت الآية» below Android 13, where the
  system does not confirm a copy itself) and «مشاركة», a bookmark card (the last bookmark used, «فاصل آخر…»), three equal tiles in a row, «استمع» (not while
  memorizing), «المفضلة» and «ملاحظة» (tinted once the ayah has a star or a note; rows with their full names, «استمع من
  هنا», with large text), and «تفسير الآية» with the first lines of المختصر. The star and note actions save independently, with one editable note per ayah; the star is outlined
  until the ayah is a favorite, then filled. Placing a bookmark closes the sheet and tints the ayah.
- **Share page.** Ayah sheet › «مشاركة». A back arrow, a preview, «مشاركة كـ» (صورة | نص) and «الآيات» with
  «من» and «إلى» steppers held within the surah (hold − or ＋ to step on). «صورة» adds «المظهر» (فاتحة | داكنة) and
  «إظهار اسم التطبيق»; the image has the surah frame, the basmala when the range starts at ayah 1, the ayahs with
  their medallions and, unless hidden, the app's logo and name. «نص» adds «التشكيل» (four scripts, each shown on the
  first words of the ayah) and «التفسير» (a downloaded or bundled book, or «بلا تفسير»); its preview scrolls. At the
  bottom «حفظ» (image only; «حُفظت» for two seconds, in Pictures › «آي وبيان» on Android and in Photos on iOS, which
  asks for add-only access the first time) and «مشاركة آية واحدة»/«مشاركة ٣ آيات». Under either format, «الرابط»:
  «إرفاق الرابط» (on at first) sends the address of the ayahs under the text, or with the image as its caption after
  their reference; «فتح الرابط بالوضع الحالي», in any mode but reading and off each time, adds the mode; «نسخ الرابط»
  copies it alone. The choices are remembered; ranges too long for an image or a text show a warning instead.
- **Word study panel.** Long-press a word. A tall sheet with «الكلمة | الآية | الصفحة | علوم السورة», tabs for the
  sections that have content, and «السابق» and «التالي» at the foot. It always opens on «الكلمة»; the tabs picked last
  inside each segment are kept until the app closes. «الآية» › «التفسير» has every downloaded tafsir with a text for the
  ayah, on a row of names that scrolls sideways; it is absent without one, as «المختصر» has its own tab. Word audio («استماع إلى الكلمة») needs the network. In
  «الكلمة» and «الآية» the header names the ayah shown («النساء: ١٥٢»), with a bookmark button (the
  bookmark used last, in its colour: outlined, or filled on its swatch with a rounder-square shape once it marks the
  ayah; a tap places it there or takes it off, and the panel stays open) and «خيارات الآية», which turns the sheet
  into the ayah sheet's actions with a back arrow («العودة إلى دراسة الكلمة»; «مشاركة» goes one page further). The
  arrow, or the system back, returns to the panel as it was. The header follows the ayah the arrows move to; on «الصفحة» and «علوم السورة» it names
  the page or the surah, without the ayah's buttons.
- **Tafsir screen.** Ayah sheet › «تفسير الآية». Title «تفسير البقرة: ٦٧», the ayah, then a tab per book with its text,
  in the order of the tafsir manager's categories, and «+» («المزيد من التفاسير») to the tafsir manager. Beside each book's author: the star, the note (it opens the
  note dialog titled «المختصر في التفسير · البقرة: ٦٧»), the bookmark (a sheet of every bookmark; once placed it is
  filled in that bookmark's colour) and «نسخ النص» (the ayah, the book's name and its text, footnotes last). A note
  shows under them as «ملاحظتك» in the note colour; tap it to edit. These marks belong to the book on that ayah, apart
  from the ayah's own; a bookmark on a tafsir still tints its ayah on the page. Press and hold the text to select
  part of it. Opened from a tafsir's mark, the screen shows that book; if it was removed, a card says «… ليس على هذا
  الجهاز.» with «تحميل».
- **Text mushaf (Android and iOS).** Choose «المصحف النصي» in the mode menu. The tafsir mode's pager with the ayahs
  alone in the Hafs font, larger, each ending in its medallion, under «سورة …» and the basmala where a surah starts
  (al-Fatihah and at-Tawbah have the name alone). It answers to the presses of the mushaf page: a long press on a word
  opens its study, a tap on the ayah's number its sheet (a long press outside the words too), and a tap anywhere else
  hides or shows the bars. «حركة الصفحات» in «العرض» works here: «أفقية» turns a page of text at a time, «عمودية» is one
  column of the whole Quran, each page under a thin line with its number («الصفحة ٥١»); the page in the middle is the
  one in the toolbar, and coming back from a screen like the settings finds the same line. Automatic scroll and
  «تتبّع قراءتي» work here as in reading (see above), and a recitation from «استماع» highlights
  its ayah without turning pages, as in tafsir mode.
  Spread two fingers to make the text larger, pinch them to make it smaller: the text is drawn larger or smaller at
  once and wraps again at each step (a light tick on Android), the line under the fingers stays there, and the size
  is kept for the next launch. Two fingers never turn the page or scroll. A screen reader finds «تكبير النص» and
  «تصغير النص» among the actions of each ayah. On first entry a card «تلميح» with two moving fingertips settles
  under the top bar: «باعد بين إصبعيك لتكبير النص، وقرّبهما لتصغيره.» and ✕ «إغلاق التلميح». It leaves when closed
  or after the first pinch and never comes back. On an open folding phone or a tablet on its side, the mushaf page
  stays in the right half and the text in the left, as in tafsir mode.
- **Tafsir mode.** Choose «وضع التفسير» in the mode menu. The same pager, but each page is a scrolling list: each ayah
  followed by the chosen tafsirs, a surah's first one under «سورة …» and the basmala as in the text mushaf. Quran quotations in the cards are green in light mode and teal in dark and
  black modes. The bars stay. Nothing chosen: «لم تختر أي تفسير بعد.» and «اختيار التفاسير». On an open folding
  phone or a tablet held sideways (where reading shows facing pages), the mushaf page stays in the right half and
  its tafsir in the left half, neither crossing the fold. Turning either one turns the other. A long press on the
  page selects the ayah, and the tafsir scrolls to it and highlights it. With side rails, and in the tabletop pose,
  the list no longer leaves an empty band for a top bar. A pinch sizes the ayahs and the tafsirs together, as in the
  text mushaf but with a size of its own, and the mode shows the same tip once. Each card opens with the book's
  name, its bookmark and note once it has them, the star and «…» («خيارات المختصر في التفسير»): a sheet with the
  bookmarks, the star, the note and «نسخ النص». The card's text can be selected, and its note shows as on the tafsir
  screen.
- **Tafsir highlights and notes (Android and iOS).** In «وضع التفسير» and on «تفسير الآية», a tap on a passage of a
  tafsir (a segment, about a clause) selects it: a tint with an outline, and a toolbar floating at the bottom with
  «فائدة» (yellow), «تدبّر» (green), «سؤال» (blue), «مراجعة» (rose), «ملاحظة», «اقتباس» and «إغلاق». A tap on another
  passage of the same tafsir extends the selection, never across a highlight; a tap on a highlight selects all of
  it, and a tap inside the selection closes it. A colour saves at once (its swatch ticked) and the current one,
  tapped again, takes it off. A highlight is a rounded tint behind each of its lines, in each theme's colours (light,
  dark, black); one with a note ends in a small note circle («ملاحظتك على هذه الجملة») that opens it. «ملاحظة» opens a
  sheet with the passage on its tint, «ملاحظتك», «حذف» (then «حُذفت الملاحظة» with «تراجع»), «إلغاء» and «حفظ».
  «اقتباس» shows ««…» — المختصر في التفسير [الفاتحة: ١]» with «نسخ» and «مشاركة». «إغلاق», a page turn, another tab
  or a tap elsewhere in the list lets go. A drag scrolls, a swipe turns the page, two fingers size the text and a
  long press still selects text to copy; the tap that ends that text selection selects nothing. A screen reader
  finds «تحديد الجملة التالية للتظليل» and «مدّ التحديد إلى الجملة التالية» among each text's actions. Kept on the
  device with the other marks.
- **Tafsir picker.** The title button of tafsir mode. «التفاسير المختارة» (checkboxes, drag handles) and «تفاسير
  أخرى» under the names of their categories, and «تحميل المزيد من التفاسير» at the end. With more than eight
  tafsirs on the device, chosen or not, a search field stands above both lists. The Quran text alone is the text mushaf now, not a row here.
- **Tafsir manager.** «التفاسير الإضافية» lists 51 books under nine categories, each with a line on what it holds, the
  best known book first: «ميسّرة ومعاصرة»، «أمهات التفاسير»، «مركّزة العبارة»، «التفسير بالمأثور»، «جامعة»، «موسّعة»، «لغة
  وبلاغة»، «غريب وإعراب»، «نزول وقراءات». The chips under the search field show one category alone. The search ranks
  the books by name, author, category, topic and century, without regard to hamzas, vowel marks or «ال», and forgives
  a slip: «ابن الجوزي», «مفاتيح الغيب», «بلاغه», «القرن الثامن», «ابن كثيير». While it runs the chips leave and each result names
  its category; no match says so and suggests what to try. Only «المختصر في التفسير» ships with the phone app. Tap ＋ to
  download one from Wahy or, for the last 17, from الموسوعة القرآنية (Quranpedia). «البحر المحيط» downloads far more
  than it keeps, so its row says both: «٣٣ ميغابايت، ويستهلك تنزيله ١٨٠ ميغابايت». The circle shows
  progress and a second book waits its turn. The installed book appears in the picker and the library and
  remains readable offline after relaunch. A connection error offers another attempt. Deletion asks for
  confirmation and restores the download action. Development builds may supply some books locally. A card
  «إدارة التنزيلات» at the top, under «الكل» only, opens the downloads screen on «التفاسير».
- **Downloads.** «الإعدادات» › «إدارة التنزيلات», or the links in «التلاوات المحفوظة» and the tafsir
  manager. «المساحة المستخدمة» shows the total the reciters, the downloaded tafsirs and the tajweed mushaf take, a bar
  split between them (recitations in the accent, tafsirs in the tertiary colour, the mushaf in the colour of secondary text) and each
  one's size under its name («لا شيء» when empty); before any download it reads «لا شيء منزّل بعد…». Under it the row «المصحف المجوّد»: its 604 page
  fonts (159 MB) with download, «جارٍ التنزيل ٤٪» with a wavy bar and ✕, resume and delete when stopped midway, and
  delete once «متاح دون اتصال»; the download goes on when the screen closes. When the
  server gives other fonts than the app knows, the row says that some pages were left out and keeps the download
  button. Then the tabs «التلاوات» and «التفاسير», a
  search («ابحث عن قارئ», «ابحث عن تفسير أو مؤلف»), then «على الجهاز» with «حذف الكل» and «متاحة للتنزيل», where the tafsirs stand under their categories; their search is the manager's. A special recording has its tag after the name («مجوّد»). A reciter
  on the device shows its size on disk and «متاحة دون اتصال», or «٤١ ميغابايت، ٣ سور على جهازك» with a
  download of the rest and delete; one downloading shows «جارٍ التنزيل ٤٪», a wavy bar and ✕. A tafsir shows its size, «في الانتظار» with a
  loading shape when queued, a circle while it downloads, and «تالف» with download and delete. Each deletion and
  «حذف الكل» asks first; «حذف الكل» says how much it frees. Sideways or on a wide window the card, tabs and search
  take the right pane (it scrolls) and the list the left one; upright, one list at most 640 dp wide.
- **Settings.** «الإعدادات» in the top bar opens a short directory: the search field, then nine sections as large rows
  with an icon and a line on what each holds, in groups, the account first (a build that names no server for accounts
  has eight and no trace of it). A section opens as a page of its own; Back returns to
  the directory where it was. «المظهر والألوان»: «المظهر» (inline, applied immediately: «حسب النظام»، «فاتح»، «داكن»), the
  switches «خلفية بيضاء للمظهر الفاتح» and «خلفية سوداء للمظهر الداكن», and «السمة», nine tiles side by side (three across on a phone, four on a tablet, two with a large text size) that each
  show the end of a surah frame over a short name («الخضراء»), green (at first), brown, blue, blue with gold, purple,
  pink, red, black with gold or turquoise, the chosen one framed and ticked (screen readers hear «السمة الخضراء», «السمة الأصلية», «السمة الزرقاء», «السمة الزرقاء الذهبية», «السمة البنفسجية», «السمة الزهرية», «السمة
  الحمراء», «السمة السوداء الذهبية» and «السمة الفيروزية»). «السمة الزرقاء الذهبية» is lapis on the cream page by day, and by night gold on navy, with the selected ayah in
  lapis. «السمة السوداء الذهبية» is bronze on the cream page by day, and by night gold on charcoal, with the selected ayah in
  a warm grey. Under the blue, purple, pink, red and turquoise ones, whose light page is not cream, stands «خلفية كريمية للمظهر الفاتح»; it and the white background turn each other off. Last, «أيقونة التطبيق»: nine tiles like those of «السمة», each the app's icon on
  another colour («الخضراء» at first, «البنية», «الزرقاء» …), whatever the theme. On iOS the system says at once that the icon
  changed. On Android it changes on the home screen a second or two after the reader leaves the app, in its place, and the next
  tap opens the app on the page it was on; not while a take of «سمّع» listens in the background, for a screen the app
  itself opened (a share, the phone's settings) or behind the phone's lock, but the next time they leave. Check there that the icon's shortcuts, a pinned one, a widget and a
  playing recitation's notification still open the app, and that an update from the version before keeps the icon in its place.
  A debug build shows orange for «الخضراء», and themed icons hide the colour. «القراءة والصفحات»: «التمرير العمودي», on a phone (upright too, never on a tablet)
  «صفحتان في الوضع الأفقي», on Android «التحكم بأزرار الصوت», «إبقاء الشاشة مضاءة», on Android 10 and later «عدم الإزعاج أثناء القراءة» (off at first), «التفصيل الموضوعي» and «المتشابهات», and «حجم النص» with
  ＋ and − for the text mushaf and for the tafsir, the same sizes as in «العرض». «الحفظ والورد»: «خطتي» first, with «وردي» and
  «خطة الحفظ», each over what it asks now («القراءة: ١٥ دقيقة في اليوم», «٣٠ دقيقة في اليوم، ٥ أيام في الأسبوع»); they open the
  settings of the wirds and of the plan, or, with «ابدأ وردًا يوميًا» and «ابدأ خطة حفظ», the first question where nothing was
  begun. Under «إخفاء الكلمات», «اللون
  الأساسي للعلامات» (four swatches), «إظهار كلمة كلمة», «إخفاء الخطوط تحت الآيات» and «إخفاء أرقام الآيات»; under «التسميع»,
  «وضع المعلّم» (off at first), «الاهتزاز عند الخطأ» (on), «متابعة الاستماع والشاشة مقفلة» (off) and «مستوى التحقّق» with its chips («سهل» at
  first). «الإشعارات والأذان», «أدوات الشاشة الرئيسية» and «إدارة التنزيلات» open their screens; «النسخ الاحتياطي والنقل» is below. «المساعدة وعن التطبيق»:
  «جولة في التطبيق», «شارك التطبيق», «قيّم التطبيق», «ملاحظات واقتراحات», and at the end the app icon «آي» beside the name and
  version, with a short Arabic description of the app.
  «شارك التطبيق» opens the system share sheet (a popover in the middle of an iPad) with a line about the app and one link, `/app` of the site. «قيّم التطبيق» («اكتب رأيك
  في المتجر، فيعين غيرك على إيجاد التطبيق.») opens the app in Google Play (the Play Store app, or its web page on a
  device without it) or on the review form of the App Store, and the app stops asking on its own after that. On its
  own, the store's review prompt (Play In-App Review, the App Store's rating sheet) may show, never in the middle of the
  reading: over the page only a moment after «أتممت وردك اليوم، تقبّل الله», and otherwise, once the reader has read two
  quiet minutes or finished the day's wird or memorization, at the next rest of two seconds: «أتممت ورد اليوم», the open
  index, «الإعدادات», «وردي» or «حفظي». Never while a recitation plays, the page scrolls by itself or the reader reads
  aloud. Only once the reader has opened the app on three different days over at least five, at most once in 60 days. The
  system may still show nothing (Apple: three times a year; Play: only for an app installed from Play). «ملاحظات واقتراحات» («أرسل
  فكرة أو أبلغ عن مشكلة بالبريد الإلكتروني.») opens the mail app the reader chose (on Android, a chooser when there are several; the default one on
  iOS) with a message to haitham.b.assoli@gmail.com: «ملاحظات واقتراحات حول آي وبيان», «السلام عليكم،», room to
  write, then under a line the app's version, the system and the device's model. Without a mail app (the iOS
  simulator) a dialog «تعذّر فتح البريد» shows the address, selectable, with «نسخ العنوان» and «إغلاق». A row's chevron or switch stays centred on it when its summary wraps. Every dropdown
  (adhan sound, reading mode) and every list in a sheet (location, calculation method) marks the chosen item the
  same way: the accent's light container and a check.
- **«الحساب والمزامنة» (Android and iOS).** The first section of «الإعدادات», where the build names a server ([sync.md](sync.md)):
  every build does. Signed out: a card with the two buttons (Google first on Android, Apple first on iOS), «الحساب
  اختياري، والتطبيق يعمل كاملًا من دونه.», what is synced, and «سياسة الخصوصية». Google on Android and Apple on iOS ask in
  the system's own sheet; the other two, and a device without the sheet's account, in a browser tab that returns to the app. Then
  «نجمع بياناتك» with a wavy bar, «اكتملت المزامنة الأولى» with «العودة إلى المصحف», and from then on «بياناتك متزامنة» with
  the time and «المزامنة الآن». A bookmark, star, note or highlight reaches the account seconds after it is made; what is
  read and memorized when the reader leaves the app, or within ten minutes. The app asks for news when it opens. Relaunch it: the
  reader is still signed in. In flight mode everything works and the card says «لا اتصال بالإنترنت»; what was written goes within
  a minute of the connection coming back. «طرق الدخول» links the second provider with «ربط». «تسجيل الخروج» asks whether
  the data stays on the device; it is erased only once all of it is in the account. «حذف الحساب» deletes the account and
  its data on the server and leaves the device's. Signing in where another account's data is asks what to do first.
- **«النسخ الاحتياطي والنقل» (Android and iOS).** A section of «الإعدادات», with the devices icon. «تصدير بياناتي» warns that the file holds the reader's notes, then opens the share sheet
  (a popover in the middle of an iPad) with `aywabayan-backup-YYYY-MM-DD.json`. «استيراد نسخة احتياطية» opens the
  system's file picker; a file from Android, iOS or the web shows «من أندرويد، …» or the like, the day it was
  made and its counts of bookmarks, stars, notes and highlights before «استيراد» replaces the data. Another file
  says «هذا الملف ليس نسخة احتياطية من آي وبيان.», a cut one «الملف تالف أو ناقص…», one from a newer app asks to
  update. After an import the books and reciters the old device had downloaded and this one has not are listed,
  with «إدارة التنزيلات»; «تم» or that button opens a fresh reader. «التراجع عن الاستيراد» then shows under the
  two rows and puts the data back once. The web's former paper theme in an older file arrives as «فاتح».
- **Search in the settings.** «ابحث في الإعدادات» over the directory finds a section, a setting or a choice inside one,
  as you type: the title first, then the way to it («الإشعارات والأذان › الصلاة») and the choice the words named («· الغنّة»).
  Marks, hamzas and «ال» do not matter, nor the order of the words or the start of a question («كيف أغيّر…»); other
  names work too («دارك», «ويدجت», «باك أب»), and so do the names of places outside the settings («حفظي», «اختبار», «ختمة», «القارئ»,
  «التفاسير»), which open there, and one slip in a word of four letters or more («التمرر») when nothing else
  matches. A result opens its place, scrolls to the row and lights it for a moment; it never changes a setting. The
  rows this device does not have (the volume buttons on iOS, «التراجع عن الاستيراد» without an import) are not found.
  Back returns to the results, then empties the search, then leaves. Nothing found: «لم نجد إعدادًا بهذا الاسم».
- **Settings on a wide window (Android and iOS).** Where the window has a spine (an open folding phone, a tablet
  or a large phone held sideways), «الإعدادات» is a list and its detail. The right pane holds the title, the back
  button, the search and the sections or the results; the chosen section is filled with the accent and its rows show in
  the left pane under its name («المظهر والألوان» at first). «الإشعارات والأذان», «أدوات الشاشة الرئيسية» and «إدارة التنزيلات» keep a
  chevron and open their screens. Neither pane crosses the fold, and the chosen section and the query survive rotating, folding and
  unfolding. Without a spine (a phone held upright, the cover screen, a tablet held upright) the directory and the
  sections are pages, at most 640 dp wide and centred.
- **Notifications and adhan.** Go to «الإعدادات» › «الإشعارات والأذان». Everything the app can notify of is on one page, each
  with how it stands: under «التنبيهات», «الصلاة» («الفجر، العشاء», «الصلوات الخمس» or «متوقفة») and «الأذكار» («الصباح، المساء») open
  pages of their own, and «تذكير بوردي» and «تذكير بورد الحفظ» are a switch and its time, the same as beside their plans; without a
  wird or a plan the row leads to where it begins. Under «المواقيت», «الموقع» and «حساب المواقيت»; then «الأذونات». The times of the day
  are on the widgets, whose pictures are in «أدوات الشاشة الرئيسية».
  The default place is Amman. Times are estimates in the place’s time zone; compare them with local timetables. Every
  setting below survives relaunch.
  - «الصلاة» selects all or individual prayers. Before and Iqama reminders follow those prayers.
    «تذكير بالإقامة» alerts at each prayer’s own iqama time.
  - «المواقيت»: «الموقع» on the page itself, the rest in «حساب المواقيت»:
    - «الموقع» opens a sheet: «موقع الجهاز» on top, then a search field and the cities (about 470, the chosen one
      first). Search folds hamza, taa marbuta and alif maqsura, and matches the English name and the country
      («london», «mecca», «الاردن»). Tapping a city saves it and closes the sheet, and cancels a device location
      still on its way. «موقع الجهاز» asks for the approximate
      location only (Android: coarse location; iOS: when in use, reduced accuracy), shows «جارٍ تحديد الموقع…»
      and then the nearest city within 30 km, or «موقعي». The country, and with it «تلقائي», comes from the nearest
      city in the phone's own time zone, so a border town keeps its country. Beyond the polar circles a day
      without sunrise or sunset takes the times of latitude 65° on the same meridian. It refreshes itself when the app opens and the fix is
      more than six hours old, and has a refresh button. Check refusal (the row says why; tapping it again opens
      the system settings after a permanent refusal) and location services off («خدمة الموقع متوقفة…»).
    - «طريقة الحساب» opens a sheet with the place’s five times on top, which follow the method being tried.
      «تلقائي» (the default) picks the method of the place’s country and says which («حسب الموقع: …»). Below it,
      19 methods with their region, and «مخصص», which unfolds steppers for the Fajr and Isha angles (10°–20°,
      half a degree each). Closing the sheet saves. Each sheet saves only what it edits.
    - «العصر حسب المذهب الحنفي» switches the Asr rule.
    - «ضبط المواقيت» opens a sheet with − and ＋ for each prayer (±30 minutes), the adjusted time under each name
      and «إعادة تعيين». The row then lists the changes, «الفجر +٣، المغرب −١».
    - «أوقات الإقامة» opens the same kind of sheet for the minutes from adhan to iqama (0–60, by default 20, 15, 15,
      5, 15), which «تذكير بالإقامة» goes by.
    - «العرض»: «صلاة الجمعة» (on by default: Dhuhr is named «الجمعة» on Fridays, in the widgets and in alerts).
  - «الأذكار» independently enables morning, evening, after all five prayers, bedtime, Friday
    and 1–32 daytime alerts for the selected adhkar. All notifications start off.
  - «تجربة الإشعار» requests notification access when needed and sends a local preview. Check refusal,
    returning from system settings, sound selection and silence. The system controls volume and Do Not Disturb.
    Android uses a single next alarm, which may be delayed without exact access. iOS schedules up to 60 requests
    within 40 days. Background refresh is best effort. Reopen the app regularly, especially with frequent alerts.
  - «صوت الأذان» defaults to «حسب الصلاة» (a short spoken clip for each prayer). It also offers three short
    adhans, seven tones, the device sound and silence. «صوت التذكير» offers «حسب الذكر» (the default: a short
    spoken clip per dhikr, which alternates between several takes for the salawat, tasbih and istighfar) and
    the same adhans, tones, device sound and silence.
  - Two switches below the sound pickers, both off by default and independent, decide what a silenced phone does.
    «صوت الأذان» covers the adhan and its before and Iqama reminders. «صوت التذكير» covers the adhkar.
    «تجربة الإشعار» plays as the real alert would. «صامت» stays silent either way.
    - **Android:** «التنبيه في الوضع الصامت» moves the reminders to silent channels, named
      «… (في الوضع الصامت أيضًا)» in system settings, and the app plays their clip itself at alarm volume, from a
      short foreground service. Samsung's One UI mutes a channel's own alarm sound in silent and vibrate mode,
      and Android 17 mutes an app in the background without a foreground service. Starting that service from
      the background needs «السماح بالمنبّهات الدقيقة»; without it the reminder arrives late and, on Android 17,
      mute. Do Not Disturb may still block them. With the switch off, the silent ringer mutes them.
    - **iOS, prayer:** «الأذان في الوضع الصامت» makes the adhan alone a system alarm, which repeats until it is
      stopped, and asks for alarm access. After a refusal the switch stays off, says why and opens the settings.
      Below iOS 26 it is disabled with the reason. An adhan without an alarm arrives as an ordinary notification.
    - **iOS, adhkar:** «إظهار الأذكار أثناء التركيز» only lets them through Focus. They stay mute in silent mode.
  - «الأذونات», at the foot of the page, shows notification access even with all alerts off. Check that the status updates
    on return from system settings. Android shows battery optimization, background restrictions and exact alarm
    access. iOS shows Background App Refresh. Calendar access should neither appear nor be requested; location is
    asked for only from «موقع الجهاز». While alerts are on and the system keeps them from sounding, one row at the top says so.
- **Home-screen widgets.** Go to «الإعدادات» › «أدوات الشاشة الرئيسية». The chips under the title, «الكل», «القراءة والحفظ»,
  «الصلاة والأذكار» and «الاستماع», narrow the pictures to one kind and return to the top; they stay in place while the pictures scroll.
  - **«تخصيص الأداة».** Tap a picture, or the button beside «إضافة», to open a sheet with the widget over a wallpaper
    and its choices under it: «اللون» (the theme of the app, the wallpaper from Android 12 on, or one of the nine
    themes), «المظهر» (تلقائي, as the phone is, or always light or dark), «الأرقام» (١٢٣ or 123) and, on Android,
    «الشفافية» up to ٣٠٪, over a wallpaper that is light at one end and dark at the other. Only what a widget has is
    there: the players keep their surah's colours and the quotes have no numbers; before Android 12, where only the
    digits can be chosen, a widget without them has no button. A choice is saved, and seen in the picture and on the
    home screen, at once; «تطبيق على كل الأدوات» gives it to every widget and says so in its place. The look belongs to
    the kind of widget, not to one copy of it, and is not in the backup file of the app. On a phone on its side the
    picture stands beside the choices.
  - «خيارات الأدوات», under the pictures: «شكل الأرقام» selects ١٢٣ (default) or 123 for all the widgets, over what each
    had, and for the prayer times (neither is selected while a widget differs): the pictures follow it at once. Check
    the timetable and tasbih after relaunch. The reader, index and bookmarks keep Arabic-Indic digits.
  - The page shows a picture of every widget as it looks on the home screen, in the theme of the app until the reader
    chooses another colour, and light or dark as the phone is: the chosen place's
    timetable, the next prayer (on iOS its Lock Screen shapes), a working tasbih, today's dhikr and today's dua, without
    requiring notification access or a home-screen installation. The button beside the title opens the location sheet.
    Change the place and toggle live updates to check the Android clock or iOS countdown. The clocks stop ticking out of
    view. Press ＋ in either place. The app and home-screen counter share progress and advance to a new round on
    the tap after 33. On iOS, return to the app to see taps made in the widget.
  - **iOS, Lock Screen and Dynamic Island:** «شاشة القفل والجزيرة التفاعلية», under the options (with «الكل» and «الصلاة والأذكار»), starts Live Activities.
    «العدّ التنازلي للصلاة القادمة» (off by default, iOS 26) schedules a card with an alert half an hour before each
    of the next five prayers, or fewer if iOS takes fewer. At the prayer time the card offers «تسبيح بعد الصلاة» and
    «تمّ» instead of the countdown. «تسبيح بعد الصلاة» (iOS 17) starts the counter at once: ＋ counts 33 of each
    phrase, then the phrase that completes the hundred. «إنهاء» ends it. The buttons work with the app closed. iOS
    takes new cards only while the app is open or a button is pressed, so open the app daily. A card swiped away
    stays away. The section is absent on Android and below iOS 17, and links to the system settings while Live
    Activities are off.
  - «التحديث المباشر», in the options, toggles the launcher's city clock on Android (off by default) or WidgetKit's
    countdown on iOS (on by default). The next prayer and schedule remain visible either way.
  - «الصلاة القادمة» is the next prayer alone, with its time. On the iOS Lock Screen: a circle whose ring fills until
    the prayer, a rectangle with a countdown, and the line over the clock with neither; «التحديث المباشر» off
    takes the ring and the countdown away. On Android, always with a countdown: on the home screen and on the lock
    screen of phones that take widgets there. «مواقيت الصلاة» on Android shows the next prayer over the five of the day,
    the five alone when it is one cell high, and a list of them when it is two wide or three high.
  - «أدوات القراءة والحفظ»: pictures of the four reading widgets with the reader's own bookmarks, wird, plan
    and the ayah of the day, or an example of what the reader has not begun, and «أدوات الاستماع»: the three players in
    the middle of an example (Al-Kahf), which plays nothing.
  - The page adds the widgets from the app. With each picture, those of «أدوات الاستماع»
    («غلاف التلاوة»، «شريط التلاوة»، «مسرح التلاوة») too: on Android with a launcher that pins widgets, «إضافة»
    (spoken «إضافة «…» إلى الشاشة الرئيسية») opens the launcher's own dialog, which shows the widget with today's times, quotes and count
    (the player widgets show their layout); once it is placed, «أُضيفت الأداة إلى الشاشة الرئيسية». Cancelling says
    nothing. Android 15 and later also show today's reminder widgets in the launcher's widget picker, renewed at the
    app's first start of a day or after a change of city or digits (the system allows about two an hour, so some wait
    for a later start). Elsewhere (iOS, which has no API that places a widget, and launchers that cannot pin) the
    button reads «طريقة الإضافة» and opens the steps for that widget, with its name in the picker and, on iOS, its
    size and the way into the gallery («تعديل» › «إضافة أداة» from iOS 18, the ＋ before); a launcher that refuses the
    dialog opens the same steps. iOS 16 offers only the widgets without buttons. Verify the next prayer, daily dhikr,
    daily dua, and that ＋ counts in rounds of 33 without opening the app. Interactive tasbih requires iOS 17 or later.
    WidgetKit uses a 40-day snapshot. Open the app to refresh it. For iPhone signing, enable the same App Group
    (`group.$(BUNDLE_ID)`) for the app and Widgets extension. See [audio credits](reminder-audio.md).

### Themes

Four backgrounds: **light** (cream, or a hint of the colour of «السمة», which «خلفية كريمية للمظهر الفاتح» makes cream too), **white** (light with «خلفية بيضاء للمظهر الفاتح» on), **dark**, and **black**
(dark with «خلفية سوداء للمظهر الداكن» on). White, cream and black colour the whole app: the page, the bars, the index, the
settings, the sheets, the menus and the dialogs; not the picture of a shared ayah, nor listening mode. Not everything
turns white or black, or nothing would have an edge. On white the settings and the sheets are a light grey under white
cards; on black they are black, with cards, menus and dialogs a step lighter each. A bar in the page's own
colour, a menu and a dialog have a thin line around them. Check that every card, menu and dialog can be told from what is behind it. With «حسب
النظام» the app follows the system (`adb shell cmd uimode night yes`, `xcrun simctl ui <UDID> appearance dark`);
«فاتح» and «داكن» ignore it. They can only be set in the app. The theme is stored with the app's data, so write
down the settings you found and set them back when you are done.

«السمة» is a second choice beside them, on the web too. **Green** (the default, with pink flowers) and **brown** (as the
pack has them, grey by night) change the mushaf's frames, and what is written beside them, alone: the app keeps its
cream and green, by night its charcoal and teal. **Blue**, **purple**, **pink** (pale flowers of the same colour) and
**red** (gold flowers, ivory fields) colour the whole app: the page, the bars, the sheets, the buttons, the selected ayah
and the shared picture, each by day and by night. So does **blue with gold** (a lapis ground, gold flowers, ivory fields),
whose accent changes with the time: lapis by day, on the cream page of green and brown, and gold by night, on navy. Its
selected and recited ayah are lapis at both, to be told from a favorite and from the ayah of a yellow bookmark. So do **black with gold** (a black ground, gold flowers, ivory fields), whose accent is bronze by day, on
the cream page, and gold by night, on charcoal, and whose selected and recited ayah are grey for the same reason (on the web, where both can show at once, the recited one is paler),
and **turquoise** (coral flowers). Not the bookmarks, the highlights or the tajweed rules, whose colours
carry a meaning, nor listening mode, which wears its surah's colours, nor the notifications and the first frame while
the app starts. The home-screen widgets follow the theme unless the reader gave them a colour of their own. In the red theme «حذف» is an orange red, apart from the wine red of the buttons.
The painted frames are deeper by night, and have the surah, juz and page numbers beside them in a grey of the same
colour, in gold beside the lapis and the black ones. The pack has no picture of them: the
apps paint them from its day frames (`shared/core` `paintFrame`), and so does the web's server, whose build writes them as
`/api/mushaf/frames/<style>/<frame>.webp`. The painting knows the parts of a frame by their
exact colours. After a new release of the pack with other frames, look at each of them on page 604 on all four
backgrounds.

## Web app

The Arabic reader uses the same page geometry, markers, fonts and study sources as Android and iOS, and since the
native redesign the same layout: check each item on a phone (390 × 844), a tablet (820 × 1180), a desktop
(1440 × 900) and a phone on its side (844 × 390). Use a production server for the offline checks.

- **Launch and links.** `/` opens «جولة في التطبيق» once, then the last page (initially 1). The tour is a
  sheet of seven pages, swiped or stepped with «التالي» and «السابق»: the welcome with the native tour's stars, five
  pictures of the reader and of «وردي» (abstract lines for the text), each with a title and two lines, then the theme,
  «السمة» as a strip that scrolls sideways, «التمرير العمودي» and «إبقاء الشاشة مضاءة», which write the same
  preferences as Settings. «تخطَّ» on the welcome jumps to them; «افتح المصحف» or ✕ ends the tour. Signed out, on a
  site with accounts, «لديك حساب؟ استعد بياناتك» on the welcome of the first visit ends it and opens «الحساب
  والمزامنة». A reader who saw the tour before «ما الجديد» came gets that sheet once at `/`, with the rows of the
  apps' own.
  Replay it under «الإعدادات» › «المساعدة وعن التطبيق». `/surah/1` through `/surah/114` open the page containing
  the start of that surah; «Links» above has the other addresses. The address bar follows the page: a page turn
  replaces it, and a place chosen in the index, the search or the memorization map adds a step that Back returns from.
  Unknown addresses and `/surah/115` answer 404. Old `/ar` and `/en` prefixes redirect.
- **Status pages.** One layout: the status in the eight-pointed star, a heading, a line and the way out. 404
  «الصفحة غير موجودة» with «افتح فهرس السور». A page that fails to render shows 500 «حدث خطأ غير متوقع» under the
  site header, with «أعد المحاولة» and «افتح فهرس السور» (and «رمز الخطأ» for a server error); when the root layout
  itself fails, the same page fills the window alone, in the chosen theme.
- **Install and sharing.** In production every visitor gets the service worker and Chrome offers to install the
  site (`/manifest.webmanifest`: name, Arabic and right to left, any and maskable icons). A shared link shows the
  1200 × 630 card, black and gold as the store images: the app's icon and name, «المصحف والتفسير والحفظ في تطبيق
  واحد» and the reader on a tablet beside «وردي» on a phone. The link of an ayah, a surah, a page, a juz or a hizb has a card of
  its own (`/og/surah/2/255.jpg`), with the app's name in the corner: the ayahs in the Hafs font under «البقرة · الآية
  ٢٥٥» while they fit, else what was shared in large letters («الصفحة ٥٠», «البقرة ٢٥٥–٢٥٧») over a line about it
  («سورة آل عمران · الجزء ٣»). A surah's own title and description come with its link. Without a pack the server
  answers with the site's card.
- **Bars and rails.** A compact window (a phone held upright) has a top bar, laid out as on the phones:
  «الفهرس» at the right edge with the mode beside it, «البحث» and «الإعدادات» on the left; and a floating rounded
  toolbar at the foot with «استماع», a filled play button, beside it at the left. The toolbar holds the page and
  its surah as a chip, «٣٨٥ · القصص», which opens a card above the bar: the surah before and after by name around
  the surah names over «الصفحة ٥٠ · الجزء ٣», and the slider «الانتقال إلى صفحة» (it fills from page 1 at its right
  end; the names follow the thumb). At its left end, «الأدوات» (⋯) stacks «حفظي», «وردي», «التمرير التلقائي», «تتبّع قراءتي»
  and «العرض» above the bar, at the edge of the screen over «استماع»; the tafsir mode leaves «حفظي» and «العرض». The page dims while either is open, and
  a tap on it or Escape closes it. A running session floats above the toolbar while the bars show; when the
  recitation starts, the play button shrinks away and its shape moves into the player's play button. A window at
  least 600 px wide, or a phone on its side, has floating rails instead, in small groups as on the phones. Right
  side: «الفهرس», «البحث» and «الإعدادات» in the top corner; below, «الوضع» alone (the mode's icon over a chevron; in
  tajweed the palette and in tafsir «اختيار التفاسير» follow it), which opens the menu of the six modes beside the
  rail. Left side: «ص ١» over a vertical page slider with page 1 at the top; below, «حفظي», «وردي», «التمرير التلقائي», «تتبّع
  قراءتي», «العرض» and «استماع», filled. In a window lower than 500 px (a phone on its side) «الأدوات» (⋯) stands for
  all but the last and opens them beside the rail. Hovering an icon, or reaching it with Tab, names it in a small tooltip beside it, towards the page (not on a
  device without a mouse or a trackpad); a tap only presses it. With a mouse, round «الصفحة السابقة» and «الصفحة التالية» stand beside the
  rails; a compact window has none, and keeps the slider and the arrow keys. The bars float over the page and never
  move it. On touch screens they hide by themselves; tap the page to toggle them.
- **Sheets beside the page (web).** In a landscape window of 900 × 600 CSS pixels or more, the sheets that belong to
  the page stand at the left edge over the whole height, under a light scrim, as wide as leaves a page in the middle
  clear (26rem at the least, 36rem at the most; on a window too narrow for both, such as 1180 × 820 or
  1024 × 768, they cover the page's nearer edge): the ayah sheet, «تفسير الآية», the word panel, «العرض»,
  «مفتاح ألوان التجويد» and «اختيار التفاسير», and the editors of a note or a bookmark opened from one of them. With
  two facing pages, the sheet of an ayah on the left page stands at the right edge; turning the window between one page and two chooses the edge again. The ayah keeps the tint of a
  selected one on the page while its sheet is open, on every window, and the tint follows the word panel to another
  ayah. Escape, ✕ and a click on the page close them. The tour, the settings, «مشاركة» and the confirmations stay in
  the middle. Smaller windows have the ordinary sheets.
- **A phone on its side (web).** In a landscape window lower than 500 CSS pixels the vertical pages
  are as wide as the rails leave, 43rem at the most, and scroll by. A page asked for opens at its top, or at the ayah
  of a link or a search result; the recited ayah and the word the voice reached come into sight as they go down the
  page; turning the phone keeps the page. In a window lower than 480 and wider than 560 CSS pixels, sheets take the whole
  height with a lower header. The ayah sheet («فاصل آخر…» excepted) and «القارئ والسرعة» put their sections in two
  columns that scroll on their own, and the tour puts its picture, smaller, beside its words and buttons (the setup
  page its heading and buttons beside the preferences). The annotation toolbar is lower and shows icons only (their
  names as tooltips), and the tafsir text keeps room under its last lines to scroll a passage clear of it. The
  index rail's tabs are lower, and the rail scrolls from its first tab when they do not fit.
- **Page slider (web).** Only letting go goes to the page. A finger does not jump the thumb to where it presses:
  the thumb follows the finger's movement from where it was, the whole Quran along the track, and more slowly as the
  finger moves off the track (a finger's width away half as fast, then a quarter, then a tenth), to land on one
  page. A mouse presses where it wants. Focused, the arrows step one page, «Page Down» goes to the next juz and
  «Page Up» back to the start of the juz, then to the one before; «Home» and «End» go to the first and last page.
- **Modes.** The mode opens a menu: «المصحف», «المصحف المجوّد», «المصحف النصي» (with «نص يمكن تغيير حجمه»
  under it), «وضع التفسير», «وضع الحفظ», «وضع الاستماع», the chosen one ticked and filled. Reading, tajweed, the text
  mushaf and tafsir survive a reload (the last two only online). So do memorization and listening, after a reload or
  a new visit to the home page, also once a page was turned; a link to a surah, a page or an ayah opens it to read
  instead, and ends them. Leaving either returns to «المصحف».
- **What is still on its way.** The mushaf and its controls answer before the code of what they open is here. A sheet or
  a mode asked for in the first seconds on a slow line shows a thin line along the top of the window (a screen reader
  says «جارٍ التحميل…») and opens by itself; until then the page stays in use. Another choice drops it, and so does
  scrolling the page whose word or ayah was pressed out of the window, or a sheet that opens, closes or goes back a step
  meanwhile. When it cannot come, a short message says «تعذّر الفتح. تحقّق من الاتصال بالإنترنت، أو أعد تحميل الصفحة.».
- **Reading.** A first visit scrolls the pages in one column («عمودية»; «التمرير العمودي» in the settings), each page
  as high as itself with a thin margin to the next: the wheel, a finger, PageDown, Space and the arrows up and down
  scroll (PageDown and Space a window at a time), and the left arrow goes to the next page. Tab reaches the words of
  the pages in the window only. «أفقية» in «العرض» turns the pages instead: the page follows the finger and settles on
  the next one (swipe right to advance), a mouse can drag it, and the wheel, the left arrow, PageDown, Space and the
  down arrow turn forward (the right arrow, PageUp, Shift+Space and the up arrow back); Home and End go to pages 1 and
  604. The pages beside the one on screen are ready before the turn: a turn never waits for the network at a reader's
  own pace. The previous arrow is disabled on 1 and the next on 604. In landscape at 900 × 600 CSS pixels or larger,
  two pages meet at the spine, odd pages on the right; arrows and swipes turn a pair at a time. Links and the slider
  still target an exact page, which stays visible in portrait or zoom. On wider screens «تكبير الصفحة» enlarges the
  page for scrolling. Bookmarked ayahs are tinted in their colour with the bookmark in their medallion; a favorite is
  tinted gold with a star, an ayah with a note teal with the note symbol; a bookmark wins over both, a note over a
  star. In reading and tajweed an ayah number answers a click, a tap or a long press in the free space beside it too
  (about 48 px on a phone), up to the nearest word on each side and halfway to the next number; the words keep their
  own taps. A card «تلميح» with a hand teaches it once: «اضغط مطوّلًا على كلمة لدراستها، والمس رقم الآية لخياراتها.»
  (with a mouse «انقر على كلمة لدراستها، أو على رقم الآية لخياراتها.»). It shows only on the ordinary page and in
  the text mushaf (after the tip about its text's size), with nothing open over it, and leaves for good when closed with ✕ «إغلاق التلميح» or once a word or an ayah number has
  been opened from the page.
- **Display sheet.** «العرض»: «حركة الصفحات» («أفقية» | «عمودية»), the theme (حسب النظام، فاتح، داكن), «السمة» (nine frames, green at first,
  brown, blue, blue with gold, purple, pink, red, black with gold and turquoise; the last seven colour the whole site) in one row that scrolls sideways and opens at the
  chosen one, one background switch («خلفية بيضاء» while light, «خلفية سوداء» while dark), «التفصيل الموضوعي» and «المتشابهات» (both off until chosen; once
  something is memorized, the second asks «في محفوظي» | «في القرآن كله» under it, here and in the settings), applied
  at once and shared with the settings, which alone have the cream background and «إبقاء الشاشة مضاءة». The tafsir mode and the text mushaf start with «حجم النص» (the tafsir mode without the direction): ＋ «تكبير النص» and − «تصغير
  النص» step the size from ٨٠٪ to ٢٥٠٪, shown under the title. Connected choices like «حركة الصفحات» and the theme
  (here, in the settings and in «مشاركة») are one stop for Tab; the arrows move along them and choose as they go. The other
  single choices of the reader (the index tabs, «سرعة التلاوة», the search filters, the bookmark colours, the tafsir
  books and the study tabs) are one stop too, but there the arrows only move and Space or Enter chooses.
- **Automatic scroll.** «التمرير التلقائي» starts it in reading and tajweed: the page turns vertical at the same
  page, the bars hide and one row stays at the foot: ✕ «إنهاء التمرير التلقائي», «أبطأ», the pace (٠٫٥× to ٣× in
  halves; ١× is one page a minute, kept for the next visit), «أسرع», and «إيقاف التمرير التلقائي» / «متابعة التمرير
  التلقائي». The wheel, a drag, the scrollbar, a scrolling key, another tab, any sheet and the foot of page 604 pause
  it; it never starts or resumes by itself. ✕ or Escape ends it on the page reached, in the reader's own direction.
  Starting it pauses a recitation, and starting a recitation ends it. The text mushaf offers it too: its text scrolls
  one page's text a minute at ١×, whatever its size, and continues at the top of the next page, or without a stop in
  «عمودية»; the final page stops at its end.
- **Following the voice.** «تتبّع قراءتي» (a microphone, after «التمرير التلقائي») in reading, tajweed and the text
  mushaf. The first time a sheet «تتبّع قراءتي» explains it with «بدء التتبّع» and «إلغاء»; the browser asks for the
  microphone only on start. One row stays at the foot: ✕ «إنهاء تتبّع قراءتي», the microphone's level and the state
  («تنزيل ملفات التسميع ٣٥٪», «واصل القراءة لتحديد الموضع…» while similar places fit, then «البقرة · الآية ٤»). The
  recited ayah is highlighted and its current word tinted darker, and the page turns or scrolls with the reader; the
  last word of a page opens the next one (the next pair of facing pages; page 604 stays), before its first word is read;
  where several places fit, a single match on screen may show meanwhile, and the page waits. ✕, Escape, another
  session, the tafsir mode or leaving the tab ends it. No recording or result is kept.
- **Tajweed.** «المصحف المجوّد» draws each page's lines with that page's QCF 4 colour font on the same word boxes,
  so word and ayah taps, marks, the selected and the recited ayah work as on the plain page, in one page, two pages
  and «عمودية». The first visit of a page downloads its font, checks its SHA-256 against the native index (a changed
  font keeps the plain page) and keeps it in Cache Storage, so a page read once works offline; the neighbouring
  pages follow. While a font loads the plain page shows with a thin bar at its foot; a failure shows «تعذّر تحميل
  ألوان التجويد» with «إعادة المحاولة» and «إغلاق». A browser without COLRv1 fonts shows the plain page and says
  once «لا يعرض هذا المتصفح ألوان التجويد، فتظهر الصفحة دونها.». The palette opens «مفتاح ألوان التجويد»: the
  native rows and choice (every rule, the madds or one rule, the others in the ink of the page), with the words of the
  page or the two pages that have each rule, the dot on the palette, and the swatches in the current theme's colours
  (light takes the light ones, dark and black the dark ones). The page keeps its colours until the new ones are ready.
  The choice stays in this browser and is in the backup.
- **Text mushaf.** «المصحف النصي» shows the ayahs alone in the Hafs font, each ending in its medallion,
  under «سورة …» and the basmala where a surah starts (al-Fatihah and at-Tawbah have the name alone; the tafsir mode
  shows the basmala too), in a column of at most 46rem. «عمودية» («حركة الصفحات», the default) goes on
  from page to page as one text, each page under a thin line with its number; the wheel, a finger, PageDown, Space and
  the arrows up and down scroll it, and the left arrow goes to the top of the next page. A page that cannot be loaded
  offers «إعادة المحاولة» in its place. «أفقية» shows a page at a time, turned by a swipe or the arrows. The presses are
  those of the mushaf page: a click or a long press on a word opens its study, a click or a tap on the ayah's number
  its sheet, and a tap elsewhere hides or shows the bars, which leave by themselves on a touch screen. The selected
  and the recited ayah are highlighted. Resize with two fingers, Ctrl (⌘) and the wheel, a trackpad pinch, + and − while the
  text has the focus, or «العرض»: ٨٠٪ to ٢٥٠٪, the line under the fingers or the cursor stays in place, and the size is
  kept. Two fingers never turn or scroll the page. A card «تلميح» explains it once (with the mouse wording on a
  device without touch) and leaves when closed with ✕ «إغلاق التلميح» or after the first resize. In landscape at
  900 × 600 or larger the mushaf page stays in the right half and the text in the left; a word or number of the page
  selects its ayah on both sides.
- **Index and search.** «الفهرس» opens on the right with its five tabs at the top on a phone, and as a rail at the
  drawer's right edge, icon over label, where the reader has rails. Check surahs, quarters, juz headers, reading
  history, bookmark editing, favorites and notes with date and page filters, and «التظليلات» (below). «الملاحظات» holds the notes on passages of a
  tafsir too, each with the book's name and the passage; its row opens «تفسير الآية» on that passage,
  and one whose text has changed says «تغيّر النص» and can be deleted. «البحث» or the slash key opens grouped
  results. A favorite, note or bookmark on a tafsir names its book in the tint and opens the study sheet on that
  book. Search by Arabic text, surah name, Latin spelling or a reference like «٢:٢٥٥». Enter a page number and
  press Enter to jump. An ayah result highlights its target. In a landscape window at least 840 px wide, the index
  and the search stand at the right edge, as wide as the sheets beside the page: a page in the middle stays clear, and
  of two facing pages the left one and part of the right one, under a light scrim. A click there closes them.
- **Search in the tafsirs.** Two Arabic letters or more also search the text of the tafsirs, after the other groups and
  without holding them up. «الموضوعات»: a subject with its parent and number of ayahs opens in place to its ayahs, each
  a way to its page, with «بقية الآيات» past 24. «في التفاسير»: an ayah's reference, the book, up to three lines with
  the words found in bold and quotations in Amiri, and «وفي ٣ تفاسير أخرى». «الكل» shows three subjects and five ayahs,
  then «عرض الكل»; the group's own chip shows them all, 20 at a time, with the filters «كل الكتب» (several can be
  chosen) and «كل السور» in the same row on a phone on its side. «بحثنا أيضًا عن: …» names the words the dictionary
  added, with «ابحث بكلماتي فقط» and back «أضف الكلمات القريبة»; a misspelt word offers «هل تقصد: …؟». A row opens
  «تفسير الآية» on that book, its chip in the middle of the row of books, scrolled to the passage, which flashes; a
  passage not found opens the book at its top. Downloaded books are searched in the browser and merged with the six: the first search after a
  download may say «نجهّز كتابًا نزّلته للبحث فيه…». Without a connection they alone are searched, and a line says
  that the six books and the subjects need one. Try «الربا», «اكتئاب», «الصلاه الوسطي», «الشيطن», a Latin name and a
  number (neither searches the tafsirs), and a book downloaded then deleted. A server without the index
  (DEVELOPMENT.md) says «البحث في الكتب الستة الأساسية وفي الموضوعات غير متاح الآن.».
- **Study.** Press a verse number for the ayah sheet: «نسخ الآية», «مشاركة», the bookmarks, then a row of tiles, «استمع»
  (not while memorizing), «المفضلة» (filled once starred) and «ملاحظة», with the note's text under them, and «تفسير الآية» with
  the start of «المختصر في التفسير». Large text sends the last tiles to a second row. Each number and each word of the
  page names its action for screen readers («خيارات الآية ٢ من سورة البقرة», «دراسة الكلمة …»), opens with Enter and
  takes the focus back when the sheet closes. Under each book's author in «تفسير الآية», and in each card of
  «وضع التفسير» (there the star and «…», with the bookmark and note once they exist), a tafsir has its own star, note,
  bookmark and
  «نسخ النص», the star, the note and the copy as the same tiles; its note shows as «ملاحظتك», its text can be selected, and a bookmark on it tints the
  ayah. Copying shows «نُسخت الآية» or «نُسخ النص» above the bottom bar. Click a word or hold it on a touchscreen for audio and «الكلمة»، «الآية»، «الصفحة»،
  «علوم السورة». Each word opens on «الكلمة»; the tab chosen in each segment and the book of «التفسير» come back for
  the rest of the visit. In «الكلمة» and «الآية» a row under the segments, which stays in sight while the panel
  scrolls, holds the ayah's reference, the last used bookmark (outlined, «وضع الفاصل … على هذه الآية»; filled in its
  colour on a squircle once on the ayah, «إزالة … من هذه الآية»; hidden without bookmarks) and «خيارات الآية». The
  bookmark toggles in place, moving from another ayah or from one of the ayah's tafsirs; a failed save says so
  and the button keeps the state last saved. While the arrows move to another page both buttons wait. «خيارات
  الآية» turns the panel into the ayah sheet's cards for the ayah shown, with a back arrow pointing right («العودة
  إلى دراسة الكلمة»); it, or Escape, finds the segment, the tab and the scroll as they were, and «مشاركة» opens over
  it, its «رجوع» or Escape coming back to the actions. The close button closes the whole sheet. «وضع التفسير» remembers the chosen books and their order and has a text size of its own, set as in
  the text mushaf; in landscape at 900 × 600 or larger the page stands beside the tafsirs. The picker has
  «التفاسير المختارة», «تفاسير أخرى» under their categories, with a search field once there are more than eight tafsirs in all, and «تحميل المزيد من
  التفاسير»; the Quran text alone is the text mushaf now, and a tafsir mode saved on the former «نص القرآن» opens once
  as the text mushaf. The manager can download, retry and remove 29 more books from Wahy and 17 from الموسوعة
  القرآنية; the row of «البحر المحيط» says how much it downloads. It has the categories, chips and search of the phone
  apps, keeps its full height while they change, and lists the app's own books too, as «موجود في التطبيق».
- **Tafsir highlights and notes (web).** In «وضع التفسير» and in «تفسير الآية», a click or a tap on a passage of a
  tafsir (a segment, about a clause) selects it: a tint with an outline, and a floating pill at the bottom (over the
  tafsir half beside the page; inside the sheet in «تفسير الآية») with «فائدة» (yellow), «تدبّر» (green), «سؤال»
  (blue), «مراجعة» (rose), «ملاحظة», «اقتباس» and «إغلاق». A click on another passage of the same tafsir extends the
  selection, never across a highlight; a passage of a highlight selects all of it. A colour saves at once and the
  current one, clicked again, takes it off. A highlight is a rounded tint behind each of its lines, in each theme's
  own colours (light, dark); one with the reader's note ends in a small note circle («ملاحظتك على هذه الجملة»)
  that opens it. «ملاحظة» opens a sheet with the passage on its tint, «ملاحظتك», «حذف» (then «حُذفت الملاحظة» with
  «تراجع»), «إلغاء» and «حفظ». «اقتباس» shows ««…» — المختصر في التفسير [البقرة: ٢٢٥]» with «نسخ» («نُسخ الاقتباس») and,
  where the browser can share, «مشاركة». Escape, the close button, a page turn or a click outside the text lets go;
  a drag, a text selection, a pinch or a swipe selects nothing. Keyboard: Tab to a tafsir's text, ← and → pick the
  next or previous passage, Shift extends, Enter goes to the pill. «الفهرس» › «التظليلات» lists them newest first,
  with colour chips «الكل»، فائدة، تدبّر، سؤال، مراجعة: each row its colour, reference, passage on its tint, book and
  note; a row opens «تفسير الآية» on that book, scrolled to the passage, which flashes twice (a steady tint with
  reduced motion). A passage the book no longer reads the same shows «تغيّر النص» and a «حذف التظليل» button.
  Nothing yet: «لا تظليلات بعد» and the four colours. Stored in this browser only (IndexedDB), shared between its tabs.
- **Share page.** Ayah sheet › «مشاركة»: «رجوع» back to the ayah, a preview, «مشاركة كـ» (صورة | نص) and «الآيات»
  with «من» and «إلى» steppers held within the surah (hold − or ＋ to step on). «صورة» adds «المظهر» (فاتحة | داكنة)
  and «إظهار اسم التطبيق»; the image has the surah frame with its title, the basmala when the range starts at ayah 1
  (never for al-Fatiha or at-Tawbah), the ayahs with their medallions and, unless hidden, the app's icon and «بواسطة
  تطبيق آي وبيان». «نص» adds «التشكيل» (four scripts, each shown on the first words of the ayah) and «التفسير» (a
  bundled or downloaded book, or «بلا تفسير»), and its preview scrolls. At the foot «حفظ» (image only: a PNG
  download, then «حُفظت» for two seconds) and «مشاركة آية واحدة»/«مشاركة ٣ آيات» (the browser's share sheet with the
  PNG file where it can take files; otherwise the clipboard, then the text to copy by hand). «الرابط» has the same rows
  as in the apps. The choices are remembered; ranges too long for an image or a text show a warning instead. A phone shows it full screen, a wider
  window as a wide dialog with the preview beside the choices. Offline, the image and the Uthmani text still work;
  the other scripts say «يحتاج إلى الاتصال بالإنترنت».
- **Memorization.** «وضع الحفظ» uses the same hidden words, hints, double-tap marks, color picker,
  drag reveal, ayah and word stepping, «المتشابهات ومعينات الحفظ», «أدوات الحفظ» and «الكلمات المعلَّمة» as the
  native app, laid out as on the phones at every width: the slim bar with «سمّع», «＋ الآية التالية» (then «الصفحة
  التالية»), «−» and «⋯», and over the page ✕, the eye «أظهر الصفحة كاملة» (pressed while the whole page shows),
  «الفهرس», «أدوات الحفظ» and the page arrows, which leave as the reader goes on. The tools sheet also holds «خطوة
  الإظهار», «وضع المعلّم» with a line on what it does, «إعدادات الحفظ» and «إنهاء وضع الحفظ». A take leaves only its bar, with the ayah or, for four seconds, a
  note, and «إنهاء». The
  microphone opens the range picker. «وضع المعلّم» (tools sheet and settings) stops the take at a missed word with a
  sound, «أعد من هنا» and «تجاوز», as in the app. «الاهتزاز عند الخطأ» is offered where a touch browser can vibrate
  (Chrome on Android, never Safari). The screen stays awake during a take, since a browser cannot
  listen behind a locked one. Check permission denial, retry, review and cancellation on
  backgrounding. Words fade in and out one after the other as in the app; with «reduce motion» set in the
  system they change at once. «إخفاء الخطوط تحت الآيات» and «إخفاء أرقام الآيات» in the settings work as in the app, in
  a passage recitation too; a hidden number stays reachable from the keyboard, and shows while the focus is on it.
  Escape exits practice. The browser stores personal data locally.
- **«حفظي», the record of memorization.** «الأدوات» › «حفظي» (on wide screens a button of the rail), and the first row
  of «أدوات الحفظ» with how much of today's portion is done; «اختبر حفظي» there opens it at «اختبارات». A sheet of its own, in light and dark.
  - The first time it asks «أين أنت من الحفظ؟» (four cards), then «ماذا تحفظ؟» (ajza', surahs or pages, each «متين»,
    «متوسط», «ضعيف», «نسيته» or «لا أدري»; not for «أبدأ من جديد») and «كم وقتك؟». Pages recited whole before there was
    a record are chosen already, and an older daily plan is offered as «خطتي السابقة».
  - «اليوم»: the ring, the minutes left, what comes next and why, «ابدأ الورد» or «تابع الورد», «يوم خفيف». One card at a
    time: the welcome back, the advice on new memorization, «هل تريد أن نتأكد من حفظك؟», a finished juz to test. Also
    look at a day of rest, a paused plan, a goal and the finished day.
  - «تقدّمي»: the pages by strength, «أكثر ما تتعثّر فيه» (opens the ayah, «قارن» its like) and the map of the 604
    pages. A juz opens its pages; a page has its strength, its last recitation, «سمّعها», «افتح الصفحة» and «أزلها من
    محفوظي». Each strength has a shape or a sign besides its colour, and a page fades as it waits.
  - «اختبارات»: «فحص دقيقتين», a juz, «محاكاة رسمية» (prompts and openings counted), «مواضع ضعفي», «تدريب محدّد», and
    the last results with the ayahs missed, which join the weak spots of «أدوات الحفظ». Without the text pack they say so and the rest goes on working.
  - Similar passages within what is memorized. «متشابهات محفوظي» in «اختبارات»: «تخلط بينها», the pairs mixed in a take or
    a test with the day each comes back, then the surahs, each with its ayahs; «اختبر نفسك» at the foot. A pair opens
    side by side and an ayah on its cards; the way back leads to the page. When a pair is due,
    «اليوم» offers «ثبّت ما تخلط فيه» under «إن أحببت»: «أكملها كما في سورة …», then both excerpts, «الضابط», «أصبت» or
    «خلطت بينهما»; of an ayah repeated word for word, «أين الموضع الآخر؟». The review of a take that mixed a pair says «سنعيدها عليك حتى تثبت.», and dismissing the note takes
    it back. A lesson has «يشبه ما تحفظه» while it is learned. In the sheet of an ayah the cards with another memorized
    place come first under «في محفوظك», the others fold under «مواضع أخرى». Without a record none of this shows.
  - The portion is recited on the mushaf, page after page: the words of the step hidden, «البقرة · ص ٢٢», «٤ من ٨» and the
    reason over the page, the four grades, «سمّع» and «أظهر الصفحة» under it (beside it in a wide window). «عدّل السابق»
    corrects the last grade. A lesson shows first, with «استمع وردّد» and «حفظته، أخفِه». ✕ or Escape goes back to the hub;
    what was graded stays.
  - Any finished take in «وضع الحفظ» that covers a memorized page proposes its grade in the review («في حفظي»), to agree
    with or change; dismissing a note changes it too. A page not memorized asks «ليست في محفوظك. هل تضيفها؟».
  - The sliders button opens «إعدادات الخطة»: the same time fields, «ما أحفظه», «هدفي», «إيقاف الخطة مؤقتًا», «إخفاء الأعداد
    والدرجات» and «ابدأ من جديد». The record is in the backup, and follows another tab.
- **«وردي», the daily reading.** «الأدوات» › «وردي» (on wide screens a button of the rail, after «حفظي»). Once there is
  a wird a chip in the toolbar («٢١ ص» or «٥ د» in a small ring, hidden in a window narrower than 352 px) and in the
  rail (the ring with the number, in place of the button) opens it. A sheet of its own, in light and dark and on the
  black and white backgrounds.
  - The first time: four choices, each begun in one tap: «القراءة» (a quarter of an hour), «الختمة» (in a month),
    «التفسير» (ten minutes) and «الحفظ», which opens «حفظي».
  - «اليوم»: the wavy ring of the main wird («الختمة»/«القراءة»/«التفسير», the amount, «من ١٥ دقيقة» or «أتممت وردك»),
    the week under it with a mark for each day, a card for each other wird with «أضف إلى …», the «حفظي» row once
    memorization started, and «تابع القراءة» and «من مصحفي» at the foot (for a wird of tafsir alone, the tafsir mode and
    «أضف»). Also look at a paused wird («استأنف»), a
    khatma that starts later and a finished khatma («ابدأ ختمة جديدة»).
  - «من مصحفي»: pages or minutes read away from the app, quick amounts, «أضف», «أتممت الورد», and what was added
    today with «احذف المضاف».
  - Pause (the pause button): a day, three days, a week, or until resumed. The sliders button lists the wirds; each
    opens its settings: pages, minutes or open, the amount or one per weekday (0 is a day of rest), the week's sum;
    the khatma by a date (a month, two months, Ramadan, a day) or by pages a day, its weekdays, «أنا في صفحة», and
    «أوقف هذا الورد», which asks first.
  - «تقدّمي»: week, month (a calendar from Saturday) or year (twelve bars), earlier and later, a chip for each wird
    when there was more than one, «التزامك» («٣ من ٤» until there are enough days for a percent), the time or pages,
    the comparison with the period before and the khatma card. A day opens what was read in it.
  - The mushaf counts only while the page is visible and nothing covers it (a sheet, a dialog, a menu), never during
    a recitation or in «وضع الحفظ»; the tafsir counts as tafsir. The automatic scroll alone is no sign of a reader.
    When the day's wird becomes done while reading, «أتممت وردك اليوم، تقبّل الله» shows once that day. The record is in
    the backup, and follows another tab.
- **Listening.** «المصحف» › «وضع الاستماع», laid out as on the phones: «رجوع», the surah's artwork (three soft cookies
  inside each other in the surah's palette, one of twelve), «سورة الكهف» over «الجزء ١٥ · مكية · ١١٠ آيات» and «قائمة
  السور»; the ayah, which scrolls and fades at its edges when long (2:282) and never covers the controls; the reciter
  card (a voice icon in a golden tile, «القارئ», name, the speed golden when not ١×) opening «القارئ والسرعة»; the ayah
  slider with «الآية ١٠» and «من ١١٠» (the heard part waves while playing, flat when paused or with reduced motion);
  previous, play in the surah's colour, next; «عشوائي», «مؤقّت النوم», «التنزيلات», «الخلفية»; the surah dial (scrolling
  it changes nothing, a tap plays). The palette fades into the next surah's colours with the recitation. A tablet on its
  side or a desktop puts the ayah in the left half; a phone on its side puts it beside the controls without the dial.
  Back or Escape leaves the screen and the recitation keeps playing.
  - All 169 recitations of the native catalog, the six first: thirteen play one EveryAyah file per ayah, the other 156 one
    file per surah, cut at each ayah by Wahy's, Quran.com's or MP3Quran's timings, the eight of «رواية ورش» by the
    count of the mushaf (a skipped ayah is heard within the one before
    it). Check «ماهر المعيقلي»: it starts on the chosen ayah, runs into the next without a gap, and previous, next
    and the slider jump to the exact ayah. Each surah remembers its ayah; a new reciter keeps it; a surah runs on
    into the next, and the end of «الناس» stops.
  - «القارئ والسرعة»: «سرعة التلاوة» as on the phones: the speed between «أبطأ» and «أسرع», a slider ٠٫٥× to ٣× in
    steps of ٠٫٠٥ (arrow keys step it), and ٠٫٧٥×، ١×، ١٫٥×، ٢× as connected buttons (heard at once, at the same
    pitch, kept, and chosen while paused without starting), then «ابحث عن قارئ» («اسم القارئ», with or without hamza and tashkeel;
    «لا يوجد قارئ بهذا الاسم.») and the reciters, the chosen one first, each with a radio, the tag
    of a special recording («مجوّد», on the card after «القارئ») and «متاحة دون اتصال», «تنزيل ٦٢٪» or «تُبثّ من الإنترنت».
  - «قائمة السور» opens «السور» at the surah being recited: «اسم السورة أو رقمها», 114 rows with «مكية · ١١٠ آيات»,
    «توقّفت عند الآية ٢٣» or «تُتلى الآن · الآية ١٠» with three moving bars. Tapping the surah being heard only closes
    it. «بصوت …» over the search and the download button of each row, as on the phones; ✓ asks under its row before it
    deletes.
  - «عشوائي» › «الاستماع العشوائي»: «سورة عشوائية», «قارئ عشوائي», «الكل عشوائي» and «بالترتيب», as on the phones; the
    tile turns golden and reads the shuffle. A reload keeps it.
  - «مؤقّت النوم»: a ring with the minutes or ayahs left and «ربع ساعة», «نصف ساعة», «ساعة», «نهاية السورة», «بدون
    مؤقّت»; the tile turns golden, «مؤقّت · ١٥ د».
  - At rest and the living background, as on the phones: eight seconds after the last touch, pointer move or key the
    header, the controls and the pointer fade away and the ayah fills the window, over «الكهف · الآية ١٤»; the press that
    brings them back does nothing else. They stay while the keyboard's focus is on one of them.
  - «الخلفية» opens «خلفية الاستماع»: «ألوان السورة» (the default), «السماء», «الزخرفة» and «الحبر»; a saved
    «الشفق القطبي» or «الكثبان» opens as «ألوان السورة».
  - «التنزيلات» opens «التلاوات المحفوظة»: search, the chosen reciter, those saved or saving, then the rest (the same tags) with their
    size («نحو ٧٣٦ ميغابايت»), and «اختيار سور» for the surahs of any of them, as on the phones. A download checks the
    browser's free storage for what was asked first, saves the 6,236 clips or the 114
    surah files and their timings into Cache Storage, can stop and resume (also after a restart),
    and deleting asks first. A download also prepares the reader for offline use in production; stopped before that
    ends, the card offers «تجهيز المصحف دون اتصال». Test a
    reload with no connection, and check the 100 recent clips separately from the saved reciter.
  - The sheets of this screen wear the surah's colours as on the phones, in every theme of the site; the reciter
    sheet opened from the reader's dock keeps the site's theme.
  - The browser's media controls show «سورة …», the reciter and the surah's artwork; previous and next skip whole
    surahs. Check them in a browser supporting Media Session.
- **Listening in the mushaf.** «استماع» recites from the first ayah of the page, «استمع من هنا» from that ayah, on
  into the following surahs from their first ayah. The recited ayah is highlighted and, in reading and tajweed, the
  page turns with it without closing an open sheet. One row stays at the foot, between the rails on a wide window:
  ✕ «إنهاء التلاوة», the ayah over its reciter with ⌃ («وضع الاستماع», the same recitation), the speed («القارئ
  والسرعة»), «الآية السابقة», play or pause, «الآية التالية»; a narrow row drops the ⌃, then «الآية السابقة». Turn to
  another page: the voice goes on, the page stays, and «عُد إلى موضع التلاوة» returns. The tafsir mode and the text
  mushaf highlight the ayah without turning pages. Word audio and the automatic scroll pause it, memorization and ✕
  end it (with its sleep timer and media controls). Without a network: «تعذّر تشغيل الصوت», and play tries again.
- **Sharing the app.** «الإعدادات» › «المساعدة وعن التطبيق» › «شارك التطبيق» opens the browser's share sheet with a line about
  the app and one link, `/app`. A browser without one copies the message and says «نُسخ رابط التطبيق»; if copying
  fails too, the message is shown to copy by hand.
- **Settings.** «الإعدادات» as on the phones: a directory with a search field over six sections, the account first (no
  alerts, no widgets and no downloads; five in a build that names no server for accounts), each a page with a way back that returns to the same place and query. «المظهر والألوان» («المظهر» inline: حسب
  النظام، فاتح، داكن; «السمة», the green (at first), brown, blue, blue with gold, purple, pink, red, black with gold or turquoise frames, three to a row; «خلفية بيضاء», «خلفية سوداء» and,
  while light in one of the last seven but the two with gold, which are cream already, «خلفية كريمية»),
  «القراءة والصفحات» («التمرير العمودي», «إبقاء الشاشة مضاءة», «التفصيل الموضوعي», «المتشابهات», «حجم النص» for the text mushaf and for the tafsir and, in production, the offline download),
  «الحفظ والورد» («خطتي» first: «وردي» and «خطة الحفظ» with what each asks now, opening over the settings, which Back and
  Escape return to; then «إخفاء الكلمات» and «التسميع»), «النسخ الاحتياطي والنقل» and «المساعدة وعن التطبيق» («جولة في التطبيق», «شارك التطبيق», «ملاحظات واقتراحات», then
  the icon «آي» beside the name, and a short Arabic description of the app). The search is the phones' (same Kotlin code): a result opens the
  section, brings the row into view, lights it and moves the focus to its control, and changes nothing. «اختبارات الحفظ», «القارئ والسرعة» and
  «اختيار التفاسير» are outside the settings: the search closes them and opens the screen. Escape in the
  field empties it before it closes the sheet. A landscape window at least 840 px wide, or any window at least 1024 px
  wide, shows list and detail: the search and the sections on the right, the chosen one filled, and its rows on the left
  («المظهر والألوان» at first). In memorization «الإعدادات» shows this section alone, «خطتي» on top. «ملاحظات واقتراحات» opens the mail app with the same message as on the phones (the
  system and the browser by name and major version in place of the device) and shows under the row «إن لم يُفتح تطبيق
  البريد، راسلنا على هذا العنوان:», the address and «نسخ العنوان».
- **«الحساب والمزامنة».** The first section of «الإعدادات», in a build with the two `NEXT_PUBLIC_CONVEX_…` variables
  ([sync.md](sync.md)); without them there is no trace of accounts and no request. Signed out: «المتابعة باستخدام Apple» (black, white in dark),
  «المتابعة باستخدام Google» and what is synced. Back from the provider the reader opens on the section: «نجمع بياناتك» with a
  moving bar, then «اكتملت المزامنة الأولى» and «العودة إلى المصحف»; from then on «بياناتك متزامنة», «آخر مزامنة: …» and «المزامنة
  الآن». A change made here reaches another browser within seconds of it asking (opening the page, coming back to it, the
  button); the time read and the memorization follow within minutes. Offline: «لا اتصال بالإنترنت», and what was written
  goes once the connection is back. An ended session asks to sign in again, a newer version's data to reload. «طرق الدخول»
  links the second provider with «ربط». «تسجيل الخروج» asks whether the data stays here or goes, and warns when some of it
  may not be in the account yet; «حذف الحساب» deletes the account and its data on the server, and leaves the data here.
  Signing in where the data of another account is asks first («هنا بيانات من حساب آخر»). «استيراد نسخة احتياطية» says it reaches every
  device while signed in.
- **`/app`.** The link that is shared. An iPhone goes on to the App Store and an Android device to Google Play without
  seeing a page, and an iPad to the App Store once the page has loaded. Any other browser, and what makes a chat's
  preview, gets the page: the two store badges, «اقرأ على الويب» and, from 640 px of width, a QR code of the same link
  for the phone's camera.
- **`/privacy`.** The privacy policy, made of [privacy.md](privacy.md) at the build. The apps, the stores and Google's sign-in
  screen link to it.
- **`/account/delete`.** How to delete an account, for the stores and for a reader without the app; its button opens the
  section above (`/?account=open`). It answers 404 in a build without accounts.
- **«النسخ الاحتياطي والنقل».** A section of «الإعدادات»: «تصدير بياناتي» saves a JSON file after a privacy
  warning. «استيراد نسخة احتياطية» checks a file from any platform and shows its source, date and counts before
  replacing the data. All open reader tabs reload. Missing books and recordings are offered for download.
  «التراجع عن الاستيراد» restores the previous data once.
- **Appearance.** Test «حسب النظام»، «فاتح»، «داكن»، the white background option in light mode, the cream one there in a «السمة» whose light page is not cream, the black one in dark mode, and each «السمة», in
  the reader, the sheets, tajweed and the share image. Check topic shading, screen wake lock and memorization
  defaults.
- **Offline.** Choose «تنزيل المصحف للقراءة دون اتصال» over HTTPS or localhost. After completion,
  disconnect and reload, turn pages, search (the downloaded tafsirs too), open a surah link and the text mushaf. Removing the download asks for
  confirmation, and leaves the worker in place. Study content, tajweed fonts not yet seen and word audio still need
  the network unless separately downloaded. Without the download, a page opened offline shows «لا يوجد اتصال
  بالإنترنت» at its own address, with the hint to download and «أعد المحاولة».
- **No pack.** The missing-data message appears above the original searchable index of 114 surahs.
  Surah pages show metadata and neighbor links. Check the first and last links and the theme menu.
