---
paths:
  - "apps/benchmark/**"
  - "tools/perf/**"
  - "apps/android/src/release/generated/baselineProfiles/**"
---

# Measuring performance

A claim that something is faster or lighter needs numbers from before and after, and gives both: the same device, data
and scenario, and a release build, not a debug one. The commands and what each number can say are in
[tools/perf/README.md](../../tools/perf/README.md).

- **Frame times count on a physical phone only.** A simulator draws through the Mac, and an emulator compares two
  builds on that emulator and nothing more. Memory and CPU time may be compared on the same Mac.
- **Android:** `tools/perf/android-bench.sh` runs the Macrobenchmarks of `apps/benchmark` on the `benchmarkRelease`
  build, a separate app, so that a copy from the store is left alone. CI only compiles them.
- **iOS:** Instruments and `xctrace`; **web:** the Performance panel of Chrome and Lighthouse.
- The benchmarks drive the app through its Arabic labels, as a reader does. **A changed label or way to a screen
  breaks them**, and CI does not notice. They leave the app in the mushaf, on the page they ended on; keep the same
  page across the two builds.
- Keep the names of the trace sections that the tests look up: `decodePage`, `stackLines`, `layoutPageTexts` and
  `rasterInk`.

## The baseline profile

Android compiles ahead of time what `apps/android/src/release/generated/baselineProfiles` lists.
`BaselineProfileGenerator` in `apps/benchmark` writes it by walking through the main screens. Make it again after a
change to one of those paths, on Android 13 or newer and with the data pack, and commit the result. What the `.perf`
app holds decides which screens it meets: once a wird or a memorization was begun there, the profile has today's
portions and lacks the screens a new reader begins on. Those need a `.perf` app without either.

```sh
ANDROID_SERIAL=emulator-5554 ./gradlew :apps:android:generateBaselineProfile \
  -Paywabayan.packDir=<folder that holds quran-data> -Pandroid.injected.androidTest.leaveApksInstalledAfterRun=true
```
