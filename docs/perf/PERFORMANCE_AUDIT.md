# Native performance audit: Android and iOS

Scope: the Android and iOS apps (`shared/core`, `shared/data`, `shared/ui`, `apps/android`, `apps/ios`). The web app
is out of scope. Base commit: `245fbb72` (main). Audit date: 2026-12-17.

Every number below was measured unless it says **estimate**. "Host" means the Mac, which says nothing about a phone
on its own; host numbers are given only where the phone number is also given, or as a relative comparison of two
queries on the same data.

## How it was measured

| | Galaxy S23 (SM-S911U1, Android 17, adaptive refresh up to 120 Hz) | iPhone 11 (iPhone12,1, 60 Hz) |
|---|---|---|
| Build | `benchmarkRelease` (R8, baseline profile, `.perf` package) with the real data pack | Release configuration, signed, real data pack |
| Startup | Macrobenchmark `StartupBenchmark#coldBaselineProfile`, 5 iterations; `am start -W` for warm and hot | Instruments *App Launch* template, 3 launches |
| Frames | Macrobenchmark `FrameTimingMetric` + Perfetto traces, 3 iterations per scenario (`tools/perf/android-bench.sh`) | Instruments *Animation Hitches* template, 3 runs per scenario |
| CPU, I/O | Perfetto trace processor queries on the benchmark traces | Instruments *Time Profiler* and *File System* tables from the launch traces |
| Memory | `dumpsys meminfo` during a 120-swipe session, idle, background and resume | `agent-device perf memory sample` (xctrace activity monitor) during a 40-swipe session |
| SQL | The production queries run against the shipped `quran-core.db` with `app_process` on the S23, and with SQLite on the host | Same pack, host only |

Device conditions: S23 at 95 % battery, charging, thermal status 0, battery 27.4–29.7 °C over the run; iPhone on
the same Wi‑Fi, unlocked, the release app reopened on page 300. The raw traces and logs stayed on the measuring machine and are not
committed; the measuring scripts that last are in `tools/perf` (its README, "Phones").

**Limits.** Network was not throttled on the phones (their settings were left alone); interrupted and failed
downloads were exercised through the existing `ListeningLibraryTest` and `RealPackTest` JVM suites instead (27 tests,
all passing). Long sessions were limited to 120 page swipes on the S23 and 40 on the iPhone, which is enough to see
a plateau but not to rule out a slow leak over hours. Battery drain and thermals over a long session were not
measured.

## Baseline

### Startup

| Metric | Device | Result |
|---|---|---|
| Cold start, time to initial display | S23 | median **296.6 ms** (5 runs) |
| Cold start, time to full display (`reportFullyDrawn`) | S23 | median **534.3 ms** (5 runs) |
| Warm start (`am start -W`, activity recreated) | S23 | median **93 ms**, 56–116 ms (10 runs) |
| Hot start (`am start -W`, activity reused, OS reports `HOT`) | S23 | median **84 ms**, 55–93 ms (5 runs) |
| Launch to end of first frame | iPhone 11 | **247.3, 251.9, 184.4 ms** (3 runs) |
| Initial frame duration | iPhone 11 | 55.9, 83.6, 44.8 ms |
| App CPU during a cold start | S23 | 882–894 ms across all threads, 374–382 ms on the main thread |

### Frames (S23)

Every baseline frame trace ran with a 16.67 ms frame timeline: the panel's adaptive refresh stayed at 60 Hz
during these runs, although its peak rate is 120 Hz. Later runs on the same phone ran at 120 Hz (8.33 ms), so late-frame
percentages are only comparable between runs at the same rate; frame CPU times are comparable across them. (The
first draft of this audit said 120 Hz here; the implementation review caught it.)

| Scenario | Frames | Late frames | Frame CPU P50 / P90 / P99 | Overrun P99 |
|---|---|---|---|---|
| Index lists fling | 3,036 | 0.72 % | 5.2 / 8.1 / 11.9 ms | −1.8 ms |
| Search results fling | 239 | 1.26 % | 5.2 / 7.5 / 15.5 ms | 0.8 ms |
| Page fast fling | 305 | 3.61 % | 4.9 / 8.3 / 24.0 ms | 13.1 ms |
| Tafsir fling and swipe | 167 | 4.79 % | 5.3 / 8.9 / 17.5 ms | 3.9 ms |
| Text mushaf fling and swipe | 353 | 7.08 % | 4.8 / 10.0 / 26.4 ms | 12.9 ms |
| **Page slider scrub** | 579 | **31.61 %** | **12.9 / 17.7 / 20.0 ms** | 10.6 ms |

A recheck of the slider (3 more runs, later) gave frame CPU P50 12.4 ms and overrun P90 2.6 ms: the same picture.

### Hitches (iPhone 11, 60 Hz)

| Scenario | Run 1 | Run 2 | Run 3 |
|---|---|---|---|
| Page slider scrub (three drags, as in the Android benchmark) | 1 hitch, 16.7 ms | 0 | 0 |
| 20 page swipes | 0 | 0 | 0 |

### Memory

| Moment | S23 total PSS | iPhone 11 resident |
|---|---|---|
| Reader open | 174 MB | 151 MB |
| During page swiping | 290, 290, 290, 290, 296, 290 MB (after each 20 swipes) | 246, 264, 270, 273 MB |
| After 12–15 s idle | 184 MB | 244 MB |
| Background | 183 MB (60 MB swapped) | — |
| Resumed | 159 MB | 248 MB |

The S23 graphics share during swiping is 162–168 MB of the 290 MB. Memory plateaus during swiping and falls back
when idle on both phones: no sign of a leak in these sessions.

### Size

| | Size | Largest parts |
|---|---|---|
| Android universal APK (`benchmarkRelease`) | 282.3 MB | page line images 100.2 MB; native libraries 159.7 MB over four ABIs (ONNX Runtime 36.3 MB per ABI); `quran-study.db` 10.7 MB |
| iOS app bundle | 269.6 MB | data pack 165.4 MB; app binary 97.6 MB |

Play receives an App Bundle (`android-release.yml`), so a phone downloads one ABI only.

## Findings

Severity is about what a reader feels, then how often. No finding is **Critical**: nothing blocks the main thread
for long enough to freeze the app, and no measurement showed a leak. Severities and root causes here are the ones
after the review with Claude Opus 5.5 (see [PERFORMANCE_PLAN.md](PERFORMANCE_PLAN.md), "Review"), which corrected
F1, F3, F4 and F5 and added F11, F12 and the main-thread decode in F2.

### F1 — High — The page slider misses a third of its frames on the S23

- **Description.** While the thumb is dragged, the preview card over the slider shows the page's surahs and its
  page and juz. On the S23, 31.6 % of the frames during a scrub are late, against 0.7–7.1 % in every other scenario,
  and the median frame costs 12.9 ms of CPU, against 4.8–5.3 ms elsewhere.
- **Root cause.** Measuring the surah line of the preview card on the main thread. The line uses
  `TextAutoSize.StepBased(13.sp, 18.sp)`, which lays the text out 6 times per measure (5 bisection probes and one
  step up), and each probe shapes the text again because the library resets the paragraph intrinsics whenever it
  changes the style's font size. The line changes whenever the thumb crosses into another surah: 90 of the 195
  frames in each run. Those frames:
  - spend 278–304 ms per run in `TextAnnotatedStringNode:measure` (about 3.3 ms each), 540 of the 971
    `TextLayout:initLayout` calls;
  - average 9.7–10.5 ms of main thread per `doFrame`, against 2.2 ms for the other frames;
  - are 21 of 22, 29 of 31 and 28 of 30 of the late frames in the three runs.

  The page line («الصفحة ٣٠٠ · الجزء ١٥») and the page number change on nearly every frame too, but they cost
  0.7 ms each and the frames that only measure them fit the budget.
- **Where.** `PagePreviewCard` in `shared/ui/src/commonMain/kotlin/reader/ReaderBottomBar.kt` (the `BasicText`
  with `autoSize` near line 383); `SurahTickSlider` and `PageSlider.kt`.
- **Not a separate cost.** `Record View#draw()` (689 ms per run) contains 568–614 ms of the layout above, because
  Compose measures inside `dispatchDraw`; drawing itself (`AndroidOwner:draw`) is about 0.5 ms per frame, and no
  RenderThread frame exceeds the budget except those uploading a new page's bitmap (F10).
- **Impact.** Visible stutter of the preview card and the thumb at each surah boundary while scrubbing on Android:
  the late frames above were measured at 60 Hz, and at 120 Hz the budget halves. The benchmark drags fast (about 5 pages per frame), so 31.6 % is a stress figure; a slower drag
  crosses fewer boundaries per second but pays the same 10 ms for each. The iPhone 11 at the same 60 Hz shows at
  most one hitch per run, so this is Android-specific in practice.
- **Recommended solution.** A `TextAutoSize` that lays the line out once at 18 sp. If it fits — every single-surah
  page and most others — the size StepBased would choose is fully determined by its arithmetic, so it computes that
  size without laying out again (a second layout only when float rounding makes it differ from 18 sp). If the line
  overflows, it delegates to `StepBased` itself. The chosen size, and so the look, is the same as today.
- **Expected improvement (estimate).** Surah-change frames from about 10 ms to about 7–8 ms of main thread, within
  a 120 Hz frame; `TextAnnotatedStringNode:measure` from about 290 ms to under 90 ms per run.
- **Complexity / risk.** Low to medium. The all-fit arithmetic copies the library's (foundation 1.14.0-alpha02 on
  Android, 1.13.0 on iOS) and must be checked again when Compose is upgraded; golden tests pin it. A wrong copy of
  the overflow check would pick a different size for long lines.
- **Verification.** `SliderBenchmark#scrub` on the S23, 10 iterations before and after: the sum of
  `TextAnnotatedStringNode:measure` per run, late frames, frame CPU; screenshots of the preview card for a
  one-surah page and page 595 (three surahs) on both phones, compared with the baseline.

### F2 — High — Every launch encodes the widget artwork as a PNG on the main thread

- **Description.** When the listening controller restores its state at launch, `ListeningWidgets` draws the surah's
  cover for the home-screen widgets and hands it to the platform, which encodes a PNG on the main thread.
- **Evidence.** S23: `Bitmap.compress` on the main thread in **5 of 5** cold starts, **25.5–28.7 ms** each, right
  after the reader reports fully drawn. iPhone 11: in both profiled launches, `encodeToPng` took 14–15 ms of main
  thread and `showArtwork` 16 ms, counted on the 1 ms sampler. (The first draft said 28–30 and 32 ms: these traces
  hold a 1 ms and a 5 ms sample stream, and it counted the rows of both.) On the S23 this happens **with no
  widget placed**.
- **Root cause.** `AndroidListeningWidgets.showArtwork` always compresses and writes the cover to disk, even when
  `ids()` is empty; the iOS `widgetSink().showArtwork` calls `encodeToPng()` before handing `NSData` to Swift; both
  run on `Dispatchers.Main.immediate` (the `ListeningWidgets` scope). The 1024→360 px scale in `widgetCover` also
  runs on main.
- **Where.** `shared/ui/src/commonMain/kotlin/listening/ListeningWidgets.kt` (`ListeningWidgets.draw`,
  `widgetCover`, `scaled`), `shared/ui/src/iosMain/kotlin/listening/RecitationWidgetHost.ios.kt`,
  `apps/android/src/main/kotlin/com/haithamassoli/aywabayan/listening/ListeningWidgets.kt`
  (`AndroidListeningWidgets.showArtwork`), `apps/ios/iosApp/RecitationWidgets.swift`.
- **Impact.** A main-thread stall of 25–29 ms on the S23 (two to four frames at 120 Hz, one or two at 60 Hz) and
  about 20 ms on the iPhone (`showArtwork`, which contains the encode, plus `widgetCover`), in the first second
  after every launch, which is when the reader first touches the page.
- **The same pattern elsewhere (code, not measured).**
  - During playback on iOS, `NowPlayingArtwork.show` (`shared/ui/src/iosMain/kotlin/listening/PlatformPlayer.ios.kt`,
    about line 542) encodes a 720 px PNG, four times the widget's pixels, on the main scope at every change of surah.
  - At every launch, `AndroidListeningWidgets.render()` calls `coverOf()` before it looks for placed widgets, and
    `coverOf()` decodes `listening-widget-cover.png` with `BitmapFactory.decodeFile` on the main thread. The S23
    startup traces show it as `decodeFileDescriptor`, **4.9–8.0 ms in 5 of 5 cold starts**, inside the first
    composition. The bitmap is thrown away when no widget is placed. (Attributed through the trace's class loads
    with the release `mapping.txt`.)
- **Recommended solution.**
  - In the common `ListeningWidgets.draw()`, scale and encode on `Dispatchers.Default` after `cover(surah)`. The
    artwork cache stays on main. Then hand the bitmap and the PNG bytes to the sink back on main, after the existing
    `drawn != surah` check.
  - Android writes the bytes to a temporary file, renames it, and only then records the surah, in that order on
    one background executor.
  - `render()` looks for placed widgets before it decodes anything.
  - iOS Now Playing encodes off main too.
- **Expected improvement.**
  - `Bitmap.compress`, `encodeToPng` and `decodeFileDescriptor` no longer run on the main thread: from 25–29 ms
    (S23) or 14–15 ms (iPhone) and 5–8 ms to 0 ms.
  - The first-composition frame is 5–8 ms shorter. The rest of the work runs after the first frame.
- **Complexity / risk.** Low. Risks:
  - A stale cover reaching a widget after a quick change of surah: the check must stay after the background work,
    on main.
  - The iOS host is `@MainActor`, so it must keep being called on main.
  - A crash between the write and the preference: hence write, rename, then record.
- **Verification.**
  - S23 startup Perfetto traces: no `Bitmap.compress` or `decodeFileDescriptor` on the main thread.
  - iPhone App Launch traces: no `encodeToPng` on the main thread.
  - `ListeningWidgetsTest` passes.
  - On the emulator, place a widget and check the cover while changing surahs quickly.

### F3 — Medium (correctness) — Cancelling and resuming a download can run two writers at once

- **Description.** `ListeningStore.cancel` cancels the job; `download` starts a new one as soon as the old job is
  no longer `isActive`, which is immediately, while the cancelled job may still be writing a file until it reaches
  its next suspension point. `remove` already joins the previous job; `download` does not.
- **Where.** `shared/ui/src/commonMain/kotlin/listening/ListeningStore.kt` (`download`, `cancel`);
  `shared/data/src/commonMain/kotlin/listening/FetchClip.kt` (the `.part` file).
- **Impact.** Per-ayah reciters are safe: their writes run under the disk mutex. Per-surah reciters write
  `N.mp3.part` outside it, so the cancelled job's cleanup can delete the new job's partial file; the new job's
  rename then fails and the download shows as failed. No silent corruption. The class comment promises "each
  reciter has at most one writer". Found during the audit; not a speed problem.
- **Recommended solution.** Join the previous job before the new download starts, as `remove` does.
- **Complexity / risk.** Low.
- **Verification.** A unit test with a fake library whose download keeps writing after cancellation and records
  overlapping writers.

### F4 — Low — Opening the reader lists 57 reciter folders and re-resolves the iOS audio folder each time

- **Description.** `ListeningStore.init` asks `ListeningLibrary.downloaded` for each of the 57 reciters.
- **Evidence.** iPhone 11 launch traces: **415** file system calls under `downloaded` per launch, including 104
  `mkdirat`, 104 `fstatat64`, 103 `stat64` and 103 `open` — the same count in both traces — with nothing
  downloaded. They run on a worker thread, alongside the first page decodes, and sum to 25–27 ms of syscall time
  spread over about 200 ms.
- **Root cause.** Two things. Each count lists the reciter's own folder, so 57 listings, nearly all of missing
  folders. And on iOS every call of the audio directory provider resolves Application Support with
  `URLForDirectory(..., create = true)`, which makes and checks the folder again each time: the `mkdirat` and stat
  calls, about two per reciter.
- **Where.** `ListeningStore.kt` (`init`), `shared/data/src/commonMain/kotlin/listening/ListeningLibrary.kt`
  (`downloaded`, `root`), `AyahRecitations.kt` and `SurahRecitations.kt` (`recordings`, `saved`),
  `shared/data/src/iosMain/kotlin/di/PlatformDataModule.ios.kt` (`AUDIO_STORAGE_DIR`,
  `applicationSupportDirectory`).
- **Recommended solution.** Resolve the iOS directory once and remember it. List the recitations root once and
  count only the reciters that have a folder.
- **Expected improvement.** From 415 to a handful of calls (one listing plus one per downloaded reciter) with no
  downloads; no visible change, less I/O while the first page decodes.
- **Complexity / risk.** Low to medium: the counts must stay right for partial and per-surah downloads, and for a
  download that starts while the inventory runs.
- **Verification.** iPhone File System table: calls under `downloaded` per launch; the listening JVM tests.

### F5 — Medium — Page jumps on Android queue on the AssetManager lock

- **Description.** After a jump (slider lift, search result, index), the reader decodes the new page and its
  neighbours: 45 line images in parallel on `Dispatchers.Default`.
- **Evidence.** In one S23 scrub run, worker threads spent **~760 ms** in "Lock contention on a monitor lock", all
  of it in `AssetManager.open`, with up to 20 waiters; 135 `decodePage` slices took 529 ms.
- **Root cause.** `AssetManager.open` is synchronized, and the pack's line images are APK assets
  (`shared/data/src/androidMain/kotlin/pack/AssetPack.kt`). Each read runs in `withContext(Dispatchers.IO)`
  (`BundledPackFiles.read`), so a jump starts up to 45 IO threads that queue on one lock while the decodes wait for
  their bytes. The 45 decodes of a jump span 54–63 ms, against about 22 ms if their 176 ms of decode CPU were spread
  over the 8 cores.
- **Impact.** Longer time from lift to a drawn page. Not yet measured directly as time to page.
- **Recommended solution.** Measure lift-to-drawn first. Then limit the pack reads, not the decodes: a small
  `limitedParallelism` for the asset reads, or one IO call per page. The `PackImageCache` KDoc rejects throttling
  the page on screen, so the change must show that the page on screen arrives sooner, not later.
- **Complexity / risk.** Medium; Android only.
- **Verification.** Lift-to-drawn time in `SliderBenchmark` traces must improve; lock contention must fall;
  `PagerBenchmark#fastFling` must not regress.

### F6 — Low — Ayah texts for tafsir and sharing are read with a full table scan

- **Description.** `loadAyahTexts(surah, ayahs)` filters `ayah` on `surah = ? AND ayah BETWEEN ? AND ?`, which has
  no index: `SCAN ayah` plus a temporary B-tree for the order.
- **Evidence.** On the S23 (SQLite 3.50.6, the shipped `quran-core.db`), reading all 668 page-surah spans took
  763–808 ms with the current query and 26–32 ms with an `ayah_key BETWEEN` range on the integer primary key: about
  **1.14 ms → 0.04 ms per call**, with identical rows in identical order. Host: 1,244 ms → 11.6 ms per sweep.
- **Where.** `shared/data/src/commonMain/kotlin/study/StudyQueries.kt` (`loadAyahTexts`, about line 169).
- **Impact.** About 1 ms per tafsir or share open, off the main thread. Small, but the fix is one query.
- **Recommended solution.** Query `ayah_key BETWEEN surah*1000+first AND surah*1000+last ORDER BY ayah_key`, after
  clamping the range to 1..999. Without the clamp an open range would overflow into a negative key or reach into
  the previous surah.
- **Complexity / risk.** Low; the key encoding must match `AyahKey.dbKey` (`surah * 1000 + ayah`, `sqlite/Keys.kt`).
- **Verification.** A test on the real pack that compares both queries for every span; the S23 probe.

### F7 — Low — The quiz rebuilds its similarity index for every answer

- **Evidence.** A ten-question "similar" deck: 167–178 ms total on the host JVM to find the ten partners, because
  `quizSimilar` builds `SimilarPassages` over all 6,236 ayahs for each one. Off the main thread
  (`Dispatchers.Default` in `QuestionSheet`). The same partners were saved for the retest.
- **Where.** `shared/core/src/commonMain/kotlin/practice/Review.kt` (`quizSimilar`), `QuestionSheet.kt` (about line
  219), `Drill.kt`.
- **Recommended solution.** Build the index once per deck and reuse it.
- **Expected improvement.** About 15 ms less per answer on the host (estimate for the phone: more).
- **Risk.** Low. The web app calls `quizSimilar` (`apps/web/src/reader/practice/quiz.tsx`), so its signature
  stays; the native side reuses one `SimilarPassages` per deck.

### F8 — Low — The marks list reads one word at a time with six joins

- **Evidence.** Host, 1,000 synthetic marks: 17.4 ms with the per-word query, 3.6 ms with batched text-only reads;
  same labels.
- **Where.** `MarksSheet` in `shared/ui/src/commonMain/kotlin/reader/PracticeDialogs.kt` (about line 79),
  `RecitationReview.kt` (about line 84), `StudyRepository.textOf`.
- **Recommended solution.** One batched query that returns only the text.
- **Risk.** Low. Only users with hundreds of marks would notice, and the evidence is synthetic host data: not
  planned without a phone measurement.

### F9 — Low — Saved-ayah badges load every note body

- **Evidence.** Host, 12,472 synthetic saved rows with 512-character notes: `SELECT *` 14.3 ms; selecting the key
  columns only (covering index) 5.3 ms.
- **Recommended solution.** Select the columns the badges use.
- **Risk.** Low. Only large note collections are affected, and the evidence is synthetic host data: not planned
  without a phone measurement.

### F10 — Low — Occasional texture uploads stall a frame after a page appears (S23)

- **Evidence.** `Bitmap#prepareToDraw 1440x3508` on the RenderThread, 9 per scrub run, up to 17.9 ms; the main
  thread waits in `postAndWait` 19.6–24.4 ms once per text mushaf run. Behind the P99 overruns of the fling
  scenarios (12.9–13.1 ms).
- **Recommended action.** Investigate only. The page atlas has to reach the GPU; any change (smaller atlases, earlier
  upload) needs its own measurement.

### F11 — Low (to measure) — Android widgets receive their cover bitmaps again on every ayah

- **Description (code, not measured).** With a widget placed, `AndroidListeningWidgets.render()` runs on every
  ayah. It makes three `getAppWidgetIds` binder calls and sends full `RemoteViews`, including 360 px ARGB covers
  (about 518 KB each, plus rounded and blurred copies), although the cover changes only with the surah.
- **Where.** `apps/android/.../listening/ListeningWidgets.kt` (`render`, `ids`), `ListeningWidgetViews.kt`.
- **Recommended action.** Measure the binder payload and main-thread time per ayah on the emulator with a widget
  placed (not on personal phones). If it matters, send the ayah text and progress with `partiallyUpdateAppWidget`
  while the surah is unchanged, and keep full updates for a surah change, play/pause/failed and `refresh()`.

### F12 — Low — The prayer city list is parsed on the main thread at process start

- **Evidence.** Inside `bindApplication` (120 ms) on the S23, `AndroidReminders.attach()` →
  `ReminderSettings.place()` → the `locations` lazy → `runBlocking` opens and parses `prayer_cities.tsv` (471 rows):
  about 5 ms per cold start (106.6 → 111.6 ms and 105.8 → 110.5 ms in two traces).
- **Where.** `shared/ui/src/commonMain/kotlin/reminders/PrayerCity.kt` (about line 42).
- **Recommended action.** Only if cheap and behaviour-preserving: resolve the place lazily off the main thread, or
  keep the chosen city's coordinates in settings.

## Measured and not worth changing

- **Search and drills load all 6,236 ayahs** (`SqliteSearchRepository.searchableAyahs`): 8.6 ms on the S23,
  once per sheet, and the similarity features need every ayah.
- **Index drawer state rebuilt after page changes** (`IndexState`): 0.25–1.27 ms per run in the slider traces.
- **Cold start**: 297 ms to the first frame and 534 ms to full display on the S23 with a baseline profile already in
  place. Besides F2 and F12, about 100 ms of the time to full display is RenderThread shader compilation
  (`postAndWait` 101.7–116 ms, `shader_compile` with cache misses). Macrobenchmark's cold mode drops the shader cache
  before each iteration, so an ordinary relaunch does not pay it; the first launch after an install or update does.
  No action.
- **Memory**: plateaus and returns when idle on both phones.
- **APK size**: Play serves one ABI. The universal APK on the GitHub release carries all four (93 MB of x86
  libraries) and could be split later; out of scope for speed.

## Platform summary

- **Both:** F2 (artwork PNGs on main), F3 (download writers), F4 (inventory I/O), F6–F9 (queries).
- **Android only:** F1 in practice (late frames on the S23 at 60 Hz, where the iPhone 11 at 60 Hz shows at
  most one hitch; the iOS cost of the measure itself was not profiled); F5 (`AssetManager` lock); F10; F11
  (widget updates); F12 (prayer cities at process start).
- **iOS only:** nothing beyond the shared items. The iPhone 11, the older and slower phone, handles the measured
  interactions without hitches at 60 Hz.
