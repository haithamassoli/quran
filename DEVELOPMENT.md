# Development guide

[آي وبيان](README.md) · [Ay wa Bayan](README.en.md)

## Architecture

```
                       shared/core
              pure Kotlin, no platform APIs
     targets: android, iosArm64, iosSimulatorArm64, jvm, js
                 |                           |
     Kotlin (android, ios)              Kotlin/JS
                 |                           |
                 v                           v
           shared/data             @aywabayan/core (pnpm package)
   Room 3 + bundled SQLite,       ES modules + .d.mts, generated
   DataStore, Koin, read-only        into shared/core/build
   pack databases and their                  |
   installer (kotlinx-serialization)         |
                 |                           |
                 v                           |
            shared/ui                        |
    Compose Multiplatform UI,                |
          Navigation 3                       |
          |             |                    |
          v             v                    v
   apps/android      apps/ios            apps/web
   Android app       Xcode project,      Next.js 16 App Router,
          ^          links the static    uses packages/ui
          |          framework "Shared"
          |             ^
          +------+------+
                 |
   data pack: build/quran-pack/quran-data
   built by tools/quran-data,
   bundled as APK assets / into the app bundle
```

`shared/core` is the only code all three apps have in common. `shared/data` and `shared/ui` are shared by Android and iOS. The web app has its own UI and its own data access.

### The data pack

All three apps read the mushaf from a data pack: two read-only SQLite databases (`quran-core.db` with the pages, ayahs and index, `quran-study.db` with the word study and tafsirs), the line images of the 604 pages, the ornament bitmaps and the fonts. `tools/quran-data/build_data.py` builds it from material of the Surah and Ayah apps, used with their owners' permission.

The builder writes the pack to `build/quran-pack/quran-data/`. The Android build adds that folder to the APK assets and an Xcode build phase copies it into the iOS app bundle. At first start the Android app copies the two databases into app storage (SQLite cannot open a file inside the APK); iOS opens them in the bundle. Builds without a pack still work: the app then says that its data pack is missing. See [tools/quran-data/README.md](tools/quran-data/README.md) for the inputs, the checks and the pack layout.

## Repository layout

```
settings.gradle.kts, build.gradle.kts,
gradle.properties, gradlew, gradle/     Gradle root, version catalog in gradle/libs.versions.toml
build-logic/                            Gradle convention plugins
shared/core/                            Kotlin domain logic; also the pnpm package @aywabayan/core
shared/data/                            Room 3 database, DataStore, Koin modules, data pack installer and
                                        read-only pack repositories
shared/ui/                              Compose Multiplatform UI for Android and iOS
apps/android/                           Android application (Gradle project :apps:android)
apps/benchmark/                         Android Macrobenchmarks of the app (Gradle project :apps:benchmark)
apps/ios/                               iosApp.xcodeproj, scheme iosApp; Swift unit tests in iosAppTests/
apps/web/                               Next.js web app
packages/ui/                            React components (shadcn) for the web app
packages/backend/                       the server of the accounts and the sync, on Convex (docs/sync.md)
packages/typescript-config/             shared tsconfig files
tools/quran-data/                       data pack builder (Python) and the frozen SQL schemas of the pack,
                                        which the shared/data JVM tests use too
tools/prayer-cities/                    makes the list of cities of the prayer times (Python)
tools/link-cards/                       draws the words of the link cards' titles as outlines (Python)
tools/release_android.py                signs and checks an Android release (docs/android-release.md)
tools/check-public-files.sh             checks file sizes in the index (CI, pre-commit)
tools/check-rtl.sh                      the right-to-left rules a pattern can recognise (CI, pre-commit)
tools/changes.mjs, check-changed.mjs    which CI jobs and local checks a change affects (pnpm check:changed)
tools/perf/                             local performance measurements, before and after a change
AGENTS.md, CLAUDE.md, docs/,
.agents/skills/                         guide, topic docs and skills for coding agents
package.json, pnpm-workspace.yaml,
turbo.json, biome.json                  pnpm workspace root
config/                                 settings of detekt and Android Lint, a Biome rule of our own
.github/                                CI, the deployment of the web app, the Android release
renovate.json, lefthook.yml             dependency updates, git hooks
```

The repository is two workspaces laid over the same tree: a Gradle build (`shared/*`, `apps/android`, `apps/benchmark`, `build-logic`) and a pnpm workspace (`apps/web`, `packages/*`, `shared/core`). `shared/core` belongs to both.

### Kotlin packages

The source folders of `shared/*` leave out the root package that every file of the module shares, as the [Kotlin coding conventions](https://kotlinlang.org/docs/coding-conventions.html#directory-structure) recommend for multiplatform projects: `shared/ui/src/commonMain/kotlin/reader/ReaderScreen.kt` is in package `com.haithamassoli.aywabayan.ui.reader`.

```
shared/core     (root)          AyahKey, Surahs, SurahInfo, RevelationPlace
                mushaf, study   mushaf pages, index and painted frames; word study and the
                                catalog of the tafsirs (study.quranpedia reads some of them)
                text, search    Arabic normalisation and digits; surah and Quran text search,
                                similar passages
                tafsirsearch    the search inside the tafsirs: index, query, dictionary, topics
                listening, practice
                                shuffle, sky and steps of the listening mode; reciters, review
                                and checks of a recitation
                hifz, wird      the records of memorization and of the daily portion, their rules
                backup, sync    the backup file; merging a reader's devices (docs/sync.md)
                links, settings the addresses of the site; the search of Settings
                util            LruMap, ceilDiv
                js              the facade exported to TypeScript (jsMain only)
shared/data     mushaf, study, search, tafsirsearch
                                read-only pack repositories, the downloaded tafsirs, their indexes
                bookmarks, saved, annotations, history, hifz, wird, settings
                                the user's data: Room and DataStore repositories
                account, backup the account and its sync; the user's data in a file
                listening       the recitations, streamed and downloaded, and their timings
                network, update HTTP client of the downloads; the App Store's newest version
                pack, db, sqlite, di
shared/ui       app             App, the pack gate, Koin, the iOS entry point
                navigation      routes, the nav display and the shortcuts into the app
                designsystem    theme, and the components and formatting the features share
                pack            fonts and images of the data pack
                index, bookmarks, saved, downloads, settings, account, backup, tour
                search          the reader's search: pages, surahs, ajza', ayahs, quarters,
                                topics and tafsirs
                reader          the mushaf pager and its bars, memorization and recitation;
                                reader.rendering draws and hit-tests a page
                listening       the listening mode, its player, the car and the player's widgets
                hifz, wird      the screens of memorization and of the daily portion
                reminders, widgets
                                prayer times, adhan and adhkar; what the reading widgets show
                annotations, similar
                                highlights and notes in the tafsirs; cards of similar passages
                study           the study sheets: panel (word, ayah, page, surah),
                                actions (the ayah long-press sheet), share (the page that
                                shares an ayah), tafsir (the tafsir sheet, manager, picker,
                                the reader's tafsir mode and text mushaf)
```

Android and JVM share the tafsir file implementation in `shared/data/src/jvmAndAndroidMain` and its contract tests in `shared/data/src/jvmAndAndroidTest`. Both targets include these directories through `shared/data/build.gradle.kts`. iOS uses its own file implementation.

Code that several features use belongs in `designsystem`, not in whichever feature needed it first. `bookmarks`, `saved`, `annotations` and `similar` are the exceptions: the reader, the index and the study sheets show the same marks and similar passages, so they use their rows, dialogs and helpers. The root of `study` holds what its sheets share (the sheet components, the study text parser, `StudySession`) and wires them up (`StudySheets`, `studyModule`); `panel`, `actions` and `tafsir` do not import each other.

## Prerequisites

| Tool | Version | Needed for |
| --- | --- | --- |
| JDK | 21 | Everything that runs Gradle, including the web build |
| Android SDK | platform 37.2 | Android, and any Gradle invocation (Gradle configures the Android projects every time) |
| Xcode | 27 | iOS |
| Python | 3.11 or newer, with Pillow | Building the data pack |
| Node.js | 26 (exact version in `.node-version`) | Web |
| pnpm | 12 (exact version in `packageManager` in `package.json`) | Web |

Notes:

- Gradle runs through the wrapper (`./gradlew`), so no Gradle installation is needed.
- Point Gradle at the Android SDK with the `ANDROID_HOME` environment variable or a `local.properties` file containing `sdk.dir=/path/to/sdk`.
- Corepack reads the `packageManager` field and provides the pinned pnpm. Node.js no longer ships Corepack, so install it first: `npm install -g corepack && corepack enable`. Installing pnpm 12 any other way works too.
- The web app cannot be built with Node.js alone. It imports `@aywabayan/core`, which Gradle compiles from Kotlin, so a JDK and an Android SDK are required as well.

## Quick start

### Web

```sh
pnpm install
pnpm dev       # compiles @aywabayan/core with Gradle first, then serves http://localhost:3000
```

The Next.js server needs Node.js 26 with `node:sqlite`. For production run `pnpm build` then
`pnpm --filter @aywabayan/web start`. Mount the pack read-only on the application server,
outside the public web root. Point `QURAN_PACK_DIR` at its absolute path, either the directory containing
`quran-data` or that directory itself. The default is the checkout's `build/quran-pack/quran-data`.
Restart the process after switching packs. The server returns only reader resources through
`/api/mushaf` and never serves the SQLite files. A deployment without the mount shows the missing-pack
message, searchable surah index and surah metadata. Keep the pack out of PRs and out of build artifacts,
except the Vercel build below, which bundles the two databases.

Readers' accounts are optional: `NEXT_PUBLIC_CONVEX_URL` and `NEXT_PUBLIC_CONVEX_SITE_URL`, read at build time, name their
server ([docs/sync.md](docs/sync.md)). Without both, the site shows no account and asks nothing of any server for one. In
development put them in the git-ignored `apps/web/.env.local`, as `apps/web/.env.example` shows, and use port 3000: a
sign-in only comes back to the `SITE_URL` of the deployment.

The search inside the tafsirs needs an index made from the pack. Write it once after you build or download a pack, and
again after a change to `tafsirsearch` in `shared/core` or to the dictionary and the topics in
`shared/ui/src/commonMain/composeResources/files/search`:

```sh
pnpm --filter @aywabayan/web tafsir-index   # about 17 MB and half a minute, in quran-data/tafsir-search
```

It reads the same `QURAN_PACK_DIR` and needs `@aywabayan/core` built (`pnpm dev` and `pnpm build` do that). Restart the
server after it. Without the index, or with one from another version of the engine or another pack, everything else
works and the search says that the six books and the topics are not available. The phones do not get this folder.

Use HTTPS for the microphone, wake lock and optional offline download. The download stores a copy
of the reader, pages, fonts and search index in this browser, in a cache whose name stays across versions
so that an older copy still opens offline. When an older copy cannot serve what the reader gained, raise
`shellVersion` in `apps/web/src/reader/offline.tsx`: «تنزيل» then fetches the shell and the code again and
skips the pages already kept. Only an incompatible page format needs another cache name, changed together in
`apps/web/public/sw.js`, `apps/web/src/reader/data.ts` and `apps/web/src/reader/boot.tsx`. An installed copy
keeps its pages until it is removed and downloaded again. Downloaded commentaries
use IndexedDB separately, and so do their search indexes, which a worker builds in the browser. The six server books, study panels and word audio require a connection.
The recitation picker loads Tilawa on demand, with its evidence recording and telemetry disabled; the page itself
records the take, in memory, for the review. The model is downloaded after microphone permission. Keep ONNX Runtime
Web aligned with the Tilawa WASM release.

#### Recitation models

The three apps download Tilawa's models, its reference and (the web only) ONNX Runtime from our own copy, at
`TILAWA_ASSET_BASE` in `shared/core`. That is the folder `tilawa/v3/` of the R2 bucket `aywabayan-models`, behind the
domain `models.assoli.site`. The bucket lets every origin read it (CORS), which the web app needs.

Installed apps keep asking for these addresses, so never change or delete a file there: a new version of a file gets
a new path, and a new generation of models a new folder and a new `TILAWA_ASSET_BASE`. Before you raise `@tilawa/core`,
`tilawa` in the Gradle catalog or `onnxruntime-web`, upload what the new version asks for.
`apps/web/src/reader/practice/tilawa-assets.test.ts` lists the files and fails when that list changes. Take the models
from Tilawa's [releases](https://github.com/yazinsai/tilawa/releases) (`models-v3`), the reference from `assets/` of
`@tilawa/core`, and the runtime from `dist/` of `onnxruntime-web`; keep the licence files beside them. For each file:

```sh
npx wrangler r2 object put aywabayan-models/tilawa/v3/<path> --remote --file <file> \
  --content-type <type> --cache-control 'public, max-age=31536000, immutable'
```

`.mjs` files need the type `text/javascript` and `.wasm` files `application/wasm`. Then start a recitation in a browser
without the models and look at its requests: the web SDK goes on without the word verifier when that is missing, and
says nothing.

#### Deploying to Vercel

The site runs on Vercel as the project `aywabayan`. Vercel cannot build it: `@aywabayan/core` needs Gradle,
a JDK and the Android SDK. `.github/workflows/deploy-web.yml` builds it on GitHub Actions with
`vercel build` and uploads the result as one archive with `vercel deploy --prebuilt --archive=tgz`. Pushes to
`main` deploy production; pull requests from this repository get a preview. Git deployments are off in
`apps/web/vercel.json`.

A Vercel function has no pack mount and a size limit, so the pack is split:

- The two databases go into the function of `/api/mushaf`, and `quran-core.db` alone into the ones of the pictures of
  links and the ayah pages. The workflow downloads them from the release named
  by `PACK_RELEASE`, writes the index of the tafsirs beside them (`tafsir-index`) and builds with
  `QURAN_PACK_BUNDLE=1` (`outputFileTracingIncludes` in `next.config.ts`).
  Such a build also writes the catalog (`/api/mushaf/catalog`) and the data of the 604 pages (`/api/mushaf/page/…`),
  which every visit waits for, the addresses of the pages themselves (`/page/…`), which the reader keeps while it is
  read, the tafsir that the sheet of an ayah quotes (`/api/mushaf/tafsir/1/…`), the texts that some features need from
  the whole mushaf (`/api/mushaf/texts/…`) and those of the share page (`/api/share/…`), so that none of them depends
  on a function having started. It writes the painted frames of «السمة» (`/api/mushaf/frames/…`) as well, painted from
  the ornaments at `QURAN_ASSETS_URL`, and fails when it cannot read them.
- The line images, ornaments and fonts are in the R2 bucket `aywabayan-pack`, one folder per pack release.
  `QURAN_ASSETS_URL`, a Vercel environment variable, points at that folder. `next.config.ts` rewrites
  `/api/mushaf/{lines,ornaments,fonts}/…` to it, so pages, the stylesheet and the offline copy keep their
  same-origin URLs. Vercel's CDN caches the responses.

`NEXT_PUBLIC_CONVEX_URL` and `NEXT_PUBLIC_CONVEX_SITE_URL`, Vercel environment variables too, name the server of the
accounts. A preview has another address than the server's `SITE_URL`, so nobody can sign in there.

The workflow needs the secret `VERCEL_TOKEN` and the variables `VERCEL_ORG_ID` and `VERCEL_PROJECT_ID`.

For a new pack release, upload its images with an R2 token limited to the bucket (an rclone remote `r2`
of type `s3`, provider `Cloudflare`, on the account's R2 endpoint). Then update both places; the workflow
checks that they match:

```sh
rclone copy build/quran-pack/quran-data r2:aywabayan-pack/<release> \
  --include '/lines/**' --include '/ornaments/**' --include '/fonts/**' \
  --header-upload 'Cache-Control: public, max-age=86400, s-maxage=604800, stale-while-revalidate=3600'
vercel env add QURAN_ASSETS_URL --environment production --value <public URL>/<release> --no-sensitive --force
vercel env add QURAN_ASSETS_URL --environment preview --value <public URL>/<release> --no-sensitive --force
```

Then set `PACK_RELEASE` and `PACK_SHA256` in the workflow. `ci.yml` has the same two, `android-release.yml` the
address and checksum of the pack, and both READMEs and [docs/android-release.md](docs/android-release.md) a link to it.
Without `QURAN_ASSETS_URL` and `QURAN_PACK_BUNDLE`, the build reads the pack from disk as described above.

### Data pack

Build the data pack first. It needs Python 3.11 or newer with Pillow, and the local, git-ignored source folders described in [tools/quran-data/README.md](tools/quran-data/README.md):

```sh
python3 -I tools/quran-data/build_data.py     # writes build/quran-pack/quran-data
```

Without a pack the apps still build, and then report the pack as missing.

`-Paywabayan.packDir=<dir containing quran-data/>` points Gradle at a pack elsewhere, for example the one of the main checkout when building from a git worktree. It defaults to `build/quran-pack` and is used by the Android asset packing and by the `shared/data` JVM tests. The `QURAN_PACK_DIR` environment variable names the `quran-data` folder itself; it overrides the property for the `shared/data` JVM tests and the JVM app, not for the APK, and Xcode reads it too (from the environment or a build setting). The real-pack tests skip themselves when the default folder holds no pack, as in CI, and fail when a pack named with either setting is not there. The page-load timing on the pack is not among them: `:shared:data:jvmPackTiming` runs it by hand ([tools/perf/README.md](tools/perf/README.md)).

#### Downloadable tafsirs

All three apps offer 46 additional books alongside the six in the pack. The list is local. When the reader chooses one of the first 29, the app requests its 114 surahs from [Wahy](https://web.wahy.net/mushaf) over HTTPS and stores it for offline reading. No account or reading position is sent. The [Wahy catalog](https://web.wahy.net/api/catalog) supplies the source IDs in `DownloadableTafsirs`. Append new entries to keep the existing local IDs stable. Sizes are approximate installed sizes, and coverage counts include explicit ayah ranges.

The other 17 come from [Quranpedia](https://quranpedia.net/dumps), whose licence lets apps include its books and asks for a link where possible. Each is one gzip file of the printed pages every ayah is on, up to 180 MB, which the app or the browser downloads straight from there and turns into passages on the device. `shared/core/.../study/quranpedia` does that for all three apps; its `QuranpediaBook` holds what an edition needs (where the text starts and ends, how it marks footnotes and passages), and the introductions, indexes and running heads of the printed volumes are left out. Footnotes stay, at the end of their passage. Quranpedia keeps correcting its books, so a download is accepted from 95% of the recorded coverage. A dropped download on a phone goes on where it stopped. To add a book, download its dump, choose its `QuranpediaBook`, and compare the passages with the printed text: the editions differ more than their format suggests.

Each book is a private `<slug>.db`. Its `tafsir_meta(slug, name_ar, author_ar)` identifies it and `tafsir(ayah_key, text)` exposes one row per covered ayah. The importer stores shared passages once and maps only the ranges supplied by the source. A direct entry takes precedence. Some books cover selected ayahs or surahs only. A failed request or a download below the catalog's recorded coverage cannot replace an installed book.

For development, a bundled database takes precedence over the network for that book. The JVM uses only local files. To provide these optional copies, point the build at a folder of `<slug>.db` files.

| Platform | Setting |
| --- | --- |
| Android | `./gradlew :apps:android:installDebug -Paywabayan.tafsirsDir=build/downloadable-tafsirs` (assets `downloadable-tafsirs/`) |
| iOS | `QURAN_TAFSIRS_DIR=build/downloadable-tafsirs` in the environment or as a build setting (bundle folder `downloadable-tafsirs/`) |
| JVM | `QURAN_TAFSIRS_DIR` system property or environment variable; default `~/.quran/downloadable-tafsirs` |

Both sources write a temporary file. Installation checks SQLite integrity (`quick_check`), the read schema and the book's slug before renaming it into place. Tests use synthetic responses and databases and need no network or book files.

#### Reciters

All three apps offer 169 recitations, 161 of Hafs and eight of Warsh, listed in `shared/core/.../practice/Reciters.kt`. Thirteen play one [EveryAyah](https://everyayah.com/data/) file per ayah. The others play the whole-surah files of the [Wahy catalog](https://web.wahy.net/api/catalog) or of [MP3Quran](https://www.mp3quran.net/api), whose reciters of Hafs are all here but the three `Reciters.kt` names, cut at each ayah by the timings the app requests from `web.wahy.net/api/verse-timing/<id>/<surah>` (or `api/timing/<id>/<surah>` for quran.com recordings, `mp3quran.net/api/v3/ayat_timing` for MP3Quran's files) and keeps under `recitations/timing/`; the browser asks for them through `/api/recitation/timing` of our server and keeps them in Cache Storage. Timings fit only the file they were made for, so never pair one source's times with another's file. The recitations of Warsh are timed by its own count of 6,214 ayahs, which `AyahNumbering.kt` moves to the 6,236 of the mushaf: an ayah that begins inside one of Warsh is heard with the ayah before it. A reciter was left out when its files or timings did not cover all 114 surahs and every ayah of its count; up to three ayahs of a surah without a time of their own are heard with the ayah before them. Before adding one, compare the length of each file with the end of its timings, and its ayahs with how long other reciters take for them: a source may serve another file than the one it timed. Add new reciters in the order of their names, keep the ids: they are saved as the reader's choice and name the download folders. Sizes are measured from the files and shown before a download.

### Android

```sh
./gradlew :apps:android:assembleDebug     # APK in apps/android/build/outputs/apk/debug/
./gradlew :apps:android:installDebug      # install on a connected device or emulator
```

Or open the repository root in Android Studio and run the Android app from there.

#### Build types next to the store copy

Only release carries the store's application ID. The other build types install as separate apps, each with its own
data, name and icon colour, so a developer keeps the copy from Google Play or GitHub on the same phone. Their
reminders are scheduled separately too: turn them off in a development copy, or the adhan sounds twice.

| Build type | Application ID | Name under the icon | Icon | For |
| --- | --- | --- | --- | --- |
| `release` | `com.haithamassoli.aywabayan` | آي وبيان | green | Google Play and GitHub ([Android release](docs/android-release.md)) |
| `debug` | `com.haithamassoli.aywabayan.debug` | آي وبيان (تطوير) | orange | Development: `installDebug` |
| `beta` | `com.haithamassoli.aywabayan.beta` | آي وبيان (تجريبي) | blue | Release code (R8, baseline profile, not debuggable) signed with the debug key: `installBeta` before a release |
| `benchmarkRelease`, `nonMinifiedRelease` | `com.haithamassoli.aywabayan.perf` | آي وبيان (قياس) | grey | The benchmarks and the baseline profile generator (below) |

The names and colours are resources in `apps/android/src/debug/res`, `src/beta/res` and `src/perf/res`.

#### Measuring performance

`apps/benchmark` holds Macrobenchmarks of the app: cold start (time to initial and to full display; the app reports
itself fully drawn once the first page has its images), and the frame times of turning pages fast, scrubbing the
page slider, flinging the index lists, the search results, the tafsir mode and the text mushaf, pinching the text of
the last two, and the first visit to the screens around the page (`ScreensBenchmark`, compiled with the baseline
profile only, as an install from the store is). `StartupBenchmark#coldIntoListening` starts an app that was closed on the listening screen: no line of the
mushaf should decode there. `SearchBenchmark#pageLookup` measures memory after typing 300 in a fresh reader and
waiting for the page result with the keyboard open.
Keep the same saved reader page across builds. The benchmarks measure the `benchmarkRelease`
build type of `apps/android`, which the baseline profile plugin makes from release: same code and R8, signed with
the local debug key, profileable rather than debuggable. They need a device or emulator, Android 12 or newer for the
frame overrun times, and an app built with the data pack; CI only compiles them.

```sh
# Every test, 10 iterations each; results, Perfetto traces and summary.txt in the output folder.
ANDROID_SERIAL=emulator-5554 AYWABAYAN_PACK_DIR=<dir containing quran-data/> \
  tools/perf/android-bench.sh <output folder outside the repository> [PagerBenchmark ...]
```

The script runs `./gradlew :apps:benchmark:connectedBenchmarkReleaseAndroidTest` and keeps the app installed
afterwards. `PERF_ITERATIONS=2` runs fewer iterations, to check the harness rather than measure. The tests drive the
app the way a reader does (docs/feature-map.md), so they leave it on page 300 or so, in the mushaf mode. To compare
two builds, run both on the same device, several times each, and compare medians; numbers from an emulator compare
builds on that emulator, nothing more. The trace sections the app emits are in `shared/ui`'s `traceSection` calls;
keep the names `decodePage`, `stackLines`, `layoutPageTexts` and `rasterInk`, the tests look them up.

The app ships a baseline profile, `apps/android/src/release/generated/baselineProfiles/` (class and method names
only), which the runtime compiles ahead of time on install. `BaselineProfileGenerator` in `apps/benchmark` makes it
by running cold start, page turning, the slider, the index, the search, the tafsir mode, the text mushaf, the
screens around the page, the study of a word, the pages in one list down the screen, «وردي» and «حفظي» on the
`nonMinifiedRelease` build. Generate it again on Android 13 or newer after a change to those paths, and commit the
result (the beta build uses the same files). It needs the pack and leaves the app in the mushaf mode on page 300:

```sh
ANDROID_SERIAL=emulator-5554 ./gradlew :apps:android:generateBaselineProfile \
  -Paywabayan.packDir=<dir containing quran-data/> -Pandroid.injected.androidTest.leaveApksInstalledAfterRun=true
```

### iOS

Open `apps/ios/iosApp.xcodeproj` in Xcode and run the `iosApp` scheme. A build phase of the project runs `./gradlew :shared:ui:embedAndSignAppleFrameworkForXcode`, which compiles the Kotlin code into the static framework `Shared` and hands it to Xcode. A second phase, "Bundle Quran data pack", copies `build/quran-pack/quran-data` into the app bundle when the pack has been built, or the folder named by `QURAN_PACK_DIR`; otherwise it prints a warning.

From the command line, without code signing:

```sh
xcodebuild -project apps/ios/iosApp.xcodeproj -scheme iosApp -configuration Debug \
  -destination 'generic/platform=iOS Simulator' ARCHS=arm64 CODE_SIGNING_ALLOWED=NO build
```

`ARCHS=arm64` is there because a generic simulator destination also asks for an x86_64 build, and the shared modules only have the `iosSimulatorArm64` target.

The Swift code has unit tests in `apps/ios/iosAppTests` (Swift Testing), part of the scheme's test action. The test
bundle has no host app and does not link `Shared`: it compiles the few app and widget files it tests itself, so those
files must not import `Shared` (`ReminderAlert.swift` holds the Kotlin-free part of the reminders for that reason).
To test another file, tick `iosAppTests` under Target Membership in Xcode's File inspector. The tests need a concrete
simulator, by its UDID (a SimPilot lease) or by name:

```sh
xcodebuild -project apps/ios/iosApp.xcodeproj -scheme iosApp -configuration Debug \
  -destination "id=<UDID>" ARCHS=arm64 CODE_SIGNING_ALLOWED=NO test -only-testing:iosAppTests
```

The Debug configuration is a separate app from the App Store one: bundle ID `com.haithamassoli.aywabayan.debug`
(its widgets and App Group follow), the name «آي وبيان (تطوير)» and the orange icon `AppIcon-Debug`, all set in
`apps/ios/Configuration/Config.xcconfig`. It keeps its own data and schedules its own reminders: turn them off in
one copy, or the adhan sounds twice. The first time Xcode signs Debug for a device, automatic signing registers the
new bundle IDs and App Group in the team. Release keeps the store's bundle ID: a Release build that Xcode installs on
a phone, as Product › Profile does, replaces the App Store copy, so profile on a simulator or another device.

## Commands

Web (pnpm, run from the repository root):

| Command | What it does |
| --- | --- |
| `pnpm dev` | Start the web app in development mode |
| `pnpm build` | Build everything in the pnpm workspace through Turborepo; builds `@aywabayan/core` with Gradle first |
| `pnpm typecheck` | TypeScript type check |
| `pnpm test` | Unit tests (Vitest, and the Kotlin/JS tests of `@aywabayan/core`) |
| `pnpm e2e` | Playwright end-to-end tests against the production build, on port 3100 or `PLAYWRIGHT_E2E_PORT` (to run next to another worktree) |
| `pnpm lint` | `biome check .`: formatting and lint, read-only |
| `pnpm format` | `biome check --write .`: apply formatting and safe fixes |
| `pnpm check:changed` | Only the checks the changes of this branch can affect, web, Kotlin, iOS, Python, Swift and workflows, each on one target (`tools/check-changed.mjs`, same rules as CI in `tools/changes.mjs`); `--full` runs what the CI jobs run, `--compact` prints only failures. See [docs/testing.md](docs/testing.md) |
| `pnpm check:deps` | sherif: consistency of dependencies across the workspace |
| `pnpm knip` | knip: unused files, exports and dependencies |

Kotlin (Gradle, run from the repository root):

| Command | What it does |
| --- | --- |
| `./gradlew spotlessCheck` | Check Kotlin formatting (Spotless + ktlint) |
| `./gradlew spotlessApply` | Fix Kotlin formatting |
| `./gradlew detekt` | Static analysis of the Kotlin sources (detekt + Compose rules); findings in a module's `detekt-baseline.xml` are tolerated |
| `./gradlew lint` | Android Lint of the app and of the shared modules' Android and JVM sources; warnings fail too, except those in `lint-baseline.xml` |
| `./gradlew detektBaseline` / `./gradlew updateLintBaseline` | Rewrite the baselines, after fixing old findings or to record the findings of a new check |
| `./gradlew check` | All unit tests (JVM, Android host, JS, iOS simulator; the last one needs macOS), detekt and Android Lint |
| `./gradlew jvmTest jsTest testAndroidHostTest :apps:android:testDebugUnitTest` | The unit tests that run on any OS (the last task is the Android app's own, which the KMP tasks do not reach) |
| `./gradlew iosSimulatorArm64Test` | The iOS simulator tests (macOS only); `-Paywabayan.iosTestDevice=<UDID>` runs them on a simulator that is already booted (a SimPilot lease) instead of letting Gradle boot one |
| `./gradlew :shared:ui:iosSimulatorArm64ReleaseTest` | The same tests with an optimised binary, for timings: see [tools/perf/README.md](tools/perf/README.md) |
| `./gradlew :apps:android:assembleDebug` | Build the Android debug APK |
| `./gradlew :shared:core:jsBrowserProductionLibraryDistribution` | Build the `@aywabayan/core` JavaScript and TypeScript declarations |

Swift, Python and the workflows (tools installed separately; CI pins their versions in `.github/workflows/ci.yml`):

| Command | What it does |
| --- | --- |
| `swiftlint lint --strict` | Lint the Swift code of `apps/ios` with `.swiftlint.yml` |
| `ruff check .` / `ruff format .` | Lint / format the Python code (`tools`) with `ruff.toml`; `uvx ruff@<version> ...` without installing it |
| `actionlint` | Check the GitHub Actions workflows (with shellcheck on their scripts) |
| `zizmor .github` | Security audit of the workflows |

## The Kotlin to TypeScript package

`shared/core` has a Kotlin/JS target configured as a library with ES modules and generated TypeScript declarations (`shared/core/build.gradle.kts`). Building it writes the compiled modules, with `aywabayan-core-kotlin.mjs` in front of them, and copies the package entry, two files written by hand in `shared/core/src/jsMain/entry`, next to it:

```
shared/core/build/dist/js/productionLibrary/aywabayan-core-kotlin.mjs, aywabayan-core-kotlin.d.mts
shared/core/build/dist/js/productionLibrary/aywabayan-core.mjs, aywabayan-core.d.mts
```

`shared/core/package.json` makes that directory a pnpm workspace package named `@aywabayan/core`: its `exports` point at the entry and its `build` script runs the Gradle task. `apps/web` depends on it with `"@aywabayan/core": "workspace:*"`, so Turborepo runs the Gradle build before the web build. Nothing generated is committed.

What JavaScript sees is not the whole Kotlin API. It is the facade in `shared/core/src/jsMain/kotlin/js`, `AyWaBayanCore.kt` and a file for each topic: only declarations marked `@JsExport` are exported, and the facade converts Kotlin types to plain JavaScript ones (arrays instead of `List`, strings instead of enums). On the web side only `apps/web/src/lib/quran.ts` and the files of `apps/web/src/lib/quran/` import the package, and the rest of the app imports from `@/lib/quran`.

A feature of the web app downloads the part of the core it uses. Every Kotlin file becomes a JavaScript module (`kotlin.js.ir.output.granularity` in `gradle.properties`), which a feature gets whole, with all that it imports. Three rules keep the parts small; `apps/web/src/first-load.test.ts` checks the last two:

- What two features share has a Kotlin file of its own, in common code as in the facade. In the file of one of them it brings that feature's code to the other.
- `quran.ts` only re-exports. Code around an exported function goes into the file of its topic in `quran/`.
- A dynamic `import()` names that file. `import("@/lib/quran")` can bring the whole core.

### Adding an exported function

1. Write the logic in common code, under `shared/core/src/commonMain/kotlin/` (package `com.haithamassoli.aywabayan.core`), with a test in `commonTest`. Android and iOS can call it from there.

   ```kotlin
   fun juzOf(surah: Int, ayah: Int): Int? = TODO()
   ```

2. Expose it to JavaScript in the facade, in the file of its topic or a new one. Keep the signature to `Int`, `Double`, `Boolean`, `String`, arrays, nullable versions of these and other exported classes.

   ```kotlin
   /** The juz that contains the ayah, or `null` when there is no such ayah. */
   @JsExport
   fun getJuzOf(surah: Int, ayah: Int): Int? = juzOf(surah, ayah)
   ```

3. Add the name to the export lists of the package entry, `shared/core/src/jsMain/entry/aywabayan-core.mjs` and `aywabayan-core.d.mts`. The package re-exports a fixed list of names from the compiled module; a name missing there does not reach the web app.

4. Rebuild the package. The KDoc comment ends up in the generated `aywabayan-core-kotlin.d.mts` file.

   ```sh
   pnpm --filter @aywabayan/core build
   ```

5. Use it in the web app through `apps/web/src/lib/quran.ts`, or through a file of `quran/` when it needs code around it.

   ```ts
   export { getJuzOf } from "@aywabayan/core";
   ```

## Tooling

| Tool | Why |
| --- | --- |
| Kotlin Multiplatform | One implementation of the domain logic for Android, iOS and the web |
| Compose Multiplatform | One UI code base for Android and iOS |
| Room 3 with bundled SQLite | The same SQLite build on Android and iOS, with FTS5 available for search |
| DataStore | Small key-value settings in common code |
| Koin | Dependency injection that works in common code |
| Gradle convention plugins (`build-logic`) | Module build configuration written once; versions only in `gradle/libs.versions.toml` |
| Spotless + ktlint | One Kotlin formatter, enforced in CI |
| detekt + compose-rules | Static analysis of the Kotlin code, Compose conventions included (`config/detekt/detekt.yml`) |
| Android Lint | Android API, resource and Compose checks (`config/lint/lint.xml`, `build-logic/src/main/kotlin/AndroidLint.kt`) |
| SwiftLint | Lint of the Swift app shell and the widgets (`.swiftlint.yml`) |
| ruff | Linter and formatter of the Python scripts in `tools` (`ruff.toml`) |
| actionlint, zizmor | Correctness and security of the GitHub Actions workflows |
| CodeQL | Security analysis of the TypeScript, Python and workflow code (`.github/workflows/codeql.yml`) |
| Next.js (App Router) | Server-rendered pages for content that should be indexable and load fast |
| next-intl | The Arabic message catalogue, with ICU plurals |
| Tailwind CSS + shadcn | Components live in the repository (`packages/ui`) and can be edited |
| pnpm with catalogs | One version of each dependency for the whole workspace; packages younger than two days are not installed |
| Turborepo | Runs tasks in dependency order and caches them, including the Gradle build of `@aywabayan/core` |
| Biome | Formatter and linter for TypeScript, JSON and CSS in one tool |
| Vitest, Playwright | Unit tests and end-to-end tests of the web app |
| knip, sherif | Find unused code and inconsistent dependency versions |
| lefthook | Git hooks that format staged files |
| Renovate | Dependency update pull requests for npm, Gradle and GitHub Actions from one configuration |

## Git hooks

`pnpm install` installs the hooks defined in `lefthook.yml`.

- pre-commit: Biome on staged JS/TS/JSON/CSS files and Spotless on staged Kotlin files. Both fix what they can and stage the result. `tools/check-public-files.sh` refuses unexpectedly large files, and `tools/check-rtl.sh` physical Tailwind classes, `TextAlign.Start`/`End` and `softWrap = false` (see [docs/rtl.md](docs/rtl.md)).
- pre-push: `pnpm typecheck`, when the push contains TypeScript, package manifests or `shared/core` changes.

A job skips itself when its toolchain is missing (no `node_modules`, no JDK). To skip the hooks once, use `LEFTHOOK=0 git commit ...` or `--no-verify`. Without Node.js, install lefthook yourself and run `lefthook install`.

## CI

`.github/workflows/ci.yml` runs on pushes to `main` and on pull requests. A first job runs `tools/changes.mjs`, which maps the changed paths to the jobs below and starts only those (`pnpm check:changed` uses the same rules locally). A path no rule covers starts every job, and so does a failure to compute the diff. The same job runs the tests of those rules and of `pnpm check:changed` (`node --test tools/changes.test.mjs tools/check-changed.test.mjs`).

The table summarises the rules; `tools/changes.mjs` is the authority.

| Job | Runner | Runs when these change | What it does |
| --- | --- | --- | --- |
| `public-files` | Ubuntu | always | `tools/check-public-files.sh`: no unexpectedly large file in the repository |
| `rtl` | Ubuntu | always | `tools/check-rtl.sh`: the right-to-left rules of [docs/rtl.md](docs/rtl.md) that a pattern can recognise |
| `tools` | Ubuntu | any Python file, `tools/quran-data`, `ruff.toml` | ruff lint and format check, the unit tests of the pack builder, which need none of its inputs |
| `swiftlint` | Ubuntu (SwiftLint image) | `apps/ios`, `.swiftlint.yml` | `swiftlint lint --strict` |
| `workflows` | Ubuntu | `.github` | actionlint and zizmor on the workflows |
| `web` | Ubuntu | `apps/web`, `packages`, `shared/core`, root pnpm files, Gradle setup, any script, JSON or CSS file Biome lints, `.editorconfig`, `docs/privacy.md` | lint, `check:deps`, build, typecheck, unit tests, knip, Playwright |
| `kotlin` | Ubuntu | `shared`, `apps/android`, `apps/benchmark`, `config`, `tools/quran-data/schema`, `.editorconfig`, Gradle setup | `spotlessCheck`, detekt, JVM, JS and Android host tests, the Android app's unit tests, debug APK (uploaded as an artifact), benchmarks compiled, Android Lint |
| `real-pack` | Ubuntu | as `kotlin` | `RealPackTest` against the released data pack (`PACK_RELEASE`, cached, checksum verified) |
| `ios-kotlin` | macOS with Xcode 27 | `shared`, Gradle setup | iOS simulator tests of the shared modules, next to the `ios` job |
| `ios` | macOS with Xcode 27 | `shared`, `apps/ios`, Gradle setup | unsigned simulator build and the Swift tests (`iosAppTests`) with `xcodebuild test` |
| `ci-ok` | Ubuntu | always | Fails if any job above failed or was cancelled; the one check to require in branch protection |

Apart from the `real-pack` job, CI runs without a data pack: the `kotlin` and `ios` jobs build and test without one, the real-pack tests skip themselves there, and the apps they build report the pack as missing.

A change to the workflow file or to `tools/changes.mjs` runs every job. So does starting the workflow by hand.

Actions are pinned to commit SHAs. Gradle and Turborepo caches are written on `main` and only read elsewhere.

`.github/workflows/ci-retry.yml` follows every CI run. GitHub drops a job that has waited 15 minutes for one of the scarce `xcode-27` runners, which fails `ci-ok`; this workflow starts such jobs again, up to four attempts in all. It leaves a run alone when any job really failed, or when its commit is no longer the newest of an open pull request or of `main`.

`.github/workflows/deploy-web.yml` deploys the web app to Vercel ("Deploying to Vercel" above).

`.github/workflows/codeql.yml` runs CodeQL on the same events and once a week, for the TypeScript, Python and workflow code. Its results are code scanning alerts in the Security tab. Kotlin is not analysed yet: CodeQL does not support Kotlin 2.5.

## Dependency updates

Renovate (`renovate.json`) opens grouped pull requests once a week for npm packages, the Gradle version catalog and wrapper, the pinned GitHub Actions, the linter versions CI downloads (ruff, zizmor, SwiftLint, actionlint), and the Vercel CLI of the deployment. It waits two days after a release before proposing it, the same delay pnpm enforces on install. Only patch and digest updates of development tooling are merged automatically.
