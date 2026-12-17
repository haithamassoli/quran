# Native performance results

The outcome of [PERFORMANCE_AUDIT.md](PERFORMANCE_AUDIT.md) and [PERFORMANCE_PLAN.md](PERFORMANCE_PLAN.md) on the
Android and iOS apps. Base `245fbb72` (main), branch `refactor/native-performance-audit`. Every number here was
measured on the phone named next to it unless it says **host** or **estimate**. The raw traces and logs stayed on
the measuring machine and are not committed; the scripts that last are in `tools/perf`.

## Summary

- **The page slider (F1)** lays the preview card's surah line out once per surah change instead of six times.
  On the Galaxy S23 the text measure of a scrub fell by 73–74 % and the surah-change frames got 20–22 % cheaper.
  At 60 Hz the late frames fell from 28.7 % to 12.3 %.
  - This meets the plan's targets for late frames (≤ 15 %), measure (≤ 100 ms) and the surah-change frame
    (≤ 8 ms), the last narrowly. The frame CPU median (11.9 ms against ≤ 10 ms) is still missed.
  - The surah name is now 18 sp wherever it fits. On the S23 at font scale 0.9 that is 0.25 sp larger than on main,
    where the library's rounding gave 17.75 sp. That was a review decision ("PR review" below); the rest of the
    card is pixel for pixel the same.
- **Startup (F2)** no longer encodes or decodes the widget cover on the main thread:
  - S23: `Bitmap.compress` (22–27 ms) and `decodeFileDescriptor` (5–20 ms) are gone from the main thread in 5 of 5
    cold starts.
  - iPhone 11: `encodeToPng` (14–15 ms) is gone from the main thread in 3 of 3 launches.

  Cold-start TTID and TTFD on the S23 are unchanged within noise. The iPhone 11's launch to first frame was
  shorter (167–209 ms against 184–252 ms), measured in a different session than the baseline.
- **The iOS reciter inventory (F4)** makes 0 file system calls at launch instead of 415.
- **Correctness (F3).** A cancelled download is now awaited before it resumes, so a reciter never has two
  writers, also when a resumed download is itself cancelled while it waits. Two unit tests, one cancel and two
  cancels in a row, fail on the old code and pass on the new.
- **Small fixes, measured off the main UI path:**
  - Ayah texts read by key range (F6): 26–32 ms against 763–808 ms for all 668 spans on the S23.
  - The quiz builds its similarity index once per deck (F7): 17–18 ms against 146–152 ms for ten answers on the
    host.
- **Measured and not shipped.** The asset-read limit (F5) improved lift-to-drawn by 10.8 %, below the plan's
  15 % bar, so it was reverted. Partial widget updates (F11) measured too cheap to matter on the emulator.
- **No regression measured.** The other frame scenarios, memory, starts and app size were checked:
  - Frame CPU P50 stayed within 0.3 ms in every other scenario.
  - Memory and app size: unchanged on both platforms.

  Two results are not clean:
  - The iPhone 11 scrub had 2 hitches in one of five runs, against the plan's "≤ 1 per run". The other runs had 0
    or 1, the baseline 0 or 1.
  - S23 warm starts were 5 ms slower at the median, which a permutation test does not separate from noise
    (p = 0.26).

**Corrections to the earlier documents**, found during validation and fixed in them:
- The S23 baseline frames ran at 60 Hz, not 120 Hz.
- The iPhone's `encodeToPng` baseline was 14–15 ms, not 28–30 ms; the first count included two sample streams.

## Results

On the S23, before and after were measured in the same session on the same phone:
- the slider rows are the final code against main, measured back to back after the PR review;
- the other benchmarks ran on main first, then on the branch before the review;
- starts and memory alternated between the builds over two rounds, also before the review.

The review's other changes leave the paths those rows measure alone, except for the Android widget's cover writes.
Those now skip stale covers on the background executor, and only when several are queued.

The iPhone before figures are the audit's baseline from earlier the same day, with the same phone, build
configuration and page. Status is the plan's target when it set one.

| Metric | Device | Before | After | Improvement | Status |
|---|---|---|---|---|---|
| Slider scrub: late frames (60 Hz) | S23 | 28.69 % | 12.28 % | −57 % | Met (target ≤ 15 %) |
| Slider scrub: frames with App Deadline Missed, median per run (60 Hz) | S23 | 25 | 10 | −60 % | Improved |
| Slider scrub: `TextAnnotatedStringNode:measure` per run (60 Hz) | S23 | 288.5 ms | 75.0 ms | −74 % | Met (target ≤ 100 ms) |
| Slider scrub: text layouts per run (60 Hz) | S23 | 930 | 480 | −48 % | Improved |
| Slider scrub: main-thread `doFrame` of a surah-change frame (60 Hz) | S23 | 10.01 ms | 7.80 ms | −22 % | Met, narrowly (target ≤ 8 ms) |
| Slider scrub: `measureAndLayout` per run (60 Hz) | S23 | 626 ms | 418 ms | −33 % | Improved |
| Slider scrub: frame CPU P50 / P90 / P99 (60 Hz) | S23 | 12.8 / 17.3 / 20.0 ms | 11.9 / 14.8 / 17.5 ms | −7 % / −14 % / −13 % | Missed P50 (target ≤ 10 ms) |
| Slider scrub: `TextAnnotatedStringNode:measure` per run (120 Hz) | S23 | 211.6 ms | 57.8 ms | −73 % | Met (≤ 100 ms) |
| Slider scrub: main-thread `doFrame` of a surah-change frame (120 Hz) | S23 | 7.58 ms | 6.06 ms | −20 % | Met (≤ 8 ms) |
| Slider scrub: frame CPU P50 / P90 / P99 (120 Hz) | S23 | 9.2 / 12.9 / 14.9 ms | 9.4 / 11.3 / 13.7 ms | +2 % / −12 % / −8 % | Improved tail |
| Slider scrub: frames with App Deadline Missed, median per run (120 Hz) | S23 | 10 | 7.5 | −25 % | Improved |
| Slider scrub: hitches per run | iPhone 11 | 1, 0, 0 | 0, 1, 1, 0, 2 | — | Missed once (target ≤ 1; one run of five had 2) |
| Preview card, six thumb positions | S23 | 17.75 sp surah name | 18 sp surah name; page line and card pixel-identical | — | Changed on purpose (PR review) |
| Cold start TTID, median of 5 | S23 | 315.4 ms | 312.9 ms | −0.8 % | Met (within ±5 %) |
| Cold start TTFD, median of 5 | S23 | 607.3 ms | 616.2 ms | +1.5 % | Met (within ±5 %) |
| `Bitmap.compress` on the main thread at cold start | S23 | 22.2–26.9 ms, 5 of 5 | none, 0 of 5 | −100 % | Met |
| `decodeFileDescriptor` on the main thread at cold start | S23 | 4.5–20.4 ms, 5 of 5 | none, 0 of 5 | −100 % | Met |
| Main-thread CPU during a cold start, median | S23 | 382 ms | 364 ms | −4.7 % | Improved |
| Launch to end of first frame | iPhone 11 | 247.3, 251.9, 184.4 ms | 166.7, 208.9, 171.1 ms | median −31 % (different session) | Improved |
| Initial frame duration | iPhone 11 | 55.9, 83.6, 44.8 ms | 43.7, 51.0, 45.2 ms | median −19 % (different session) | Improved |
| `encodeToPng` on the main thread at launch (1 ms sampler) | iPhone 11 | 15, 14 ms | 0, 0, 0 ms | −100 % | Met |
| `showArtwork` on the main thread at launch (1 ms sampler) | iPhone 11 | 16, 16 ms | 1, 0, 0 ms | −94 % or more | Improved |
| File system calls under `downloaded` at launch | iPhone 11 | 415, 415 | 0, 0, 0 | −100 % | Met (target ≤ 10) |
| Ayah texts for all 668 page-surah spans (`app_process` probe) | S23 | 763–808 ms | 26–32 ms | −96 % | Met (target ≤ 40 ms) |
| Ten "similar" quiz answers | host JVM | 145.6–152.5 ms | 16.7–17.9 ms | −89 % | Met (target ≤ 30 ms) |
| Lift-to-drawn after a slider jump, median of 30 (F5, reverted) | S23 | 24.9 ms | 22.2 ms | −10.8 % | Not shipped (bar ≥ 15 %) |
| Page swipes: hitches per run | iPhone 11 | 0, 0, 0 | 0, 0, 0, 0, 0 | — | No change |
| Memory during swipes | iPhone 11 | 246–273 MB | 252–266 MB | — | No change |
| Memory idle / resumed | iPhone 11 | 244 / 248 MB | 230 / 234 MB | −6 % | No change (one session each) |
| Warm start (`am start -W`), median of 20 | S23 | 111 ms (74–150) | 116 ms (77–140) | +4.5 % | No change detectable (p = 0.26) |
| Hot start (`am start -W`), median of 10 | S23 | 103.5 ms (70–107) | 86 ms (70–102) | −17 % | No change detectable (round effect, see below) |
| PSS while swiping, after each 20 swipes (two rounds) | S23 | 274–282, 260–271 MB | 263–271, 258–270 MB | — | No change |
| PSS idle / background / resumed (two rounds) | S23 | 257, 242 / 192, 182 / 182, 172 MB | 247, 247 / 183, 182 / 172, 172 MB | — | No change |
| App bundle | iPhone 11 | 269.6 MB | 269.7 MB | — | No change |
| Universal APK (`benchmarkRelease`) | S23 | 282.3 MB | 282.3 MB | — | No change |

How to read the S23 slider rows:
- The 60 Hz rows are the condition of the audit's baseline. The late-frame, measure and surah-frame targets are
  met there; the frame CPU median is not.
- At 120 Hz the late-frame percentage is not comparable (see below).
- The iPhone 11 rows were measured before the review. They hold for the final code: at density 2 and font scale 1,
  StepBased's answer for a line that fits is exactly 18 sp, so the reviewed version already stopped after one
  layout there, and the review's change does nothing.

## PR review: the surah line at 18 sp

The reviewed version matched StepBased exactly. At the S23's font scale of 0.9, StepBased's answer for a line that
fits is 17.75 sp, a float-rounding step under 18 sp. Matching it took a second layout per surah change. The review
asked for 18 sp whenever the line fits (PERFORMANCE_PLAN.md, "PR review"). Three builds on the same phone, 10
iterations each:

| Slider scrub, S23 | main | Two layouts (reviewed version) | One layout (final) |
|---|---|---|---|
| 60 Hz: late frames | 28.69 % | 16.8 % | 12.28 % |
| 60 Hz: `TextAnnotatedStringNode:measure` per run | 288.5 ms | 123.2 ms | 75.0 ms |
| 60 Hz: text layouts per run | 930 | 570 | 480 |
| 60 Hz: surah-change frame, main thread | 10.01 ms | 8.35 ms | 7.80 ms |
| 60 Hz: frame CPU P50 / P90 / P99 | 12.8 / 17.3 / 20.0 ms | 12.4 / 15.3 / 18.2 ms | 11.9 / 14.8 / 17.5 ms |
| 120 Hz: `TextAnnotatedStringNode:measure` per run | 211.6 ms | 92.0 ms | 57.8 ms |
| 120 Hz: surah-change frame, main thread | 7.58 ms | 6.34 ms | 6.06 ms |

When each was measured:
- main and the final code: back to back after the review. At 60 Hz, 17:13 and 17:30; at 120 Hz, 17:23 and 17:26.
- main again at 60 Hz right after the final code (17:34), with the phone warmer (30.6 °C against 26.9 °C): 33.65 %
  late, 304.2 ms of measure, 10.51 ms per surah-change frame. The table keeps the first, more favourable run of
  main, so the improvements are not overstated.
- the reviewed version: in the afternoon validation. Its main ran at 30.36 % late and 289.9 ms of measure, so the
  two sessions agree.

Of the 480 layouts per run, 90 are the surah line, one per surah change; it took 540 on main. The other 390, the
page line and the page number, are the same on both builds.

The preview card was captured on the S23 with the finger held at the same six positions as before, on main and on
the final code. In every crop, the differing rows are those of the surah line only. The name is 0.25 sp (1.4 %)
larger. The page line, the card's shape and its position are pixel for pixel the same, and the three-surah line
of page 604 («الإخلاص · الفلق · الناس») still fits.

## Slider at both refresh rates

The S23's refresh rate is adaptive. The audit's traces ran at 60 Hz (16.67 ms frames). The first validation runs
ran at 120 Hz (8.33 ms), so the slider was measured again at 60 Hz. For those runs `peak_refresh_rate` was set to
60 for the session, then restored to 120.

At 120 Hz the Macrobenchmark late-frame figure is 80.9 % on main and 82.0 % on the final code. It is dominated by
Buffer Stuffing, about 175 frames per run in both builds, and by about 27 dropped frames per run in both. Those are
the pipeline queueing at 120 Hz, not the app's own work: App Deadline Missed, the app's share, is 10 → 7.5. The
other frame scenarios show the same pattern at 120 Hz (measured before the review, which does not touch them):

| Scenario (120 Hz, 3 iterations) | Late before | Late after | Frame CPU P50 / P90 / P99 before | after |
|---|---|---|---|---|
| Index lists fling | 30.65 % | 35.57 % | 4.4 / 6.8 / 11.3 ms | 4.4 / 7.3 / 10.5 ms |
| Page fast fling | 19.95 % | 19.5 % | 4.0 / 7.9 / 17.2 ms | 4.3 / 9.5 / 18.1 ms |
| Search results fling | 14.39 % | 12.94 % | 4.3 / 7.0 / 21.7 ms | 4.3 / 6.8 / 11.9 ms |
| Tafsir fling and swipe | 21.12 % | 24.01 % | 4.3 / 7.3 / 29.4 ms | 4.6 / 7.6 / 24.9 ms |
| Text mushaf fling and swipe | 14.25 % | 18.69 % | 3.7 / 7.0 / 30.1 ms | 3.9 / 7.3 / 31.3 ms |

None of these scenarios runs the changed code: the slider card, the widget, downloads, ayah texts or the quiz.

- The late-frame swings of ±5 points come from the pipeline (Buffer Stuffing and dropped frames).
- Frame CPU P50s are within 0.3 ms.
- The tails move both ways with 3 iterations: Search P99 21.7 → 11.9 ms, page fast fling P90 7.9 → 9.5 ms.

Read as noise, not as a change either way. A claim about these scenarios would need 10 iterations.

## Memory and starts

The first S23 validation run measured starts and memory once per build, and its base-build start logs failed (the
`agent-device` session was missing). So both were measured again, alternating builds: before, after, before,
after. Conditions: same phone, 94 % battery, thermal status 0, 27.7–29.8 °C, 120 Hz. Each build was installed over
the other with `adb install -r`, keeping the app's data. Each round ran:
- 10 `am start -W` warm starts (the OS reported WARM for all of them);
- 5 hot starts;
- the audit's memory session: 120 page swipes in six groups of 20, 15 s idle, background, resume.

| | Before, round 1 | After, round 1 | Before, round 2 | After, round 2 |
|---|---|---|---|---|
| Warm start, median | 105 ms | 110.5 ms | 114 ms | 121.5 ms |
| Hot start, median | 105 ms | 89 ms | 85 ms | 82 ms |
| PSS while swiping | 274–282 MB | 263–271 MB | 260–271 MB | 258–270 MB |
| PSS after 15 s idle | 257 MB | 247 MB | 242 MB | 247 MB |
| PSS in background / resumed | 192 / 182 MB | 183 / 172 MB | 182 / 172 MB | 182 / 172 MB |

- **Hot starts.** The before median moves from 105 to 85 ms between its own two rounds, as much as the difference
  between builds. That is a round effect, not the change.
- **Warm starts.** The branch's median is 5–7.5 ms higher in both rounds, but the ranges overlap almost
  entirely. A permutation test on the medians of all 20 starts per build gives p = 0.26 (means 111.5 and
  116.2 ms). Not a detectable change, but not shown to be equal either. Cold-start TTID and TTFD
  were unchanged.
- **Memory.** It plateaus while swiping and falls back when idle in all four rounds. The rounds differ by up to
  15 MB on the same build.

The first validation run had shown the branch 10–22 MB higher in some phases (one run per build). The alternating
rounds put that inside the run-to-run spread. One swipe group per run (the first group of before round 1) stayed at
160 MB: the swipes did not turn pages there. It is left out of the ranges.

Main-thread CPU during cold starts is in the results table (Macrobenchmark traces, 5 iterations per build).

## What changed

| Commit | Change | Finding |
|---|---|---|
| `6771c5df` | `SurahLineAutoSize`: lays the slider's surah line out once at 18 sp and keeps that size when it fits. A line that overflows gets StepBased itself | F1 |
| `f06cf98b` | The widget cover is scaled and encoded on `Dispatchers.Default`. The stale-surah check stays on main. Android keeps the newest cover to write and writes it to a temporary file, renames it and then records the surah, on one serial executor (`widget-cover-disk`). It decodes the cover only when a widget is placed | F2 |
| `3d242b03` | iOS Now Playing encodes its 720 px cover off the main thread | F2 |
| `8d95e35e` | `ListeningStore.download` joins a cancelled job before it starts again. The test fails on the old code | F3 |
| `7dc9b8e2` | `loadAyahTexts` reads an `ayah_key` range, clamped to 1..999. A real-pack test compares every span | F6 |
| `0c39d085`, `b5d4d9f3` | iOS resolves its recitations and tafsir folders once, in volatile fields. The inventory lists the recitations root once and counts only the reciters that have a folder | F4 |
| `61255116` | The quiz builds one `SimilarPassages` per deck. `quizSimilar` keeps its signature for the web app | F7 |
| `0eec82ee`, `6c2f3127` | A `pageSliderLift` trace section, and a `TextAnnotatedStringNode:measure` metric in `SliderBenchmark` | Prevention |
| `0ddacae1` | `tools/perf/ios-hitches.sh`, which reads the hitches table by column name, and the phone protocol in `tools/perf/README.md` | Prevention |

No dependency was added. No UI string, colour or timing changed. The one size change is the surah name of the
slider's preview card: 18 sp wherever it fits, which some densities and font scales did not get before.

## How the plan was decided

Claude Opus 5.5 reviewed the draft plan twice, read-only. Both rounds are recorded in PERFORMANCE_PLAN.md, "Review
with Claude Opus 5.5". The decisions that shaped the result:

- **F1.** The draft's cache of auto-size answers was rejected: it would rarely hit, and it risked reusing a layout
  made for other constraints. The lead's next design, wrapping the layout scope, cannot be built because the
  scope is a sealed interface. The fit-first arithmetic with golden vectors was agreed. "Return 18 sp when it
  fits" was rejected because it would change the size at 224 of 701 densities. The PR review reversed that last
  decision (see above).
- **F2.** The encode moved into the common `draw()`, with write-then-rename. The "skip the PNG when no widget is
  placed" idea was dropped: item 2 already removes the main-thread cost.
- **F5.** The reads are limited, not the decodes, and only if lift-to-drawn improves by 15 %. It improved by
  10.8 % and was reverted. The patch was kept on the measuring machine, not committed.
- **F8 and F9** were dropped: the evidence was synthetic host data only.

Claude Opus 5.5 also implemented the plan. The lead reviewed every commit and ran the validation on the phones
independently.

## Validation

- **`pnpm check:changed`** with the iOS tests on the final branch gave: "PASS: every selected check ran and
  passed. A local result; CI runs the full jobs on the pull request." Playwright was not selected; no web page
  changed.
- **Unit tests added:**
  - `ListeningStoreTest`, which fails on the old code.
  - `AyahKeysTest`.
  - A `RealPackTest` that checks all 668 spans for identical rows.
  - Quiz partner equality on the host, with the ten partners saved during the audit.
- **`ios-hitches.py`** gives the same hitch counts on the recorded traces after it switched to column names.
- **Widget behaviour** (emulator, widget placed, before the review): the cover followed quick surah changes.
- **The preview card on the S23:** see "PR review" above.
- **Not checked on the phones:**
  - The preview card on the iPhone. Its density and font scale give 18 sp on main too, so it is unchanged there.
  - A surah line that overflows at 18 sp. That path is StepBased itself, as on main.

## Remaining issues

- **The slider at 120 Hz on the S23** is limited by Buffer Stuffing and dropped frames in both builds, not by the
  app's main thread. It needs its own investigation: RenderThread and texture uploads, F10.
- **The slider at 60 Hz** meets its frame targets but not the frame CPU median (11.9 ms against ≤ 10 ms). The
  rest of a scrub frame is the page line, the page number, the thumb and composition.
- **F5.** The `AssetManager` lock still queues the reads after a jump. The 10.8 % improvement was too small to
  justify the change.
- **F10.** Texture uploads of new pages still stall the RenderThread, up to 17.9 ms.
- **F12.** The prayer city list is still parsed on the main thread at process start, about 5 ms. Doing it
  asynchronously would change how settings are restored.
- **F8 and F9** are unmeasured on phones.
- **The Swift `saveCover`** of the iOS widget host still runs on main: 22 file system calls per launch, and up to
  1 ms in the samples. It was not part of the plan.
- **SQLite file system calls at iOS launch** rose from 563–570 to 780–781 in the after traces. The opens are
  unchanged at 9, and the total syscall time did not grow (22.2 and 41.4 ms before, 14.7–31.9 ms after). The
  extra calls are page reads inside Room's `configureDatabase` on the bundled database, which no commit touches.
  The cause was not identified.
- **Not measured:** sessions longer than 120 swipes (S23) or 40 (iPhone), battery drain, thermals over time, and a
  throttled network.
