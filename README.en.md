![Ay wa Bayan](docs/store/feature.jpg)

# Ay wa Bayan · آي وبيان

[العربية](README.md) · English

Read the Quran, explore tafsir and review what you’ve memorized on the web, Android and iOS. The app has an Arabic interface and opens where you left off.

[Download Android 1.0.0 (APK)](https://github.com/haithamassoli/quran/releases/download/v1.0.0/AyWaBayan-1.0.0-1.apk) · [Store artwork and copy](docs/store/README.md) · [Android releases](docs/android-release.md)

## Screenshots

<table>
  <tr>
    <th colspan="2">Android · Samsung Galaxy S23</th>
    <th colspan="2">iOS · iPhone simulator</th>
  </tr>
  <tr>
    <td width="25%"><img src="docs/screenshots/android-reader.png" alt="Surah Al-Kahf with the page slider below the text"></td>
    <td width="25%"><img src="docs/screenshots/android-index.png" alt="Surah index with page numbers and juz boundaries"></td>
    <td width="25%"><img src="docs/screenshots/ios-modes.png" alt="Menu showing reading, tafsir and memorization modes"></td>
    <td width="25%"><img src="docs/screenshots/ios-memorization.png" alt="Memorization practice with the first three verses on the page revealed and the rest hidden"></td>
  </tr>
  <tr align="center">
    <td>Reader</td>
    <td>Surah index</td>
    <td>Reading modes</td>
    <td>Memorization</td>
  </tr>
</table>

## Using the app

- **Read and search** — Jump to a surah, juz or page, search for a phrase from a verse and bookmark passages to revisit.
- **Explore tafsir** — Long-press a verse number and choose «المكتبة» to read its commentary, or switch to tafsir mode to read along with a book of your choice.
- **Practice from memory** — Hide the text and reveal it one word or verse at a time. Tap a blank for a two-second hint or double-tap to mark a word for later review.

## Books and recitation

Android 1.0.0 includes 604 pages and six offline commentaries (Al-Mukhtasar, Al-Muyassar,
Al-Sa‘di, Al-Baghawi, Ibn Kathir and Al-Tabari). Current Android and iOS builds ship with
Al-Mukhtasar alone. The other five are among the
[34 books available on demand](shared/core/src/commonMain/kotlin/study/DownloadableTafsirs.kt) from Wahy,
including works on grammar, vocabulary, recitation and occasions of revelation.
The [Arabic guide](README.md) lists every title.

On Android and iOS, tap the microphone in memorization mode. Start anywhere to follow the recitation
across pages or select a passage on the current page. Swipe over hidden words for a two-second hint.
Tap the ayah number to keep it visible or hide it again.
[Tilawa](https://github.com/yazinsai/tilawa) 2.4.0 with v3 Lite downloads about 34 MB on first use.
It runs on device with telemetry and recording disabled. Review flagged words and similar ayahs
at the end. The model can miss mistakes or flag correct words. Consult a teacher for tajwid.

## Contributing

Android and iOS share application logic through Kotlin Multiplatform and a user interface built with Compose Multiplatform.

Both builds require JDK 21 and Android SDK Platform 37. For iOS, you’ll also need a Mac with Xcode 27.

- **Web** — With Node.js 26 and pnpm 12, run `pnpm install` and `pnpm dev`. The server reads the pack at runtime. The surah index remains available without it.
- **Android** — Run `./gradlew :apps:android:assembleDebug` from the repository root.
- **iOS** — Open `apps/ios/iosApp.xcodeproj` in Xcode and run the `iosApp` scheme.

**A fresh checkout builds and launches with a missing data message.** [Download the data pack](https://github.com/haithamassoli/quran/releases/download/data-2026-12-13/quran-pack.zip) and extract it into `build/quran-pack/` before building the app. See the [development guide](DEVELOPMENT.md) for setup, tests and project structure.

## Content sources

The app uses [data from Surah and Ayah](tools/quran-data/README.md) with permission from their owners.

A code license has yet to be selected. Content, fonts and models retain their respective rights.
