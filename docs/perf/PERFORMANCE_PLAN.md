# Native performance plan

The agreed plan after two review rounds with Claude Opus 5.5 (see "Review" below). The findings and the baseline
are in [PERFORMANCE_AUDIT.md](PERFORMANCE_AUDIT.md); results are in [PERFORMANCE_RESULTS.md](PERFORMANCE_RESULTS.md).

## Principles

- Fix what was measured, one concern per commit, and keep the UI identical: same sizes, colours, text and timing.
- A change ships with the measurement that justifies it, before and after, on the device where the problem showed,
  with the same build variant, data and scenario as the baseline.
- No new dependency, production or test.

## Work items, in order

### 1. Slider preview card: fit-first auto-size (F1, both platforms, felt on Android)

> Changed after the pull request review: a line that fits at 18 sp now gets 18 sp with one layout, and the copy
> of StepBased's arithmetic below is gone. See "PR review" at the end.

Replace `TextAutoSize.StepBased(13.sp, 18.sp)` on the surah line of `PagePreviewCard` with a `TextAutoSize` that
chooses the same size with fewer layouts:

1. Lay out once at 18 sp (`performLayout`). If the result overflows, return what
   `TextAutoSize.StepBased(13.sp, 18.sp, 0.25.sp)` returns for the same scope (call it with an explicit receiver):
   unchanged behaviour for long lines.
2. If it fits, compute the size StepBased reaches when every probe fits, in px with the scope's own `toPx` and
   `toSp`, using its arithmetic (bisect while `max - low >= step`, floor-snap to the step grid, one step up if it is
   still `<= max`).
3. If that size is not exactly 18 sp (float rounding at some densities and font scales), lay out once more at it.
   The text node reuses the last layout only when its font size equals the returned size.

Rules:
- `didOverflow` is a complete copy of the library's check for every `TextOverflow`.
- Make it a stateless `data object`: the text node compares `autoSize` by equality.
- Every call lays out, and its last layout is at the returned size. Never return a remembered size without a
  layout: the scope keeps its last layout across a change of constraints.
- Golden tests in `commonTest` for the arithmetic, in px:
  - (34.125, 47.25, 0.65625) → 47.25
  - (26, 36, 0.5) → 36
  - (11.05, 15.3, 0.2125) → 15.299999
  - (11.29375, 15.6375, 0.2171875) → 15.420313

  Add a comment naming the foundation versions it mirrors (1.14.0-alpha02 on Android, 1.13.0 on iOS), to re-check
  on upgrades. Confirm the iOS 1.13.0 StepBased uses the same arithmetic before relying on it there.

Success, S23 `SliderBenchmark#scrub` (10 iterations):
- Sum of `TextAnnotatedStringNode:measure` per run from 278–304 ms to ≤ 100 ms.
- Main-thread `doFrame` in surah-change frames from 9.7–10.5 ms average to ≤ 8 ms.
- Late frames from 31.6 % to ≤ 15 %; frame CPU P50 from 12.9 ms to ≤ 10 ms.

Success, iPhone 11 and both phones generally:
- iPhone 11 scrub: still ≤ 1 hitch per run.
- Preview card screenshots for a one-surah page and for page 595 (three surahs) match the baseline on both
  phones.

### 2. Artwork off the main thread, and no decode before the widget check (F2, both platforms)

- In the common `ListeningWidgets.draw()`, keep `SurahArtworks.image()` on main (its caches are main-only). After
  it, scale to 360 px and encode the PNG inside `withContext(Dispatchers.Default)`. Keep the `drawn != surah` check
  after resuming on main, then hand the sink the bitmap and the PNG bytes on main.
- **iOS:** the host receives the bytes it already received, still on main (`RecitationWidgets` is `@MainActor`).
- **Android:** `AndroidListeningWidgets` writes the bytes to a temporary file, renames it, and only then records
  `COVER_SURAH`, in that order on one serial background executor. `render()` looks for placed widgets (`ids()`)
  before it calls `coverOf()`.
- **iOS Now Playing** (`NowPlayingArtwork.show`) encodes its 720 px PNG off the main thread the same way.

Success:
- S23, 5 cold starts: no `Bitmap.compress` (was 25.5–28.7 ms in 5/5) and no `decodeFileDescriptor` (was 4.9–8.0 ms
  in 5/5) on the main thread.
- iPhone 11, 3 launches: no `encodeToPng` on the main thread (was 14–15 ms; the first draft's 28–30 ms counted two sample streams).
- Cold start TTID and TTFD within ±5 % of 296.6 / 534.3 ms or better.
- `ListeningWidgetsTest` passes. On the emulator, with a widget placed, the cover follows quick surah changes.

### 3. One writer per reciter (F3, both platforms)

`ListeningStore.download` waits for a cancelled previous job before downloading:

```kotlin
val previous = jobs[reciter]
if (previous?.isActive == true) return
jobs[reciter] = scope.launch { publish(active); previous?.join(); … }
```

This cannot deadlock: it only ever joins older jobs, on `Main.immediate`, and `join` suspends.

Success: a unit test whose fake library keeps writing after cancellation records no overlapping writers, and fails
on the current code.

### 4. Small data fixes (F6, F4)

- `loadAyahTexts` reads the `ayah_key` primary-key range, with the range clamped to 1..999 before encoding.
  - S23 probe: the 668-span sweep from 763–808 ms to ≤ 40 ms.
  - A real-pack test (skips without a pack) gets identical rows for every span.
- iOS resolves the audio directory once. Cache the path only after it resolves, and keep the backup-exclusion retry.
  - The inventory lists the recitations root once and counts only the reciters that have a folder. A reciter whose
    count fails still shows `failed`.
  - iPhone launch trace: file system calls under `downloaded` from 415 to ≤ 10 with nothing downloaded.
  - The listening JVM tests pass.

### 5. Android page reads after a jump (F5)

1. Add a trace section, or use existing ones, to measure lift-to-drawn: from the slider's lift to the decode of the
   target page's last line.
2. Limit the asset reads, not the decodes: a small `limitedParallelism` on the IO dispatcher for `AssetPack`
   reads, or one IO call per page.

Success:
- Lift-to-drawn median improves by ≥ 15 %, and monitor lock contention per scrub run falls from ~760 ms.
- `PagerBenchmark#fastFling` does not regress.
- If lift-to-drawn does not improve, revert: the `PackImageCache` KDoc's reasons stand.

### 6. Quiz similarity index once per deck (F7)

The native quiz reuses one `SimilarPassages` per deck. `quizSimilar(texts, index)` keeps its signature for the web.

Success: the same ten partners for the saved prompts; the host time for ten answers from 167–178 ms to ≤ 30 ms.

### 7. Measure first, then decide (F11, F12)

- **F11:** on the emulator with a widget placed, measure the `render()` time and `RemoteViews` size per ayah.
  - If it matters, update only the ayah text and progress with `partiallyUpdateAppWidget` while the surah is
    unchanged.
  - Keep full updates for a surah change, play/pause/failed and `refresh()`, since a launcher restore shows the
    last full update.
- **F12:** move the prayer-city parse off the main thread only if it is a small, behaviour-preserving change.

### 8. Regression prevention

- `SliderBenchmark` gains a `TraceSectionMetric` for the sum of `TextAnnotatedStringNode:measure`.
- Commit the phone hitch capture as `tools/perf/ios-hitches.sh`, generalised from the audit's script, and
  document the phone protocol in `tools/perf/README.md`: S23 Macrobenchmark plus `am start -W`, and iPhone
  Instruments launch and hitches.
- Unit tests for items 1, 3, 4 and 6.

## Not planned

| Item | Why |
|---|---|
| B3 "what redraws every scrub frame" | Not a separate cost: `Record View#draw()` contains the layout of item 1 |
| A cache of auto-size answers (the first draft of item 1) | The card leaves composition on every lift, and each surah appears about once per drag, so a cache rarely hits; it cannot meet its own target. A hit without a layout would also reuse a layout made for other constraints |
| Skipping the widget PNG when no Android widget is placed | Needs a new sink query and a change to how `refresh()` starts the controller, to save ~28 ms of background CPU once per surah change. Item 2 already removes the main-thread cost |
| Limiting decode parallelism | Decodes suspend while reading, so it would not bound the reads, and it contradicts the documented decision not to throttle the page on screen |
| F8 marks query, F9 saved-ayah columns | Host evidence on synthetic data only |
| F10 texture uploads | Investigate later; the page atlas has to reach the GPU |
| Shader compilation at cold start | A Macrobenchmark cold-mode artefact for ordinary relaunches |
| Search and drills loading all ayahs | 8.6 ms once per sheet; the similarity features need every ayah |
| APK size | Play serves one ABI |

## Review with Claude Opus 5.5

Two independent read-only reviews by Claude Opus 5.5 (Plan agents). The second was a fresh instance given the
first round's critique and the lead's replies, because the first agent could not be resumed. Both reviews checked
the code, the Gradle-cached Compose bytecode and the raw traces. The lead re-checked their key trace claims before
accepting them.

**Round 1** (critique of the draft):
- **F1.** Text auto-size is the lever, but the draft undercounted it. The real cost is the whole measure, 278–304
  ms per run, because each probe re-shapes the text. The lead confirmed in the traces: surah-change frames average
  9.7–10.5 ms of main thread against 2.2 ms, and they are 93–95 % of the late frames. The draft's
  `Record View#draw()` item was the same layout counted twice; the lead confirmed 568–614 ms of layout inside it.
  The draft's cache could not meet its target and risked reusing a layout made for other constraints.
- **F2.** Move the work into the common `draw()`, write temp-then-rename, and keep the iOS host on main.
- **F3.** Downgraded to Medium: a failed download, not corruption. The join design was adopted.
- **F4.** Nothing creates reciter folders: the `mkdirat` calls are the iOS `URLForDirectory(create = true)`.
  Downgraded to Low.
- **F5.** The reads run on `Dispatchers.IO`, so limiting decodes would not help; limit the reads instead.
- **F6.** The range clamp is mandatory; impact Low.
- **F7.** The web app uses `quizSimilar`, so its signature stays.
- **F8 and F9.** Dropped: synthetic evidence only.
- **Missed by the audit.** The `decodeFileDescriptor` on main at startup, shader compilation in cold-start TTFD,
  prayer cities at process start, and per-ayah widget bitmaps.

**Lead's replies:**
- Accepted the above after checking the traces.
- Disagreed with re-implementing StepBased's arithmetic, because an equality test against real layout would need
  a UI test dependency. Proposed instead a wrapping layout scope that makes StepBased itself compute the all-fit
  size.
- Proposed dropping the no-widget PNG skip.
- Proposed measuring F11 on the emulator only.

**Round 2:**
- **The lead's A1 design cannot be built.** `TextAutoSizeLayoutScope` is a sealed interface: Kotlin metadata flags
  0x76 on Android 1.14.0-alpha02 and on the iOS 1.13.0 klib. The exactness argument was sound, and it means the
  all-fit arithmetic determines the answer.
- **The agreed design** (item 1) copies about eight lines of that arithmetic and pins it with golden vectors in a
  plain unit test, so no UI test dependency is needed.
- **Numbers.** In float32, StepBased returns exactly 18 sp at the S23's density 2.625 and the iPhone's 2.0 at font
  scale 1.0, so the common case costs one layout. 224 of 701 densities from 100 to 800 dpi give 17.75 or 17.999998
  sp, so the second-layout branch is needed and "return 18 sp" was rejected.
- **The reviewer agreed** to dropping the PNG skip and to measuring F11 on the emulator. It added the limits of
  `partiallyUpdateAppWidget` (no partials before a full update; a launcher restore shows the last full update).
- **Attributed the `decodeFileDescriptor`** to `AndroidListeningWidgets.render()` → `coverOf()`, through class
  loads and the release `mapping.txt`, and the prayer-city cost to `ReminderSettings.place()` (~5 ms).
- **Added** the 720 px Now Playing PNG on the iOS main scope.

**Agreement:** items 1 to 8 above, in that order.

## PR review

Review of pull request #88, after the results were in. Each comment was checked against the code and the traces
before it was applied.

1. **Return 18 sp when the surah line fits (applied; it reverses a decision above).** The plan rejected it
   because StepBased does not always land on 18 sp for a line that fits. Float rounding in its bisection leaves
   it a whole step lower at some densities and font scales. The Galaxy S23 at its font scale of 0.9 is one: in
   float32, StepBased returns 17.75 sp there. So on that phone, the main branch draws the surah name at 17.75 sp.
   Matching that cost a second layout per surah change, and that second layout is why the 60 Hz targets were
   narrowly missed.

   The review's point holds. The card asks for 18 sp, and 17.75 sp is a rounding artefact of the library, not a
   design choice. Returning 18 sp also removes the copy of the library's arithmetic and its golden tests, which
   would have to be checked again on each Compose upgrade.

   The cost is a change of look. On those combinations of density and font scale, a line that fits is 0.25 sp
   (1.4 %) larger than on main. It is never larger than 18 sp, and it is never cut, because it fits at 18 sp by
   definition. Lines that overflow, and the phones where StepBased already returned 18 sp (the iPhone 11 at font
   scale 1, the S23 at 1), look the same as before.

   The overflow check stays a copy of the library's, so "fits" means what it means to StepBased. Measured in
   PERFORMANCE_RESULTS.md.
2. **Volatile fields for the iOS storage folders (applied).** The recitations folder's path and the backup
   exclusion of both folders were captured local `var`s, read and written from threads of `Dispatchers.IO`.
   Resolving twice only repeats the same work, but a thread was not guaranteed to see another's write.
   `@Volatile` cannot mark a captured local, so both folders now go through one small class with volatile fields.
   The tafsir folder is resolved once too, as the recitations folder already was.
3. **Coalesce the Android widget cover writes and name the thread (applied).** The disk executor now takes the
   newest pending cover, so covers drawn faster than the disk keeps up skip to the last one. Before, every
   intermediate PNG was kept and written, with two synchronous preference commits each. The thread is named
   `widget-cover-disk` for traces. The impact is small: a queue only forms when the surah changes several times
   within one write.
4. **Read the hitches table by column name (applied).** `ios-hitches.py` finds the duration and issue columns
   by their schema names, and stops with a clear error if a later Xcode renames them. Checked on the recorded
   traces: the same counts as before.
5. **Move these documents to `docs/perf/` and fold the fix-up commits (applied).** The machine-local paths of
   the raw data were removed: the traces are not committed. The fix-up commits for the refresh rate, the iPhone
   encode count and the surah line comment were folded into the commits they correct.

## Second review

A second, read-only review of the whole branch found three issues the first missed and three small ones. All were
applied:

1. **Two cancels in a row could still run two writers.** A resumed download that was cancelled while it waited for
   the old one stopped waiting and ended first, so a third download, which waited only for it, started beside the
   first. A job now waits for the older one even when it is cancelled meanwhile, then stops. A second unit test,
   two cancel and resume cycles while the first writer is still stopping, fails on the previous code and passes.
2. **The Android widget could decode another surah's cover.** With the write off the main thread, a check of the
   cover's surah could see the old record and then decode the file the disk thread had just replaced. The check
   and the decode now hold a lock that the write takes only for its rename and its in-memory record.
3. **`ios-hitches.py` could attach to the widget extension**, whose executable is also inside the app's folder.
   It now takes only the executable directly in the folder. The recorded traces were checked: every one is
   attached to the app's own process, so the hitch numbers stand.
4. **A root that could not be listed counted as no downloads.** It now fails, and the store counts every
   reciter, as its comment says; only a missing root means nothing is downloaded.
5. PERFORMANCE_RESULTS.md said StepBased itself stopped after one layout on the iPhone; it was the reviewed
   version, because StepBased's answer there is exactly 18 sp.
6. A blank line at the end of this file.

