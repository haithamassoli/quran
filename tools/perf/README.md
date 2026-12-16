# Performance measurements

AGENTS.md asks for numbers behind every claim that something is faster or lighter: the same device, build
variant, data and scenario, before and after. This folder holds what measures the iOS app on a simulator. All of
it needs macOS with Xcode and the data pack, and none of it runs in CI.

**What a simulator can measure.** It renders through the Mac's GPU, so frame times, hitches and texture uploads
measured on it say nothing about a phone: make no frame-time claim for iOS without a physical device. Memory
sizes (bitmap bytes, the app's physical footprint) and CPU timings compared on the same Mac are usable.

**Protocol.** Run "before" on the base branch and "after" on yours, with the same simulator model, pack and
commands, three times each, on a quiet Mac; report the median and the spread of both. Say "simulator" next to
every number.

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
  device panel), instead of `agent-device --session perf-ios --platform ios --udid <UDID>`.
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
