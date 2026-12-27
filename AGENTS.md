# AGENTS.md

<!--
A router, not a manual: only what an agent cannot find by reading the repository, or would not go and look for.
Details go in a page of docs/ or a skill, linked from here. Claude Code strips this comment before the model reads it.
Skills live in .agents/skills/<name>/SKILL.md; .claude/skills links there so every agent reads the same copy.
.claude/rules links to the folders of docs/, so Claude Code loads a page when it opens a file that the page names.
-->

Ay wa Bayan (آي وبيان) is a Quran reading app for the web, Android and iOS, built from one repository. The domain logic
is Kotlin Multiplatform (`shared/core`), Android and iOS share a Compose Multiplatform UI (`shared/ui`), and the web
app is Next.js (`apps/web`), using the same Kotlin code compiled to JavaScript. Accounts and sync have a Convex server
(`packages/backend`). [DEVELOPMENT.md](DEVELOPMENT.md) has the setup and every command, [docs/README.md](docs/README.md)
the pages about the features, the code and what is run by hand; this file lists what you need on top of them.

## Hard constraints

1. **Data pack.** See [tools/quran-data/README.md](tools/quran-data/README.md) for sources and packaging.
2. **The apps are in Arabic only and laid out right to left.** No other language and no translation folder:
   strings go in `shared/ui/src/commonMain/composeResources/values` and `apps/web/messages/ar.json`. Read
   [rtl.md](docs/internals/rtl.md) before changing a layout, a text style or an icon; `tools/check-rtl.sh` (pre-commit,
   CI) enforces the rules a pattern can recognise.
3. **Versions live in one place.** npm packages in the `catalog:` of `pnpm-workspace.yaml`, Gradle dependencies
   and plugins in `gradle/libs.versions.toml`. In `.github/workflows/ci.yml`, ruff and zizmor are pinned in its
   `env`, SwiftLint and actionlint by the image tags of their jobs. `pnpm check:deps` (sherif) enforces the npm
   side. Do not lower `minimumReleaseAge` to get a newer package.
4. **Do not hide findings.** The detekt and Android Lint baselines of the modules hold old findings only. Fix
   what your change adds instead of regenerating a baseline, and explain every `@Suppress`, `biome-ignore`,
   `swiftlint:disable` or `rtl-check: allow` in a comment next to it.
5. **Next.js here is newer than your training data.** Before you use or change a Next.js API, read its guide in
   `node_modules/next/dist/docs/`; [apps/web/AGENTS.md](apps/web/AGENTS.md) says which changes that covers.
6. **Generated code is not committed.** `@aywabayan/core` is built from Kotlin into `shared/core/build`. Two are,
   and are never edited by hand: Convex's `packages/backend/convex/_generated` and the baseline profiles of
   `apps/android`.
7. **Simulators and emulators may be shared.** Follow the `verify-ios` and `verify-android` skills: never boot,
   erase or delete a simulator or emulator the user did not hand you.
8. **The Convex development deployment holds readers' data.** `npx convex dev` pushes to the deployment that
   `packages/backend/.env.local` names, which may be that one: run it only when the user asked for it, and never clear
   tables there. Read [sync.md](docs/internals/sync.md) and [accounts-server.md](docs/operations/accounts-server.md)
   before you change `packages/backend` or what the apps sync.

## Read first

| Before you change | Read |
| --- | --- |
| A screen, or what a reader can do | Its page under [Features](docs/README.md#features) |
| A test | [testing.md](docs/internals/testing.md) |
| Where code goes | [architecture.md](docs/internals/architecture.md) |
| Something you know only by its label, or only by its name in the code | [glossary.md](docs/internals/glossary.md) |
| A workflow, a deployment, a release, a speech model | Its page under [Operations](docs/README.md#operations) |

For anything else, `node tools/docs.mjs for <path>` names the pages about a file or a folder. Claude Code loads them
by itself when it opens the file.

## Verifying a change

While you work, run the narrowest test that covers your change: one module, one target, one test class
([testing.md](docs/internals/testing.md) has the commands). Before you say a change is done, run
**`pnpm check:changed --compact`**. It picks the checks your branch can affect with the same rules as CI, runs them
on one target each, prints only what failed, and ends with one result: **PASS**, **PARTIAL** (checks skipped on
request), **BLOCKED** (a tool is missing) or **FAIL**. Report it word for word and name the checks that did not run:
PARTIAL and BLOCKED are not a pass, and even PASS is local: CI runs the rest (Android Lint, the other targets, the
iOS simulator tests). `pnpm check:changed --help` lists the options; two are on you:

- `--e2e` (Playwright) when you changed pages, routing, translations or a user flow of the web app.
- `--ios` when a change in `shared/` can behave differently on iOS (text, dates, numbers, files, concurrency). A
  change in `apps/ios/` builds the app without it.

A second run of the same changes after a PASS replays that result instead of running again. A new test has to catch a
realistic regression nothing else would.

Do not run every check of the repository for a small change; CI runs the full suite on the pull request.
To fix formatting: `pnpm format` (Biome) and `./gradlew spotlessApply` (Kotlin).

Tests cannot show a layout. After a UI change, look at it with the `verify-web`, `verify-android` or `verify-ios`
skill.

## Every surface

A change is done when each surface it reaches is handled. Walk this list and say which items applied:

- **Who uses the code?** `shared/core` reaches Android, iOS and, through `@aywabayan/core`, the web app
  (skill `export-kotlin-to-web`). `shared/data` and `shared/ui` reach Android and iOS.
  `packages/backend` reaches every app, the released ones too: what they call has to stay.
- **Every theme** when you touched colours, on the phones and the web alike: the light, white, dark and black
  backgrounds, and the ones of «السمة» ([themes.md](docs/features/themes.md)).
- **No data pack.** CI and fresh worktrees have none; the app must still build and show its "pack missing" state.
- **Docs.** `pnpm check:changed` names the pages about the code you changed. Correct what is no longer true in them
  ([Documentation](#documentation)).

## Documentation

Most changes need no change in the docs: the code says what it does.

- **Before you add a sentence, ask what someone would get wrong without it.** If the code or the screen answers that,
  leave it out: no lists of labels, rows, colours, positions, animations, files, fields or numbers that can change.
- **Where it goes.** `docs/features`: what a feature is for, how to get to it, which rules must hold, where the
  platforms differ, what to check. `docs/internals`: why something is as it is, and what spans several parts.
  `docs/operations`: what is run by hand. A reason that concerns one place is a comment there.
- **Rewrite, do not append.** Correct or remove what is no longer true. No second account beside the first, and no
  history of what a pull request did.
- **No plans, research notes or reviews in the repository.** The merged pull request is the record. What stays true of
  a plan goes into a page of `docs/internals`.
- **A page names its code in `paths`**, and [docs/README.md](docs/README.md) lists it. `tools/docs.mjs` (CI,
  pre-commit) fails on a broken link, a path that matches nothing, a label that a page of a feature or the glossary
  quotes and no app has any more, and a page over 1,500 words: cut that one, or split it when it holds two subjects.

## Environment

- Gradle needs JDK 21 and an Android SDK for every task, the web build included (it compiles `@aywabayan/core`).
- iOS builds and the `iosSimulatorArm64Test` task need macOS with Xcode. The first build compiles the Kotlin
  framework and takes several minutes.
- Fresh worktrees and CI start without a data pack. Point a worktree build at the main checkout's pack with
  `-Paywabayan.packDir=<main checkout>/build/quran-pack` (Gradle) or `QURAN_PACK_DIR` (Xcode, JVM tests). Real-pack
  tests skip themselves without one.
- Git hooks (lefthook) format staged files on commit and typecheck on push.

## Code and commits

- Comments say why, not what; most files open with a KDoc or comment that explains the design. Keep that up.
- Shared Compose code goes in `designsystem`, not in the first feature that needed it.
- One concern per commit. Commit titles are imperative, sentence case, without a `feat:`-style prefix or a final
  period, and describe what changes for the reader: "Give English text its own paragraph direction in the RTL
  layout". Branches are `feat/…`, `fix/…`, `refactor/…` or `chore/…`, merged through pull requests.
- `ci-ok` is the one required check; it fails when any CI job failed.
- A claim that something is faster or lighter needs numbers from before and after, measured as in
  [performance.md](docs/operations/performance.md). Reading the code is not a measurement.
