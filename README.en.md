# Ay wa Bayan · آي وبيان

[العربية](README.md) · English

Read the Quran, explore tafsir and review what you’ve memorized on the web, Android and iOS. The app has an Arabic interface and opens where you left off.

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

## Contributing

Android and iOS share application logic through Kotlin Multiplatform and a user interface built with Compose Multiplatform.

Both builds require JDK 21 and Android SDK Platform 37. For iOS, you’ll also need a Mac with Xcode 27.

- **Web** — With Node.js 26 and pnpm 12, run `pnpm install` and `pnpm dev`. The server reads the pack at runtime. The surah index remains available without it.
- **Android** — Run `./gradlew :apps:android:assembleDebug` from the repository root.
- **iOS** — Open `apps/ios/iosApp.xcodeproj` in Xcode and run the `iosApp` scheme.

**A fresh checkout builds and launches with a missing data message.** Reading requires a local [data pack](tools/quran-data/README.md). See the [development guide](DEVELOPMENT.md) for setup, tests and project structure.

## Code and content rights

The code does not yet have a licence. Only the permissions in GitHub’s terms of service apply.

The app uses material from Surah and Ayah with permission from the owners. The data pack is excluded from this repository. The screenshots grant no rights to reuse or redistribute the material shown. See [content and licensing](DEVELOPMENT.md#content-and-licensing).
