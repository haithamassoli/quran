---
name: verify-ios
description: Build and run the Ay wa Bayan iOS app on a simulator to confirm that a change works, in Arabic and English. Use after changing shared/ui, shared/data or apps/ios when tests alone cannot show the result (layout, RTL, gestures, sheets, pack loading). Needs macOS with Xcode. Ends with a PASS or BLOCKED verdict and screenshots.
---

# Verify on iOS

Unit tests do not show a layout. Run the app and look at what changed. This needs macOS with Xcode; on any
other OS report BLOCKED.

## 1. Get a simulator

Simulators may be shared with other agents and with the user.

- **If `simpilot` is installed** (`command -v simpilot`), the machine has a shared simulator pool. Lease one:

  ```sh
  simpilot acquire --project . --task minimal --owner "<agent/thread>"
  ```

  It prints `SIMPILOT_UDID` and `SIMPILOT_TOKEN`. Use only that UDID, run `simpilot heartbeat --token <TOKEN>` at
  least every 10 minutes, and `simpilot release --token <TOKEN>` at the end. Never boot, shut down, erase or
  delete simulators yourself, and never use `booted` as a device name.
- **Otherwise** use a simulator the user names, or one that is already booted (`xcrun simctl list devices booted`),
  always by its UDID. Do not create or erase simulators unless the user asked for it.

## 2. Make sure the data pack is there

The Xcode build phase "Bundle Quran data pack" copies `build/quran-pack/quran-data` into the app. In a git
worktree there is none: pass `QURAN_PACK_DIR=<main checkout>/build/quran-pack/quran-data` as a build setting.
Without a pack the app only shows its "data pack missing" screen.

## 3. Build, install, launch

```sh
xcodebuild -project apps/ios/iosApp.xcodeproj -scheme iosApp -configuration Debug \
  -destination "id=<UDID>" -derivedDataPath build/ios-derived CODE_SIGNING_ALLOWED=NO [QURAN_PACK_DIR=...] build
xcrun simctl install <UDID> build/ios-derived/Build/Products/Debug-iphonesimulator/AyWaBayan.app
xcrun simctl launch <UDID> com.haithamassoli.aywabayan -AppleLanguages "(ar)" -AppleLocale ar
```

The first build compiles the Kotlin framework and takes several minutes.

If your harness offers device tools (a device panel, `agent-device`), use them with the same UDID for taps,
swipes and screenshots.

## 4. Check the change

- Screenshot the screens you changed: `xcrun simctl io <UDID> screenshot <scratch dir>/<name>.png`, or the
  harness' screenshot tool. Keep them out of the repository, and do not attach screenshots of mushaf
  pages or study texts to issues or pull requests: they show licensed pack content (see AGENTS.md).
- Relaunch in English with `-AppleLanguages "(en)" -AppleLocale en_US` and check again.
- Read [docs/rtl.md](../../../docs/rtl.md) and check what it lists: the layout stays right to left in English,
  English text keeps its punctuation at its end, directional icons point the right way.
- Sheets and the index drawer: open and dismiss them, including with a swipe.

## 5. Report

End with one line, `PASS` or `BLOCKED: <reason>`, followed by what you looked at and the screenshot paths. Do not
report PASS for a screen you did not see. Then release the simulator (`simpilot release`) if you leased one.
