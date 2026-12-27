# Performance measurements

AGENTS.md asks for numbers behind every claim that something is faster or lighter: the same device, build
variant, data and scenario, before and after. This folder holds what measures the apps on phones (below,
"Phones"), the iOS app on a simulator, the page queries on the JVM and the tafsir segments on the host. All of it
needs the data pack, the iOS parts macOS with Xcode, and none of it runs in CI.

**What a simulator can measure.** It renders through the Mac's GPU, so frame times, hitches and texture uploads
measured on it say nothing about a phone: make no frame-time claim for iOS without a physical device. Memory
sizes (bitmap bytes, the app's physical footprint) and CPU timings compared on the same Mac are usable.

**Protocol.** Run "before" on the base branch and "after" on yours, with the same simulator model, pack and
commands, three times each, on a quiet Mac; report the median and the spread of both. Say "simulator" next to
every number.

## Phones

Frame times, hitches and startup are measured on physical phones only, a release build on each, with the real
data pack. Use phones set aside for it, not someone's daily phone, and leave their settings alone.

**Conditions.** Write down with every result: the phone, its OS, battery level and temperature, whether it is
charging, and its thermal status (`adb shell dumpsys battery`, `adb shell dumpsys thermalservice`). Run before and
after in the same session, on the same phone and in the same conditions, and report the median and the spread of
both. On Android, also check the display's refresh rate in the traces: a phone with an adaptive rate may run one
session at 60 Hz and the next at 120 Hz, which changes late frames and overruns but not the frame CPU time. The
frame timeline gives it per frame:

```sql
SELECT dur / 1e6 AS frame_ms, count(*) FROM expected_frame_timeline_slice GROUP BY 1
```

### Android: Macrobenchmark

`android-bench.sh` builds `benchmarkRelease` (R8, baseline profile) as the separate `.perf` app, so a store copy
on the phone is left alone, runs the Macrobenchmarks of `apps/benchmark` on it and prints a summary. Each test
keeps its Perfetto traces in the output folder; open them in [ui.perfetto.dev](https://ui.perfetto.dev) or query
them with Perfetto's trace processor.

```sh
ANDROID_SERIAL=<serial> sh tools/perf/android-bench.sh <out dir> SliderBenchmark 'PagerBenchmark#fastFling'
ANDROID_SERIAL=<serial> sh tools/perf/android-bench.sh <out dir> StartupBenchmark
```

- 10 iterations per test, the default, for a result you report; `PERF_ITERATIONS=3` checks that a scenario still
  runs.
- `FrameTimingMetric` gives frame CPU time and overrun; the trace-section metrics give the time spent in a
  section of the trace, Compose's own or one the app marks with `traceSection` (`designsystem/Performance.kt`).
  `SliderBenchmark` reports `TextAnnotatedStringNode:measure`, Compose's text layout, most of it the slider's
  preview card. The traces also mark each lift of the slider with `pageSliderLift`; lift-to-drawn is from that
  section to the start of the first `stackLines` after it, when the last line of the page jumped to is decoded.
- A message that arrives during a run pops up over the app, and the next tap of the test opens it. `adb shell cmd
  statusbar send-disable-flag notification-alerts` keeps the pop-ups in the shade, `none` in its place brings them
  back; it is a flag of the running status bar, not a setting of the phone.
- Startup: `StartupBenchmark` gives time to initial and to full display of cold starts. For warm and hot starts,
  after the benchmark left the `.perf` app installed, go home and run `adb shell am start -W -n
  com.haithamassoli.aywabayan.perf/com.haithamassoli.aywabayan.AppActivity` five to ten times (`-f 0x10008000`
  for a warm start, which recreates the activity); `LaunchState` says which one the system saw.

### iOS: Instruments

Install the Release configuration, signed, with the pack (`QURAN_PACK_DIR`) on the phone; Instruments attaches
only to an app it may debug, which a development-signed build is.

Release has the store app's ID, so installing it replaces a reader's own copy on the phone, and `devicectl device
info apps` does not list store apps without `--include-all-apps`. Build it beside that copy instead, with
`BUNDLE_ID=com.haithamassoli.aywabayan.debug` as a build setting, and use the same ID in the commands below: as
`BUNDLE` for `ios-hitches.sh`, and after `--launch --`.

`agent-device` reads the app's accessibility tree around every gesture, on the main thread: while the index drawer
opened on an iPhone 11 that was half of the thread's time, and frames were late that are on time without it. For an
animation of a few hundred milliseconds, start it from a temporary `LaunchedEffect` in the app and log the frame
times (`withFrameNanos`) there.

It costs a launch as well: while its runner is up, iOS loads accessibility into every app that starts, which made a
launch on an iPhone 11 some 60 ms longer. Close the session and stop its daemon before you time launches.

- **Launch.** `xcrun xctrace record --template 'App Launch' --device <device> --time-limit 5s --output
  <out dir>/launch1.trace --launch -- com.haithamassoli.aywabayan`, three launches. Export the tables you need
  with `xcrun xctrace export --input <trace> --toc`, then `--xpath` on a table of the table of contents (for
  example `life-cycle-period`, `time-profile` or `FsSyscall`).
- **Hitches.** `ios-hitches.sh` records the Animation Hitches template, attached to the running app, while it
  scrubs the page slider in three drags (as `SliderBenchmark` does) or swipes 20 pages, three runs by default:

  ```sh
  sh tools/perf/ios-hitches.sh <device> <out dir> scrub
  sh tools/perf/ios-hitches.sh <device> <out dir> swipe
  ```

  `<device>` is the phone as `xcrun devicectl list devices` names it. The script finds the app's process from
  its bundle id (`ios-hitches.py pid`), so nothing about one phone is written in it. The scrub opens the
  card of the page slider and reads where its track is; the tap that shows the bars and the swipes default to an
  iPhone 11's screen in points, so on another phone set `CENTRE` and `SWIPE` (`sh tools/perf/ios-hitches.sh` lists
  them). Each run ends with a line `PERF hitches run=scrub1 hitches=… totalMs=… maxMs=…`, and for a scrub the page
  the slider ended on, which should be the same in every run.

## Simulator

Lease one from the shared pool and use only its UDID (global CLAUDE.md, the verify-ios skill). Keep the lease
alive with `simpilot heartbeat` and release it however the run ends:

```sh
simpilot acquire --project . --task minimal --owner perf
# ... SIMPILOT_UDID=<UDID>, SIMPILOT_TOKEN=<TOKEN>
simpilot release --token <TOKEN>
```

## Decode timings and bitmap sizes (Kotlin test)

`shared/ui/src/iosTest/kotlin/pack/LineMaskDecodeTiming.kt` decodes the 15 line masks of pages 1, 50, 300 and
604, stacked into each page's atlas, and both ornament sets with the production decoders: 3 warm-ups, then the median of 10 runs. It prints one
`PERF` line per page or set with the CPU time of a serial decode and the bytes of the decoded bitmaps
(width × height × bytes per pixel of their `ImageBitmapConfig`). Without a pack it skips itself.

```sh
./gradlew :shared:ui:iosSimulatorArm64ReleaseTest --tests '*LineMaskDecodeTiming*' --rerun \
  -Paywabayan.iosTestDevice=<UDID> -Paywabayan.packDir=<main checkout>/build/quran-pack
grep -ho 'PERF [^<]*' shared/ui/build/test-results/iosSimulatorArm64ReleaseTest/*.xml
```

- `iosSimulatorArm64ReleaseTest` links an optimised test binary; `iosSimulatorArm64Test` runs the debug one,
  which is not optimised. Each line says which one ran (`build=release|debug`).
- `-Paywabayan.iosTestDevice` runs the tests on that booted simulator; without it the Kotlin plugin boots one of
  its own, which a shared pool does not allow.
- `--rerun` because Gradle otherwise skips a test task whose inputs did not change.
- `-Paywabayan.packDir` names the folder that holds `quran-data` (or set `QURAN_PACK_DIR` to `quran-data`
  itself); Gradle forwards it to the test process as `SIMCTL_CHILD_QURAN_PACK_DIR`. When it is given, a missing
  pack fails the test.

Sample line: `PERF platform=ios build=release test=lineMasks page=300 lines=15 runs=10 medianMs=6.47
bytes=5011200 mib=4.78 config=Alpha8`.

## Memory of a reading session (Release app)

`ios-scenario.sh` builds the app in Release into `build/ios-derived-release` (with the Release Kotlin framework),
installs it, launches it cold and drives a fixed scenario with `agent-device`: back to the reading mode, page 300
through search, 20 fast swipes to the next pages, 10 s idle. `ios-footprint.sh` samples the app's physical
footprint every second meanwhile.

```sh
QURAN_PACK_DIR=<main checkout>/build/quran-pack/quran-data sh tools/perf/ios-scenario.sh <UDID> <out dir>
```

- `SKIP_BUILD=1` reuses the last Release build. `MEMORY_WARNING=1` then sends a memory warning
  (`ios-memory-warning.swift`) and idles 10 s more; it warns when the app did not log "Received memory warning.".
  With `AWAY=1` as well, the settings open first, so the warning arrives while the reader is off screen.
- `AGENT_DEVICE=<command>` drives the simulator with the `agent-device` command a harness bound to it (T3's
  device panel), instead of `agent-device --session perf-ios-<UDID> --platform ios --udid <UDID>`.
- The script checks that search opened page 300 and, at the end, writes the page the swipes reached to
  `pages.txt` (320 when every swipe turned a page).
- The last line is the result: `PERF footprint ... peakMib=… kernelPeakMib=… finalMib=…`. `peakMib` is the
  highest sample, `kernelPeakMib` the kernel's high-water mark since launch, which also catches a spike between
  two samples, and `finalMib` the footprint after the idle. `marks.csv` has the footprint after each step
  (launched, page300, swiped, idle, afterMemoryWarning), `footprint.csv` every sample, `vmmap-final.txt` the
  regions at the end.
- The app reopens on the last page read, so the `launched` step of the first run differs from the next ones,
  which all start on page 320: run each side once before the three runs you report.
- The logs hold accessibility labels and the slider's value only, no pack text. Keep `<out dir>` outside the
  repository all the same.

Sample run (iPhone 18 Pro simulator, iOS 27.2, `main`):

```
step launched: 214 MiB
step page300: 265 MiB
step swiped: 180 MiB
step idle: 171 MiB
reached page 320 after 20 swipes from 300
PERF footprint bundle=com.haithamassoli.aywabayan pid=91935 samples=30 seconds=31 peakMib=305.0 kernelPeakMib=317.7 finalMib=171.6
```

`ios-footprint.sh <UDID> <bundle id> <out dir> [seconds]` also works on its own, for a scenario you drive by
hand: without `[seconds]` it samples until the app exits or you press Ctrl-C, then prints the same summary.
`VMMAP_EVERY=<n>` adds `vmmap --summary` every n seconds; vmmap pauses the app while it reads, so it is off by
default.

`xcrun swift tools/perf/ios-memory-warning.swift <UDID>` sends a memory warning on its own: what Simulator's
Debug › Simulate Memory Warning does, through CoreSimulator's private API (`notifyutil -p
com.apple.system.lowmemory` reaches no app).

## Local reminder planning

Run the optimized Kotlin test on the leased simulator.

```sh
./gradlew :shared:ui:iosSimulatorArm64ReleaseTest --tests '*ReminderTiming*' --rerun \
  -Paywabayan.iosTestDevice="$SIMPILOT_UDID"
grep -ho 'PERF reminders [^<]*' shared/ui/build/test-results/iosSimulatorArm64ReleaseTest/*.xml
```

The test compares planning 40 days then taking 60 notifications with stopping when 60 are ready.
It alternates both paths on the same date in Amman with 32 daily reminders, all five prayers,
Iqama and after-prayer adhkar. It checks that the requests match before reporting 11 samples
in microseconds after three warmups. The measurement excludes resource loading, OS delivery and
audio playback. Use a physical phone to measure power consumption.

## Page loads on the JVM

`shared/data/src/jvmTest/kotlin/pack/PageLoadTiming.kt` loads the 604 pages of the real pack once to warm up,
then times each `page()` of a fresh `SqliteMushafRepository`, the queries without its cache. It fails when the
95th percentile reaches 20 ms or the slowest page 250 ms, and prints one `PERF` line.

A wall-clock budget fails on a busy machine as easily as on slow code, so `jvmTest`, and with it CI and
`pnpm check:changed`, leaves out every `*Timing` class; the `jvmPackTiming` task runs them and nothing else, on
every call:

```sh
./gradlew :shared:data:jvmPackTiming -Paywabayan.packDir=<main checkout>/build/quran-pack
grep -ho 'PERF [^<]*' shared/data/build/test-results/jvmPackTiming/*.xml
```

Without `-Paywabayan.packDir` (or `QURAN_PACK_DIR`) it looks in `build/quran-pack` and skips itself when no pack is
there. The correctness checks of the pack stay in `RealPackTest`, under `jvmTest`:
`./gradlew :shared:data:jvmTest --tests '*RealPackTest' -Paywabayan.packDir=<main checkout>/build/quran-pack`.

Sample line (M-series Mac, JDK 21): `PERF platform=jvm test=pageLoad pages=604 averageMs=0.107 p95Ms=0.139
maxMs=0.586`.

## Tafsir segments on the host

`shared/ui/src/androidHostTest/kotlin/study/TafsirSegmentTiming.kt` times what highlighting adds to opening a
tafsir: finding the segments a reader can highlight and placing them in the text's chunks. It uses the longest
entry of the pack, الطبري on 2:196 (169,857 characters), and the الطبري entries of page 36 (235,532 in all). For
each one it prints a `PERF` line with the median of 11 runs of the parse alone, the parse with the segments, their
difference, and the keys the collection compares (`studySegmentKeys`). It fails when the segments take 100 ms for
the entry or 150 ms for the page. It reads the texts with the `sqlite3` command line tool.

`testAndroidHostTest` leaves out every `*Timing` class; `-Paywabayan.timing` runs them and nothing else:

```sh
./gradlew :shared:ui:testAndroidHostTest -Paywabayan.timing -Paywabayan.packDir=<main checkout>/build/quran-pack
grep -ho 'PERF [^<]*' shared/ui/build/test-results/testAndroidHostTest/*.xml
```

Sample line (M-series Mac, JDK 21): `PERF platform=androidHost test=tafsirSegments text=tabariPage36 entries=6
chars=235532 segments=4469 runs=11 parseMs=10.12 parseAndSegmentMs=14.55 segmentMs=4.43 keysMs=12.80`.
