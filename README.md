# Quran

A Quran reading app for the web, Android and iOS, built from one repository.

The domain logic (surah metadata, ayah keys, Arabic text normalisation, search) is written once in Kotlin Multiplatform. Android and iOS use it directly and share one Compose Multiplatform UI. The web app is a separate Next.js application that uses the same Kotlin code, compiled to JavaScript with generated TypeScript declarations.

The project is at an early stage.

## Architecture

```
                       shared/core
              pure Kotlin, no platform APIs
     targets: android, iosArm64, iosSimulatorArm64, jvm, js
                 |                           |
     Kotlin (android, ios)              Kotlin/JS
                 |                           |
                 v                           v
           shared/data             @quran/core (pnpm package)
   Room 3 + bundled SQLite,       ES modules + .d.mts, generated
        DataStore, Koin              into shared/core/build
                 |                           |
                 v                           |
            shared/ui                        |
    Compose Multiplatform UI,                |
          Navigation 3                       |
          |             |                    |
          v             v                    v
   apps/android      apps/ios            apps/web
   Android app       Xcode project,      Next.js 16 App Router,
                     links the static    uses packages/ui
                     framework "Shared"
```

`shared/core` is the only code all three apps have in common. `shared/data` and `shared/ui` are shared by Android and iOS. The web app has its own UI and its own data access.

## Repository layout

```
settings.gradle.kts, build.gradle.kts,
gradle.properties, gradlew, gradle/     Gradle root, version catalog in gradle/libs.versions.toml
build-logic/                            Gradle convention plugins
shared/core/                            Kotlin domain logic; also the pnpm package @quran/core
shared/data/                            Room 3 database, DataStore, Koin modules
shared/ui/                              Compose Multiplatform UI for Android and iOS
apps/android/                           Android application (Gradle project :apps:android)
apps/ios/                               iosApp.xcodeproj, scheme iosApp
apps/web/                               Next.js web app
packages/ui/                            React components (shadcn) for the web app
packages/typescript-config/             shared tsconfig files
package.json, pnpm-workspace.yaml,
turbo.json, biome.json                  pnpm workspace root
.github/workflows/ci.yml                CI
renovate.json, lefthook.yml             dependency updates, git hooks
```

The repository is two workspaces laid over the same tree: a Gradle build (`shared/*`, `apps/android`, `build-logic`) and a pnpm workspace (`apps/web`, `packages/*`, `shared/core`). `shared/core` belongs to both.

## Prerequisites

| Tool | Version | Needed for |
| --- | --- | --- |
| JDK | 21 | Everything that runs Gradle, including the web build |
| Android SDK | platform 37 | Android, and any Gradle invocation (Gradle configures the Android projects every time) |
| Xcode | 27 | iOS |
| Node.js | 26 (exact version in `.node-version`) | Web |
| pnpm | 12 (exact version in `packageManager` in `package.json`) | Web |

Notes:

- Gradle runs through the wrapper (`./gradlew`), so no Gradle installation is needed.
- Point Gradle at the Android SDK with the `ANDROID_HOME` environment variable or a `local.properties` file containing `sdk.dir=/path/to/sdk`.
- Corepack reads the `packageManager` field and provides the pinned pnpm. Node.js no longer ships Corepack, so install it first: `npm install -g corepack && corepack enable`. Installing pnpm 12 any other way works too.
- The web app cannot be built with Node.js alone. It imports `@quran/core`, which Gradle compiles from Kotlin, so a JDK and an Android SDK are required as well.

## Quick start

### Web

```sh
pnpm install
pnpm dev       # compiles @quran/core with Gradle first, then serves http://localhost:3000
```

### Android

```sh
./gradlew :apps:android:assembleDebug     # APK in apps/android/build/outputs/apk/debug/
./gradlew :apps:android:installDebug      # install on a connected device or emulator
```

Or open the repository root in Android Studio and run the Android app from there.

### iOS

Open `apps/ios/iosApp.xcodeproj` in Xcode and run the `iosApp` scheme. A build phase of the project runs `./gradlew :shared:ui:embedAndSignAppleFrameworkForXcode`, which compiles the Kotlin code into the static framework `Shared` and hands it to Xcode.

From the command line, without code signing:

```sh
xcodebuild -project apps/ios/iosApp.xcodeproj -scheme iosApp -configuration Debug \
  -destination 'generic/platform=iOS Simulator' ARCHS=arm64 CODE_SIGNING_ALLOWED=NO build
```

`ARCHS=arm64` is there because a generic simulator destination also asks for an x86_64 build, and the shared modules only have the `iosSimulatorArm64` target.

## Commands

Web (pnpm, run from the repository root):

| Command | What it does |
| --- | --- |
| `pnpm dev` | Start the web app in development mode |
| `pnpm build` | Build everything in the pnpm workspace through Turborepo; builds `@quran/core` with Gradle first |
| `pnpm typecheck` | TypeScript type check |
| `pnpm test` | Unit tests (Vitest, and the Kotlin/JS tests of `@quran/core`) |
| `pnpm e2e` | Playwright end-to-end tests against the production build |
| `pnpm lint` | `biome check .`: formatting and lint, read-only |
| `pnpm format` | `biome check --write .`: apply formatting and safe fixes |
| `pnpm check:deps` | sherif: consistency of dependencies across the workspace |
| `pnpm knip` | knip: unused files, exports and dependencies |

Kotlin (Gradle, run from the repository root):

| Command | What it does |
| --- | --- |
| `./gradlew spotlessCheck` | Check Kotlin formatting (Spotless + ktlint) |
| `./gradlew spotlessApply` | Fix Kotlin formatting |
| `./gradlew check` | All unit tests: JVM, Android host, JS, iOS simulator (the last one needs macOS) |
| `./gradlew jvmTest jsTest testAndroidHostTest` | The unit tests that run on any OS |
| `./gradlew iosSimulatorArm64Test` | The iOS simulator tests (macOS only) |
| `./gradlew :apps:android:assembleDebug` | Build the Android debug APK |
| `./gradlew :shared:core:jsBrowserProductionLibraryDistribution` | Build the `@quran/core` JavaScript and TypeScript declarations |

## The Kotlin to TypeScript package

`shared/core` has a Kotlin/JS target configured as a library with ES modules and generated TypeScript declarations (`shared/core/build.gradle.kts`). Building it writes two files:

```
shared/core/build/dist/js/productionLibrary/quran-core.mjs
shared/core/build/dist/js/productionLibrary/quran-core.d.mts
```

`shared/core/package.json` makes that directory a pnpm workspace package named `@quran/core`: its `exports` point at the two files and its `build` script runs the Gradle task. `apps/web` depends on it with `"@quran/core": "workspace:*"`, so Turborepo runs the Gradle build before the web build. Nothing generated is committed.

What JavaScript sees is not the whole Kotlin API. It is the facade in `shared/core/src/jsMain/kotlin/io/github/haithamassoli44/quran/core/js/QuranCore.kt`: only declarations marked `@JsExport` are exported, and the facade converts Kotlin types to plain JavaScript ones (arrays instead of `List`, strings instead of enums). On the web side a single module imports the package, `apps/web/src/lib/quran.ts`, and the rest of the app uses what that module exports.

### Adding an exported function

1. Write the logic in common code, under `shared/core/src/commonMain/kotlin/io/github/haithamassoli44/quran/core/`, with a test in `commonTest`. Android and iOS can call it from there.

   ```kotlin
   fun juzOf(surah: Int, ayah: Int): Int? = TODO()
   ```

2. Expose it to JavaScript in `QuranCore.kt`. Keep the signature to `Int`, `Double`, `Boolean`, `String`, arrays, nullable versions of these and other exported classes.

   ```kotlin
   /** The juz that contains the ayah, or `null` when there is no such ayah. */
   @JsExport
   fun getJuzOf(surah: Int, ayah: Int): Int? = juzOf(surah, ayah)
   ```

3. Rebuild the package. The KDoc comment ends up in the `.d.mts` file.

   ```sh
   pnpm --filter @quran/core build
   ```

4. Use it in the web app through `apps/web/src/lib/quran.ts`.

   ```ts
   import { getJuzOf } from "@quran/core";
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
| Next.js (App Router) | Server-rendered pages for content that should be indexable and load fast |
| next-intl | Arabic (default, right-to-left) and English routes and messages |
| Tailwind CSS + shadcn | Components live in the repository (`packages/ui`) and can be edited |
| pnpm with catalogs | One version of each dependency for the whole workspace; packages younger than two days are not installed |
| Turborepo | Runs tasks in dependency order and caches them, including the Gradle build of `@quran/core` |
| Biome | Formatter and linter for TypeScript, JSON and CSS in one tool |
| Vitest, Playwright | Unit tests and end-to-end tests of the web app |
| knip, sherif | Find unused code and inconsistent dependency versions |
| lefthook | Git hooks that format staged files |
| Renovate | Dependency update pull requests for npm, Gradle and GitHub Actions from one configuration |

## Git hooks

`pnpm install` installs the hooks defined in `lefthook.yml`.

- pre-commit: Biome on staged JS/TS/JSON/CSS files and Spotless on staged Kotlin files. Both fix what they can and stage the result.
- pre-push: `pnpm typecheck`, when the push contains TypeScript, package manifests or `shared/core` changes.

A job skips itself when its toolchain is missing (no `node_modules`, no JDK). To skip the hooks once, use `LEFTHOOK=0 git commit ...` or `--no-verify`. Without Node.js, install lefthook yourself and run `lefthook install`.

## CI

One workflow, `.github/workflows/ci.yml`, runs on pushes to `main` and on pull requests. A first job looks at the changed paths and starts only the jobs that are affected.

| Job | Runner | Runs when these change | What it does |
| --- | --- | --- | --- |
| `web` | Ubuntu | `apps/web`, `packages`, `shared/core`, root pnpm files, Gradle setup | lint, `check:deps`, build, typecheck, unit tests, knip, Playwright |
| `kotlin` | Ubuntu | `shared`, `apps/android`, Gradle setup | `spotlessCheck`, JVM, JS and Android host tests, debug APK (uploaded as an artifact) |
| `ios` | macOS with Xcode 27 | `shared`, `apps/ios`, Gradle setup | iOS simulator tests, unsigned simulator build with `xcodebuild` |
| `ci-ok` | Ubuntu | always | Fails if any job above failed or was cancelled; the one check to require in branch protection |

A change to the workflow file runs every job. So does starting the workflow by hand.

Actions are pinned to commit SHAs. Gradle and Turborepo caches are written on `main` and only read elsewhere.

## Dependency updates

Renovate (`renovate.json`) opens grouped pull requests once a week for npm packages, the Gradle version catalog and wrapper, and the pinned GitHub Actions. It waits two days after a release before proposing it, the same delay pnpm enforces on install. Only patch and digest updates of development tooling are merged automatically.

## Content and licensing

This repository contains code only. No Quran text, translations, fonts, mushaf page images or audio are committed, and none should be added in a pull request.

The reasons:

- Quran Foundation's developer terms treat putting their content or raw API data in a public repository as redistribution.
- The redistribution terms of the QCF and KFGQPC fonts are unclear.
- The Tanzil text is licensed CC BY 3.0 for verbatim copies with attribution, so it has to be taken unmodified from its source, not kept here as an edited copy.

Content is meant to be fetched from its source at build time or on first run and kept out of version control. The surah metadata in `shared/core` (names, ayah counts, place of revelation) is factual reference data, not Quran text.

No licence file has been chosen for the code yet. Until one is added, no permission to use, copy or distribute it is granted beyond what GitHub's terms of service allow.
