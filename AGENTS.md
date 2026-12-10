# AGENTS.md

<!--
A router, not a manual: only what an agent cannot find by reading the repository, or would not go and look for.
Details go in a topic doc or a skill, linked from here. Claude Code strips this comment before the model reads it.
Skills live in .agents/skills/<name>/SKILL.md; .claude/skills links there so every agent reads the same copy.
.claude/rules/rtl.md links to docs/rtl.md, whose front matter makes Claude Code load it only for UI files, and
.claude/rules/arabic-text.md to docs/arabic-text.md, loaded for the string files.
-->

Ay wa Bayan (آي وبيان) is a Quran reading app for the web, Android and iOS, built from one repository. The domain logic
is Kotlin Multiplatform (`shared/core`), Android and iOS share a Compose Multiplatform UI (`shared/ui`), and the web
app is Next.js (`apps/web`), using the same Kotlin code compiled to JavaScript. [README.md](README.md) has the
architecture, the repository layout and every command; this file lists what you need on top of it.

## Hard constraints

1. **Licensed data stays on this machine.** The data pack (mushaf data, page images, fonts, tafsirs), its inputs
   and the research folders `ayahapp-re/` and `surahapp-re/` are licensed from the Surah and Ayah apps, not open
   data ([tools/quran-data/README.md](tools/quran-data/README.md)). Read them only when the task needs it. Unless
   the user allows it for the case at hand, never put their content, or screenshots that show it, into committed
   files, issues, pull requests, shared logs, other AI tools or any third-party service.
   - Enforced: `.gitignore` keeps the research folders out of git, and `tools/check-public-files.sh` (pre-commit,
     CI) refuses pack file types, pack folders and large files in the index.
   - Not enforced, so on you: pack text pasted into an allowed file (a test, a fixture, a doc), and anything sent
     outside git.
2. **The apps are in Arabic only and laid out right to left.** No other language and no translation folder:
   strings go in `shared/ui/src/commonMain/composeResources/values` and `apps/web/messages/ar.json`, written as
   [docs/arabic-text.md](docs/arabic-text.md) says. Read [docs/rtl.md](docs/rtl.md) before changing a layout, a
   text style or an icon; `tools/check-rtl.sh` (pre-commit, CI) enforces the rules a pattern can recognise.
3. **Versions live in one place.** npm packages in the `catalog:` of `pnpm-workspace.yaml`, Gradle dependencies
   and plugins in `gradle/libs.versions.toml`. In `.github/workflows/ci.yml`, ruff and zizmor are pinned in its
   `env`, SwiftLint and actionlint by the image tags of their jobs. `pnpm check:deps` (sherif) enforces the npm
   side. Do not lower `minimumReleaseAge` to get a newer package.
4. **Do not hide findings.** The detekt and Android Lint baselines (`config/`) hold old findings only. Fix what
   your change adds instead of regenerating a baseline, and explain every `@Suppress`, `biome-ignore`,
   `swiftlint:disable` or `rtl-check: allow` in a comment next to it.
5. **Next.js here is newer than your training data.** Before writing web code, read
   [apps/web/AGENTS.md](apps/web/AGENTS.md) and the guide in `node_modules/next/dist/docs/` it points to.
6. **Generated code is not committed.** `@aywabayan/core` is built from Kotlin into `shared/core/build`.
7. **Simulators and emulators may be shared.** Follow the `verify-ios` and `verify-android` skills: never boot,
   erase or delete a simulator or emulator the user did not hand you.

## Verifying a change

Run **`pnpm check:changed`** before you say a change is done. It picks the checks your branch can affect with the
same rules as CI, runs them, and ends with one result: **PASS**, **PARTIAL** (checks skipped on request),
**BLOCKED** (a tool is missing) or **FAIL**. Report it word for word and name the checks that did not run:
PARTIAL and BLOCKED are not a pass, and even PASS is local, not CI. `pnpm check:changed --help` lists the options;
two are on you:

- `--e2e` (Playwright) when you changed pages, routing, translations or a user flow of the web app.
- The iOS tests and Xcode build take minutes. Skip them with `--no-ios` while you work, but run them before you
  finish when `shared/` or `apps/ios/` changed.

Do not run every check of the repository for a small change; CI runs the full suite on the pull request.
To fix formatting: `pnpm format` (Biome) and `./gradlew spotlessApply` (Kotlin).

Tests cannot show a layout. After a UI change, look at it with the `verify-web`, `verify-android` or `verify-ios`
skill.

## Every surface

A change is done when each surface it reaches is handled. Walk this list and say which items applied:

- **Who uses the code?** `shared/core` reaches Android, iOS and, through `@aywabayan/core`, the web app
  (skill `export-kotlin-to-web`). `shared/data` and `shared/ui` reach Android and iOS.
- **Every theme** when you touched colours: light, dark and black on Android and iOS, light, dark and sepia on the
  web.
- **No data pack.** CI and fresh worktrees have none; the app must still build and show its "pack missing" state.
- **Docs.** Update README or a topic doc only when a command, a rule or the layout changed, and
  [docs/feature-map.md](docs/feature-map.md) when a screen, a control or a theme did.

## Environment

- Gradle needs JDK 21 and an Android SDK for every task, the web build included (it compiles `@aywabayan/core`).
- iOS builds and the `iosSimulatorArm64Test` task need macOS with Xcode. The first build compiles the Kotlin
  framework and takes several minutes.
- The data pack is never in a git worktree or in CI. Point a worktree build at the main checkout's pack with
  `-Paywabayan.packDir=<main checkout>/build/quran-pack` (Gradle) or `QURAN_PACK_DIR` (Xcode, JVM tests). Real-pack
  tests skip themselves without one.
- Git hooks (lefthook) format staged files on commit and typecheck on push.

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
