# AGENTS.md

Ay wa Bayan (آي وبيان) is a Quran reading app for the web, Android and iOS, built from one repository. The domain logic
is Kotlin Multiplatform (`shared/core`), Android and iOS share a Compose Multiplatform UI (`shared/ui`), and the web
app is Next.js (`apps/web`), using the same Kotlin code compiled to JavaScript. [README.md](README.md) has the
architecture, the repository layout and every command; this file lists what you need on top of it.

This file is a router, not a manual. Keep it short: put details in the topic docs below and link them.

## Hard constraints

1. **Licensed data stays on this machine.** The data pack (mushaf data, page images, fonts, tafsirs), its inputs
   and the research folders `ayahapp-re/` and `surahapp-re/` are licensed from the Surah and Ayah apps, not open
   data. Read them only when the task needs it. Unless the user allows it for the case at hand, never put their
   content, or screenshots that show it, into committed files, issues, pull requests, shared logs, other AI tools
   or any third-party service.
   - Enforced: `.gitignore` keeps the research folders out of git, and `tools/check-public-files.sh` (pre-commit,
     CI) refuses pack file types, pack folders and large files in the index.
   - Not enforced, so on you: pack text pasted into an allowed file (a test, a fixture, a doc), and anything sent
     outside git.
2. **The native app is right to left in every language; the web app follows the language.** Read
   [docs/rtl.md](docs/rtl.md) before changing a layout, a text style or an icon.
3. **Versions live in one place.** npm packages in the `catalog:` of `pnpm-workspace.yaml`, Gradle dependencies
   and plugins in `gradle/libs.versions.toml`. In `.github/workflows/ci.yml`, ruff and zizmor are pinned in its
   `env`, SwiftLint and actionlint by the image tags of their jobs. `pnpm check:deps` (sherif) enforces the npm
   side. Do not lower `minimumReleaseAge` to get a newer package.
4. **Do not hide findings.** The detekt and Android Lint baselines hold old findings only. Fix what your change
   adds instead of regenerating a baseline, and explain every `@Suppress`, `biome-ignore` or `swiftlint:disable`
   in a comment next to it.
5. **Next.js here is newer than your training data.** Before writing web code, read
   [apps/web/AGENTS.md](apps/web/AGENTS.md) and the guide in `node_modules/next/dist/docs/` it points to.
6. **Generated code is not committed.** `@aywabayan/core` is built from Kotlin into `shared/core/build`.
7. **Simulators and emulators may be shared.** Follow the `verify-ios` and `verify-android` skills: never boot,
   erase or delete a simulator or emulator the user did not hand you.

## Verifying a change

Run **`pnpm check:changed`** before you say a change is done. It picks the checks your branch can affect with the
same rules as CI (`tools/changes.mjs`), runs them, and ends with one result:

- **PASS**: every selected check ran and passed.
- **PARTIAL**: everything that ran passed, but checks were skipped on request (`--no-ios`).
- **BLOCKED**: everything that ran passed, but checks could not run because a tool is missing (JDK, Xcode,
  swiftlint...).
- **FAIL**: a check failed.

Report that result word for word, and name the checks that did not run: PARTIAL and BLOCKED are not a pass.
Even PASS is a local result. It does not mean CI passed, and it leaves out what was not selected:

- Pass `--e2e` (Playwright) when you changed pages, routing, translations or a user flow of the web app. It
  runs on a free port; to run `pnpm e2e` yourself next to another worktree, set `PLAYWRIGHT_E2E_PORT`.
- `--no-ios` skips the iOS tests and the Xcode build, which take minutes; run them before you finish when
  `shared/` or `apps/ios/` changed.
- `--strict` exits non-zero unless the result is PASS, and also counts untracked files no rule covers, which a
  normal run leaves out as strays.
- The checks run on the working tree. When it differs from what is staged, the run says so; check again after
  staging if what you commit is not what you checked.

Do not run every check of the repository for a small change; CI runs the full suite on the pull request.
To fix formatting: `pnpm format` (Biome) and `./gradlew spotlessApply` (Kotlin).

Tests cannot show a layout. After a UI change, look at it with the `verify-web`, `verify-android` or `verify-ios`
skill.

## Every surface

A change is done when each surface it reaches is handled. Walk this list and say which items applied:

- **Who uses the code?** `shared/core` reaches Android, iOS and, through `@aywabayan/core`, the web app.
  `shared/data` and `shared/ui` reach Android and iOS.
- **Both languages.** Arabic (default) and English: strings in `shared/ui/src/commonMain/composeResources/values`
  and `values-ar`, and in `apps/web/messages/`.
- **Right to left.** The rules in [docs/rtl.md](docs/rtl.md).
- **Light, dark and black backgrounds** when you touched colours.
- **No data pack.** CI and fresh worktrees have none; the app must still build and show its "pack missing" state.
- **Docs.** Update README or a topic doc only when a command, a rule or the layout changed.

## Environment

- Gradle needs JDK 21 and an Android SDK for every task, the web build included (it compiles `@aywabayan/core`).
- iOS builds and the `iosSimulatorArm64Test` task need macOS with Xcode. The first build compiles the Kotlin
  framework and takes several minutes.
- The data pack is never in a git worktree or in CI. Point a worktree build at the main checkout's pack with
  `-Paywabayan.packDir=<main checkout>/build/quran-pack` (Gradle) or `QURAN_PACK_DIR` (Xcode, JVM tests). Real-pack
  tests skip themselves without one.
- Git hooks (lefthook) format staged files on commit and typecheck on push.

## Topic docs

| Area | Read first |
| --- | --- |
| Architecture, modules, Kotlin packages, commands, CI | [README.md](README.md) |
| Right-to-left layout and text | [docs/rtl.md](docs/rtl.md) |
| Data pack: inputs, checks, layout, licensing | [tools/quran-data/README.md](tools/quran-data/README.md) |
| Kotlin code used by the web app | README, "The Kotlin to TypeScript package"; skill `export-kotlin-to-web` |
| Next.js web app | [apps/web/AGENTS.md](apps/web/AGENTS.md) |
| Kotlin static analysis | `config/detekt/detekt.yml`, `config/lint/lint.xml` |

## Skills

Procedures that are loaded only when needed live in `.agents/skills/<name>/SKILL.md`; `.claude/skills` is a link
to that folder, so every agent reads the same copy.

- `verify-web`, `verify-android`, `verify-ios`: run the app, look at the change in both languages, report PASS,
  FAIL or BLOCKED.
- `export-kotlin-to-web`: expose `shared/core` logic to the web app.

## Code and commits

- Comments say why, not what; most files open with a KDoc or comment that explains the design. Keep that up.
- Shared Compose code goes in `designsystem`, not in the first feature that needed it (README, "Kotlin packages").
- One concern per commit. Commit titles are imperative, sentence case, without a `feat:`-style prefix or a final
  period, and describe what changes for the reader: "Give English text its own paragraph direction in the RTL
  layout". Branches are `feat/…`, `fix/…`, `refactor/…` or `chore/…`, merged through pull requests.
- `ci-ok` is the one required check; it fails when any CI job failed.
- A claim that something is faster or lighter needs numbers: measure before and after on the same device, build
  variant (release, not debug), data and scenario, and report both. Reading the code is not a measurement. Tools:
  Perfetto and Macrobenchmark (Android), Instruments and `xctrace` (iOS), Chrome's Performance panel and
  Lighthouse (web).
