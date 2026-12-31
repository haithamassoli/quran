---
paths:
  - "shared/core/src/commonMain/kotlin/links/*.kt"
  - "shared/ui/src/commonMain/kotlin/navigation/{AppShortcuts,AyWaBayanNavDisplay}.kt"
  - "shared/ui/src/commonMain/kotlin/reader/ReaderShortcuts.kt"
  - "apps/android/src/main/kotlin/com/haithamassoli/aywabayan/shortcuts/LinkActivity.kt"
  - "apps/android/src/main/AndroidManifest.xml"
  - "apps/ios/iosApp/{AyWaBayanApp,PhoneSceneDelegate}.swift"
  - "apps/web/src/lib/address.ts"
  - "apps/web/src/lib/quran/links.ts"
  - "apps/web/src/app/{surah,page,juz,hizb,.well-known}/**"
  - "apps/web/src/app/place-page.tsx"
  - "apps/web/src/reader/{boot.tsx,entries.ts}"
  - "apps/web/public/sw.js"
---

# Links

One address names a place in the mushaf on the web and in the apps, under `https://quran.assoli.site`. A link shows
its place and never acts: no sound, no microphone, none of the reader's choices changed. The page it opens counts as
read like any other: it becomes the last page and enters the reading history.

## Addresses

| Address | Opens |
| --- | --- |
| `/surah/2` | the page the surah starts on |
| `/surah/2/255`, `/surah/2/255-257` | the ayah or the ayahs, tinted until a tap or a page turn |
| `/page/50`, `/juz/30`, `/hizb/59` | the page, or the one the juz or the hizb starts on |

| Query | Adds |
| --- | --- |
| `mode=reading` | the mode, for this visit: also `tajweed`, `text`, `tafsir`, `practice`, `listening` |
| `tafsir=saadi` | the ayah's tafsir in that book, by its slug; also `irab`, `nozool` |
| `word=2` | the word study on that word; one ayah only, not a range |
| `reciter=alafasy` | that voice, with `mode=listening`; saved only once the reader plays it |

- `mode=listening` waits, paused, on the ayah. It and `mode=practice` leave out `word` and `tafsir`. In the other
  modes the word wins over the tafsir.
- `mode=tafsir` with `tafsir=`: the web reads the whole page in that book. The apps open the ayah's tafsir over their
  tafsir mode, whose books stay the reader's.
- The apps offer to download a book that is not on the device. Without an ayah they leave `tafsir` out.
- A query that is unknown or out of range is left out, and the place still opens, so that an older app can open a
  newer link.
- An address outside the mushaf (`/surah/115`, `/page/605`, `/surah/2/287`) is a 404 on the web. The apps hand it to
  the browser.
- Old forms still open: `/#ayah-2255`, `/#page-50`, `/surah/2#page-50`. The web rewrites them to today's. Android
  leaves those on `/` to the browser, iOS opens them in the app.

The grammar is written twice, in `shared/core` and in [address.ts](../../apps/web/src/lib/address.ts), which loads
before the Kotlin code. `address.test.ts` compares them. The first script of the page and the service worker know the
paths too: a new kind of place has to reach all four, Android's manifest and Apple's file under `/.well-known`.

## In the apps

- A link closes the screens and sheets over the reader, and ends the memorization unless that is what it asks for. One
  to the listening mode closes no screen: it opens over the one in front, and the mushaf stays on its page.
- Leaving a memorization or a listening screen that a link opened returns to the reader's own mode, on the web too.
- On a first launch the place shows first and the tour waits for the next one.
- Android opens links in the app by itself only in the release build, whose certificate the site names. iOS needs a
  signed build, and a change of the site's file takes up to a day to reach a device.

## Opening a link in a debug build

Android, straight to the app. Keep both pairs of quotes: without the inner ones the device's shell cuts the address at
its first `&`.

```sh
adb shell "am start -a android.intent.action.VIEW \
  -n com.haithamassoli.aywabayan.debug/com.haithamassoli.aywabayan.shortcuts.LinkActivity \
  -d 'https://quran.assoli.site/surah/2/255?mode=tafsir&tafsir=saadi'"
```

To have links tapped in other apps open the debug build too:

```sh
adb shell pm set-app-links --package com.haithamassoli.aywabayan.debug 2 quran.assoli.site
adb shell pm set-app-links-user-selection --user 0 \
  --package com.haithamassoli.aywabayan.debug true quran.assoli.site
```

iOS simulator, with the whole address percent-encoded. It takes the way of the widgets' links, which joins that of a
real link before anything opens:

```sh
xcrun simctl openurl <UDID> "aywabayan://open?link=https%3A%2F%2Fquran.assoli.site%2Fsurah%2F2%2F255%3Fmode%3Dtafsir"
```

`link=` also takes the id of a shortcut: `search`, `wird`, `khatma`, `daily` («حفظي»), `listen` or `bookmark`. The
store's copy of the app answers to `aywabayan://` as well: with both on one simulator, look which one opened.

## The web's own address

- It follows the reader. A page turn replaces it; a place chosen in the index or the search adds a step that Back
  returns from.
- In a long run of quick turns it follows a second behind: Safari and Firefox refuse a page that writes its address too
  often.
- It carries the mode unless that is plain reading, so that a copied address opens the same view.
- A reload is the same visit going on, not a link: it ends no session but a portion of «حفظي», whose grades stay.

## Check

- A link with the app running and a screen, a sheet or the search open, and again after ending the app.
- After a link with a `mode`, end the app and launch it: the reader's own mode is back.
- A link while a recitation, the automatic scroll or the memorization runs.
- `/surah/2/255` in the text mushaf with «عمودية»: the ayah is in sight, not only its page.
