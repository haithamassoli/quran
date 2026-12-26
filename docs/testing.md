---
# Claude Code loads this file by itself when it touches a matching file: .claude/rules/testing.md links here.
paths:
  - "shared/*/src/*Test/**"
  - "apps/android/src/test/**"
  - "apps/web/src/**/*.test.ts"
  - "apps/web/e2e/**"
  - "apps/ios/*Tests/**"
  - "tools/*.test.mjs"
  - "tools/quran-data/test_*.py"
---

# Tests

Read this before you add, change or delete a test, or decide which tests to run. [AGENTS.md](../AGENTS.md) says
when a change is done; this file says how to get there quickly.

## Where the time goes

The tests themselves are quick: the 800 or so shared UI tests run in about 5 seconds on the Android host, and the
400 or so web unit tests take no longer. What takes minutes is around them: Android Lint (about a minute after a
change in shared/ui), compiling and linking the Kotlin/Native test binaries for the iOS simulator, the Xcode build,
and the web production build. So the local check runs the tests on one target and leaves those to CI, and deleting
tests is never the way to make anything faster.

## Run the narrowest thing while you work

| What you changed | Run |
| --- | --- |
| `shared/core`, `shared/data` common or JVM code | `./gradlew :shared:core:jvmTest --tests '*AyahKeyTest'` (or `:shared:data:jvmTest`) |
| `shared/ui` | `./gradlew :shared:ui:testAndroidHostTest --tests '*TourTextTest'` |
| `apps/android` | `./gradlew :apps:android:testDebugUnitTest` |
| Kotlin exported to the web (`@aywabayan/core`) | `./gradlew :shared:core:jsTest` |
| `apps/web` logic | `pnpm --filter @aywabayan/web exec vitest run src/reader/offline.test.ts` |
| `packages/backend` | `pnpm --filter @aywabayan/backend test` |
| `apps/web` pages or flows | `pnpm build`, then from `apps/web`: `pnpm exec playwright test e2e/audio.spec.ts --reporter=line` |
| `tools/changes.mjs`, `tools/check-changed.mjs` | `node --test tools/changes.test.mjs tools/check-changed.test.mjs` |
| `tools/quran-data` | `python3 -I tools/quran-data/test_build_data.py` |

Then, before you say the change is done, `pnpm check:changed --compact` (AGENTS.md, "Verifying a change").

## What runs where

`pnpm check:changed` (the fast set) runs what the change can break, on one target each:

- Kotlin: Spotless and detekt; the shared tests on the JVM (`shared/ui` on the Android host, it has no JVM target);
  the Android app's unit tests; a compile of the app.
- Web: Biome, sherif, typecheck, the unit tests (Vitest, and the Kotlin/JS tests of `shared/core` through `pnpm
  test`), knip.
- iOS: the Xcode build and the Swift tests (`apps/ios/iosAppTests`), only when `apps/ios` changed.
- Python, Swift and workflow linters when their files changed.

CI runs the rest, and `pnpm check:changed --full` runs it here: Android Lint, the JS and Android host runs of the
shared tests, the APK, the benchmarks, the iOS simulator tests, the web production build and Playwright. Add
`--e2e` for a change to pages, routing, translations or a user flow, and `--ios` after a change in `shared/` that
can behave differently on iOS (text, dates, numbers, files, concurrency).

CI runs one more thing no local default does: the `real-pack` job runs `RealPackTest` against the released data
pack. Locally it runs whenever `build/quran-pack` holds a pack.

### Parallel

- Gradle runs the tasks of one invocation in parallel across modules (`org.gradle.parallel`), so the Kotlin checks
  are one invocation, not several.
- `check:changed` runs its quick checks (linters, the scripts' own tests) side by side with the builds, and the
  builds one after another: Gradle, Turbo and Xcode share outputs, and each already uses every core.
- Vitest runs test files in parallel workers; Playwright runs every test in parallel (`fullyParallel`).
- CI runs one job per area. The iOS Kotlin tests and the iOS app build are separate jobs, so the longest run
  is the longer of the two, not their sum.

## When to add a test

A test earns its place when it would catch a realistic regression that the compiler, the linters and the existing
tests would miss, in behaviour a reader would notice. Proving a fix once is not the same as keeping a test for it.

- Extend before you add: a new case in an existing table or parameterised test, not a near copy.
- Test at the lowest layer that shows the failure: a Kotlin or Vitest unit test before a Playwright test.
- Do not restate a constant, a generated `equals`/`copy`, or what the type system already guarantees.
- Pin a value only when it is a requirement (a page count, a Unicode code point), not a tuning value: check the
  invariant instead (an even pace, not 45 ms).

## Rules

- **No fixed sleeps in Playwright tests.** Wait for what the user would see (`expect(locator).toBeVisible()`,
  `expect.poll`), for a response, or drive time with `page.clock`. A sleep before a check that something did *not*
  happen passes just as well when the code is broken: run the clock past the moment instead. Biome reports
  `waitForTimeout` in `apps/web/e2e` (`config/biome/no-wait-for-timeout.grit`).
- **No wall-clock budgets in correctness tests.** A shared CI runner misses them on correct code. Timing checks
  are classes named `*Timing`, which `jvmTest` and `testAndroidHostTest` leave out (`:shared:data:jvmPackTiming`
  and `:shared:ui:testAndroidHostTest -Paywabayan.timing` run them), or live in
  [tools/perf](../tools/perf/README.md).
- **Real data.** Tests that need the data pack skip themselves without one and fail when a pack is named
  (`-Paywabayan.packDir`, `QURAN_PACK_DIR`) but missing. The other tests use the frozen schemas in
  `tools/quran-data/schema` and build their own small databases.
- **Flaky tests are fixed, not retried.** Find the race and wait for the state that ends it. In CI Playwright
  retries a failed test only to record its trace: a test that passes on a retry fails the run
  (`failOnFlakyTests`).
- **iOS simulators are shared** (AGENTS.md): `check:changed` leases one through simpilot when it is installed, or
  uses `SIMPILOT_UDID`.

## Troubleshooting

- **iOS simulator tests hang at launch, at 0% CPU.** A simulator booted by a background service (a simulator pool)
  may not be allowed to read a checkout under `~/Documents`, `~/Desktop` or `~/Downloads`: macOS privacy controls
  block the test binary while it loads. Keep the checkout elsewhere, or give the service that boots the simulators
  access to that folder in System Settings → Privacy & Security.
- **detekt fails with `Could not initialize class com.intellij.ide.plugins.PluginEnabler`.** An intermittent
  failure of detekt 2.0 alpha in a Gradle daemon that has run other IntelliJ-based tools. Run it again with
  `--no-daemon`.
