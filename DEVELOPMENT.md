# Development guide

[آي وبيان](README.md) · [Ay wa Bayan](README.en.md)

How to set up a machine, build the three apps and check a change. How the code is laid out is in
[docs/internals/architecture.md](docs/internals/architecture.md); [docs/README.md](docs/README.md) lists everything
else.

## Prerequisites

| Tool | Version | Needed for |
| --- | --- | --- |
| JDK | 21 | Everything that runs Gradle, including the web build |
| Android SDK | platform 37.2 | Android, and any Gradle invocation (Gradle configures the Android projects every time) |
| Xcode | 27 | iOS |
| Python | 3.11 or newer, with Pillow | Building the data pack |
| Node.js | 26 (exact version in `.node-version`) | Web |
| pnpm | 12 (exact version in `packageManager` in `package.json`) | Web |

- Gradle finds the Android SDK through `ANDROID_HOME` or a `local.properties` file with `sdk.dir=/path/to/sdk`.
- Corepack provides the pinned pnpm, but Node.js no longer ships it: `npm install -g corepack && corepack enable`.
  Any other way to install pnpm 12 works too.

## The data pack

Every text, page image and font comes from it, and it is never in Git. Without one the apps still build, and then say
that it is missing. The builder needs the source folders described in
[tools/quran-data/README.md](tools/quran-data/README.md):

```sh
python3 -I tools/quran-data/build_data.py     # writes build/quran-pack/quran-data
```

To use a pack from somewhere else, such as the main checkout's in a worktree:

- `-Paywabayan.packDir=<folder that holds quran-data>` for Gradle: the APK and the tests of the shared modules.
- `QURAN_PACK_DIR=<the quran-data folder>` for Xcode (in the environment or as a build setting), the web server and
  the same tests, where it wins over the property. The APK does not read it.

The tests that need the real pack skip themselves when the default folder has none, and fail when a named one is not
there.

## Web

```sh
pnpm install
pnpm dev       # compiles @aywabayan/core with Gradle first, then serves http://localhost:3000
```

The search in the tafsirs needs an index made from the pack. Write it once you have a pack, again after a change to
`tafsirsearch` in `shared/core` or to `composeResources/files/search` in `shared/ui`, and restart the server:

```sh
pnpm --filter @aywabayan/web tafsir-index     # half a minute; needs @aywabayan/core built
```

Accounts are optional. Without the two addresses of `apps/web/.env.example` in `apps/web/.env.local` the site shows no
account. With them, stay on port 3000: a sign-in only comes back there.

Publishing the site is in [docs/operations/web-deployment.md](docs/operations/web-deployment.md).

## Android

```sh
./gradlew :apps:android:installDebug      # on a connected device or emulator
```

Or open the repository root in Android Studio. Only `release` has the application ID of the stores. The others install
beside it as apps of their own, each with its data, its name and the colour of its icon:

| Build type | ID ends in | Name | For |
| --- | --- | --- | --- |
| `release` | nothing | آي وبيان | Google Play and GitHub ([android-release.md](docs/operations/android-release.md)) |
| `debug` | `.debug` | آي وبيان (تطوير) | Development |
| `beta` | `.beta` | آي وبيان (تجريبي) | The release code on your own phone before a release: `installBeta` |
| `benchmarkRelease`, `nonMinifiedRelease` | `.perf` | آي وبيان (قياس) | Benchmarks and the baseline profile ([performance.md](docs/operations/performance.md)) |

Each copy plans its own reminders, on iOS too: turn them off in one of them, or the adhan sounds twice.

## iOS

Open `apps/ios/iosApp.xcodeproj` in Xcode and run the scheme `iosApp`. The project compiles the Kotlin code into the
static framework `Shared` and copies the pack into the app. From the command line, without signing:

```sh
xcodebuild -project apps/ios/iosApp.xcodeproj -scheme iosApp -configuration Debug \
  -destination 'generic/platform=iOS Simulator' ARCHS=arm64 CODE_SIGNING_ALLOWED=NO build
```

`ARCHS=arm64` is there because the shared modules have no x86_64 target. The Swift tests need one simulator, by its
UDID or name:

```sh
xcodebuild -project apps/ios/iosApp.xcodeproj -scheme iosApp -configuration Debug \
  -destination "id=<UDID>" ARCHS=arm64 CODE_SIGNING_ALLOWED=NO test -only-testing:iosAppTests
```

- The test bundle has no host app. It compiles the few files it tests itself, so those must not import `Shared`. To
  test another file, tick `iosAppTests` under Target Membership in Xcode.
- Debug is an app of its own beside the App Store's: «آي وبيان (تطوير)», with a bundle ID that ends in `.debug`. **A
  Release build has the store's ID**, so running one on a phone, as Product › Profile does, replaces the store's copy.
  To measure on a phone, build it [beside that copy](tools/perf/README.md#ios-instruments).

## Commands

Run them from the repository root. Which test covers a change is in
[docs/internals/testing.md](docs/internals/testing.md).

| Command | What it does |
| --- | --- |
| `pnpm check:changed` | The checks that the changes of this branch can affect: web, Kotlin, iOS, Python, Swift, workflows, docs |
| `pnpm format`, `./gradlew spotlessApply` | Fix the formatting: TypeScript, JSON and CSS (Biome); Kotlin (ktlint) |
| `pnpm lint`, `pnpm typecheck`, `pnpm test` | Biome without changing a file; the type check; the unit tests |
| `pnpm build`, `pnpm e2e` | The production build; Playwright against it, on port 3100 or `PLAYWRIGHT_E2E_PORT` |
| `pnpm check:deps`, `pnpm knip` | Consistent dependencies; unused files, exports and dependencies |
| `./gradlew spotlessCheck detekt lint` | Kotlin formatting, static analysis, Android Lint (its warnings fail too) |
| `./gradlew jvmTest jsTest testAndroidHostTest :apps:android:testDebugUnitTest` | The Kotlin tests that run on any system |
| `./gradlew iosSimulatorArm64Test` | The shared tests on a simulator. Always name a booted one with `-Paywabayan.iosTestDevice=<UDID>`: without it Gradle boots one of its own |
| `./gradlew check` | All of these Kotlin tests, on a Mac those on a simulator too (with the same property), detekt and Android Lint |
| `./gradlew :shared:core:jsBrowserProductionLibraryDistribution` | Build `@aywabayan/core` |
| `swiftlint lint --strict` | Lint the Swift code |
| `ruff check .`, `ruff format .` | Lint and format the Python scripts |
| `actionlint`, `zizmor .github` | Check the workflows |
| `node tools/docs.mjs check` | Check the docs |

`./gradlew detektBaseline` and `updateLintBaseline` rewrite the baselines: only after old findings were fixed or a
check was added, never to hide a new one. CI pins ruff, SwiftLint, actionlint and zizmor in
`.github/workflows/ci.yml`; `uvx ruff@<version>` runs one of these without installing it.

## Git hooks

`pnpm install` installs the hooks of `lefthook.yml`: formatting and quick checks on commit, the type check on push. A
job skips itself when its tools are missing. `LEFTHOOK=0 git commit …` skips them all once.
