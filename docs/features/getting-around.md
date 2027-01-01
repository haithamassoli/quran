---
paths:
  - "shared/ui/src/commonMain/kotlin/app/{App,AppViewModel,LentSession,PackGate}.kt"
  - "shared/ui/src/{commonMain,androidMain,iosMain}/kotlin/navigation/*.kt"
  - "shared/ui/src/commonMain/kotlin/tour/*.kt"
  - "shared/ui/src/{commonMain,androidMain,iosMain}/kotlin/settings/UpdatePrompt*.kt"
  - "shared/data/src/commonMain/kotlin/{settings/UpdatePrompt,update/AppStoreRelease}.kt"
  - "shared/ui/src/commonMain/kotlin/reader/{ReaderShortcuts,StudyTip}.kt"
  - "apps/android/src/main/kotlin/com/haithamassoli/aywabayan/{AppActivity,shortcuts/*}.kt"
  - "apps/ios/iosApp/{PhoneSceneDelegate,ReadingIntents}.swift"
  - "apps/web/src/reader/{tour,news,tip,greeting,modes,place}.{ts,tsx}"
---

# Launch and getting around

What a reader meets when the app opens, what it remembers from the last time, and the ways in from outside: the icon's
shortcuts, Siri and Spotlight. If you are here to test something else, the next two sections are enough.

## The shortest way to a page, an ayah or a mode

- **Open a link**: `/page/50`, `/surah/2/255`, `/page/50?mode=tafsir`. [links.md](links.md) has the addresses and the
  commands for a debug build. It closes whatever is over the page and puts the tour and the news off.
- By hand: tap the page to show the bars, «البحث», type the page number, press the keyboard's search key.
- A mode: tap the name of the current one in the top bar, or its icon in the rail of a wide window.
- After a link to an ayah the bars are hidden and the ayah is tinted. The first tap clears the tint and shows the
  bars.
- The page is saved half a second after it settles. Wait for that before you end the app.

## What stands in the way on a first launch

1. The pack is installed first. A build without one stops at «لا تتضمن هذه النسخة بيانات المصحف». On Android the app
   opens before the texts of the studies and the tafsirs are in place: who opens one meanwhile is told so, and gets it
   without asking again. Without room for them the rest of the app works, and those places offer another attempt.
2. «جولة في التطبيق»: «تخطَّ», then «افتح المصحف». On the phones only that button, or signing in from its first page,
   ends it for good; a launch through a link puts it off to the next one. On the web ✕ ends it too, and it shows only
   at `/`.
3. On the phones the bars stay until a first tap on the page hides them. From then on they hide by themselves a second
   after the reader opens. The web hides them from the first visit, on touch screens only. The tafsir mode keeps them.
4. A card «تلميح» over the page teaches the long press on a word and the tap on an ayah number. It leaves for good
   when closed, or once either was done on the page.

On the web, `reader-tour`, `reader-news` and `reader-tip-study` set to `1` in `localStorage` skip the tour, the news
and the card.

## What the next launch remembers

- The last page, and the view: «المصحف», «المصحف المجوّد», «المصحف النصي» or «وضع التفسير». Choose «المصحف» before you
  check the mushaf.
- «وضع الحفظ» or «وضع الاستماع», if it was left open; the listening is paused.
- Leaving those two returns to the view they covered, also after a restart or a reload. On the web a view that needs the
  connection gives way to «المصحف» while there is none, and stays the one remembered.
- A mode that came with a link is for that visit: it is not remembered.
- On the web the text mushaf and the tafsir mode open again only online, and a session only at `/` or on a reload: a
  link to a place ends it.

## Offered once

- **«ما الجديد»** is for a reader who finished the tour in a version that did not have it yet; a new reader never sees
  it. It waits for a launch that leads nowhere else. On the phones it tells only the editions the reader missed.
- **A newer version** in the store is offered after the pack and the tour, only by the published app: never in a debug
  build, nor on Android in one that Google Play did not install. Declining puts that version off for three days; a
  newer one is offered at once. On Android it downloads while the reader reads. iOS offers one only once it has been
  out for a day and runs on the device.

## Shortcuts of the icon, Siri and Spotlight

- A long press on the icon lists four: «بحث»; «وردي», or «تابع ختمتي» during a khatma, a paused one too; «حفظي» once
  there is a plan, else «استمع»; the bookmark placed last, else the one of «استمع» and «حفظي» not listed yet.
- They appear after the first launch and change only while the app is on screen. A khatma or a bookmark that has moved
  since opens where it is now, whatever the label says.
- «استمع» starts the sound, unlike a link to the listening mode.
- «استمع», «وردي» and «حفظي» open over the current screen. The others close what is over the reader. One chosen before
  the pack or the tour is done opens after them.
- On iOS, Siri, Spotlight, the Shortcuts app and the Action button have the same places, without the bookmark, from
  the installation on. A spoken phrase has to name the app, and the debug build has a name of its own.
- Their ids are for good: a shortcut pinned to an Android home screen keeps its own across updates. Without a khatma a
  pinned «تابع ختمتي», and Siri's, opens «وردي».

## Check

- Each shortcut from a running app with a sheet of the memorization open, from Settings, and after ending the app.
- Android: start from a shortcut, open a screen, go home and tap the icon: that screen is still there. Reopened from
  the recent apps, the app does not follow the shortcut a second time.
- Read a page of the khatma and leave at once: the label names the next page.
- Replay the tour on a phone, from «المساعدة وعن التطبيق»: Back on its first page returns to Settings. On a first
  launch it does nothing there.
- Close the app in the memorization, then open a link without a mode: the page is readable, no word hidden.
