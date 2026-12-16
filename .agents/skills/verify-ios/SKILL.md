---
name: verify-ios
description: Build and run the Ay wa Bayan iOS app on a simulator to confirm that a change works. Use after changing shared/ui, shared/data or apps/ios when tests alone cannot show the result (layout, RTL, themes, gestures, sheets, pack loading). Needs macOS with Xcode. Ends with a PASS, FAIL or BLOCKED verdict and screenshots.
---

# Verify on iOS

Unit tests do not show a layout. Run the app and look at what changed.
[docs/feature-map.md](../../../docs/feature-map.md) lists the screens a change reaches, how to get to each one and
what it must show: it is the list your PASS is measured against. Read its "Getting around" part first: the app has
no deep links, its bars hide after a second, and it remembers tafsir mode between launches.

This needs macOS with Xcode; on any other OS report BLOCKED.

## 1. Get a simulator

Simulators may be shared with other agents and with the user.

- **If `simpilot` is installed** (`command -v simpilot`), the machine has a shared simulator pool. Lease one:

  ```sh
  simpilot acquire --project . --task minimal --owner "<agent/thread>"
  ```

  It prints `SIMPILOT_UDID` and `SIMPILOT_TOKEN`. Use only that UDID, run `simpilot heartbeat --token <TOKEN>` at
  least every 10 minutes, and **release the lease however the verification ends**, including a failed build or
  check, or stopping early: `simpilot release --token <TOKEN>`. Never boot, shut down, erase or delete
  simulators yourself, and never use `booted` as a device name. Run `pnpm check:changed` with `SIMPILOT_UDID`
  exported, so its iOS tests use the leased simulator instead of booting one.
- **Otherwise** use a simulator the user names, or one that is already booted (`xcrun simctl list devices booted`),
  always by its UDID. Do not create or erase simulators unless the user asked for it.

Touch only this app on this simulator: do not terminate, uninstall or reset other apps.

## 2. Make sure the data pack is there

The Xcode build phase "Bundle Quran data pack" copies `build/quran-pack/quran-data` into the app. In a git
worktree there is none: pass `QURAN_PACK_DIR=<main checkout>/build/quran-pack/quran-data` as a build setting.
Without a pack the app only shows its "data pack missing" screen.

## 3. Record what you will change

Write down the simulator's appearance to put it back at the end: `xcrun simctl ui <UDID> appearance` (prints
`light` or `dark`). If you will change the app's own theme, also note what Settings shows for «المظهر» and «خلفية
سوداء للمظهر الداكن». The language is passed at launch and changes nothing on the simulator.

## 4. Build, install, launch

```sh
xcodebuild -project apps/ios/iosApp.xcodeproj -scheme iosApp -configuration Debug \
  -destination "id=<UDID>" -derivedDataPath build/ios-derived CODE_SIGNING_ALLOWED=NO [QURAN_PACK_DIR=...] build
xcrun simctl install <UDID> build/ios-derived/Build/Products/Debug-iphonesimulator/AyWaBayan.app
xcrun simctl launch --terminate-running-process <UDID> com.haithamassoli.aywabayan.debug
```

Debug is the app `com.haithamassoli.aywabayan.debug`. A simulator may still hold an older Debug install under the
store ID `com.haithamassoli.aywabayan`, named like the store copy: leave it alone and launch by the `.debug` ID.

Debug links an unoptimised Kotlin framework: it shows whether a change works, not how fast or light it is. A
memory or timing claim needs the Release build and the fixed scenario of [tools/perf](../../../tools/perf/README.md).

The first build compiles the Kotlin framework and takes several minutes. `--terminate-running-process` matters:
without it, a launch while the app runs brings the old process to the front, still running the old build.

Do not pass `-AppleLanguages` at launch: a launch argument overrides the language `AppLanguage.swift` sets, so the
app would not run as it does on a reader's phone.

If your harness offers device tools (a device panel, `agent-device`), use them with the same UDID for taps,
swipes and screenshots.

## 5. Check the change

- **iPhone Duo.** A change to the bars, the page, the safe area or a sheet also needs the foldable, whose cover
  screen has the status bar at the right edge. The pool has no Duo and iOS 27.2 refuses one (its runtime lists
  `iPhone19,4` as unsupported): it needs the iOS 27.3 runtime (`xcodebuild -downloadPlatform iOS`) and a simulator
  the user agrees to create. `agent-device fold open|closed` moves the app between the inner and the cover screen;
  look at both, and at the cover screen in landscape, where the system moves its vertical bar (and the reader's
  top bar with it) to the left edge. Do not power a screen off with `simctl io … screenConfig`: the cover screen then captures black
  until the simulator restarts.

- Screenshot the screens you changed: `xcrun simctl io <UDID> screenshot <scratch dir>/<name>.png`, or the
  harness' screenshot tool.
- The app must be in Arabic, system text included (the text selection menu), whatever the language of the
  simulator.
- Read [docs/rtl.md](../../../docs/rtl.md) and check what it lists: the layout stays right to left,
  Latin text keeps its punctuation at its end, directional icons point the right way.
- Sheets and the index drawer: open and dismiss them, including with a swipe.
- When you changed colours, check the three backgrounds: light, dark and black. With «المظهر» on «حسب النظام»,
  `xcrun simctl ui <UDID> appearance dark|light` switches light and dark; black is dark plus «خلفية سوداء للمظهر
  الداكن» in Settings.

## 6. Put the simulator back and report

Restore the appearance and the app's theme settings you recorded, then release the lease if you have one; do
all of it whatever the outcome.

End with one line:

- `PASS`: you saw every changed screen work.
- `FAIL: <what is wrong>`: the app does something wrong.
- `BLOCKED: <reason>`: you could not check (no simulator, no pack for a reader change, a build that does not
  start).

Then list what you looked at and the screenshot paths. A screen you did not see is not covered by PASS.

For a FAIL, give the steps that lead to it, the screenshot that shows it and one sentence on what is wrong. If you
fixed something and it still fails after three rounds, stop and hand it back with what you tried.
