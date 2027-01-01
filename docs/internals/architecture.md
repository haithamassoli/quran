---
paths:
  - "{settings,build}.gradle.kts"
  - "build-logic/**"
  - "shared/{core,data,ui}/build.gradle.kts"
  - "pnpm-workspace.yaml"
  - "shared/data/src/*/kotlin/{di,pack}/**"
  - "shared/ui/src/*/kotlin/pack/Pack*.kt"
  - "shared/ui/src/*/kotlin/app/**"
  - "apps/web/src/reader/pack.ts"
---

# Architecture

```
shared/core      Kotlin, no platform APIs: the rules of every feature     → Android, iOS, web
shared/data      databases, settings, files, downloads, the network       → Android, iOS
shared/ui        the Compose Multiplatform interface                      → Android, iOS
apps/android     the Android app: activity, services, widgets, the car
apps/ios         the Xcode project: links shared/ui as the static framework `Shared`; widgets, CarPlay
apps/web         Next.js, with its own interface and storage; packages/ui holds its shadcn components
packages/backend the server of the accounts, on Convex
tools            the builder of the data pack, checks, release scripts, measurements
```

`shared/core` is the only code all three apps share. The web app gets it as the pnpm package `@aywabayan/core`,
compiled to JavaScript ([kotlin-to-web.md](kotlin-to-web.md)). So a rule that must be the same everywhere (what counts
as today's portion, how two devices are merged, which ayahs a search finds) belongs there, with its test, and not in
`shared/data` or in TypeScript. Some rules exist twice all the same, because they sit on platform code: a comment in
each copy names the other one, and both change together (`reader/Teacher.kt` and `practice/teacher.ts`).

Two workspaces lie over the same tree: a Gradle build (`shared/*`, `apps/android`, `apps/benchmark`, `build-logic`)
and a pnpm workspace (`apps/web`, `packages/*`, `shared/core`). `shared/core` belongs to both, which is why the web
build needs a JDK and the Android SDK.

## The data pack

Every Quran text, page image and font comes from the pack that `tools/quran-data` builds into `build/quran-pack`:
`quran-core.db` (pages, ayahs, index), `quran-study.db` (word study, tafsirs), the line images of the 604 pages, the
ornaments and the fonts. Android carries it in its assets and copies the databases out at the first start, because
SQLite cannot open a file inside an APK; iOS reads them in the app bundle; the web server reads them through
`/api/mushaf` and never serves the files themselves.

Android opens the app once the core database is there and copies the study one behind it. So a read of
`quran-study.db` may wait for seconds, or without end on a full disk: a screen that needs one shows `StudyLoading`
meanwhile, and nothing that could do without it may wait for it.

The pack is never in Git, and a build without one must still work: the apps then say that the pack is missing. What
the reader makes (bookmarks, notes, records, settings) is never in the pack. It is in Room and DataStore on the
phones, and in `localStorage` and IndexedDB in the browser.

## Kotlin packages

- The source folders leave out the root package that all files of a module share, as Kotlin recommends for
  multiplatform projects: `shared/ui/src/commonMain/kotlin/reader/ReaderScreen.kt` is in
  `com.haithamassoli.aywabayan.ui.reader`.
- A feature has the same package name in `core`, `data` and `ui`. The [glossary](glossary.md) has the names that the
  screens do not give away.
- What several features use goes into `designsystem`, not into the first feature that needed it. `bookmarks`, `saved`,
  `annotations` and `similar` are the exceptions: the reader, the index and the study sheets show the same marks and
  use their rows and dialogs.
- `study` holds what its sheets share and wires them up. Its packages `panel`, `actions` and `tafsir` do not import
  each other.
- `shared/core/.../js` is the facade for the web, not a place for logic.
- Android and the JVM share the files of the tafsirs through `shared/data/src/jvmAndAndroidMain`, which
  `shared/data/build.gradle.kts` adds to both. iOS has its own version, and the same contract tests cover the two.

The JVM target exists for the tests: they read the real pack and run without an emulator.
