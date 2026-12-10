---
name: verify-android
description: Build, install and look at the Ay wa Bayan Android app on an emulator or device to confirm that a change works, in Arabic and English. Use after changing shared/ui, shared/data or apps/android when tests alone cannot show the result (layout, RTL, gestures, pack loading). Ends with a PASS or BLOCKED verdict and screenshots.
---

# Verify on Android

Unit tests do not show a layout. Run the app and look at what changed.

## 1. Pick a device

- If your harness offers device tools (a device panel, `agent-device`), use them to choose and drive the device.
- Otherwise run `adb devices`. Use a device that is already listed. Do not create, wipe or cold-boot an emulator
  (AVD) unless the user asked for it; if none is running, stop and report BLOCKED with the reason.
- With more than one device, pass `-s <serial>` to every `adb` command.

## 2. Make sure the data pack is there

Without a pack the app only shows its "data pack missing" screen, which is enough to check that screen and
nothing else.

- In the main checkout the pack is `build/quran-pack/quran-data` (built by `tools/quran-data/build_data.py`).
- In a git worktree there is none: point Gradle at the main checkout's pack with
  `-Paywabayan.packDir=<main checkout>/build/quran-pack`. Never copy pack files into the repository.

## 3. Build, install, launch

```sh
./gradlew :apps:android:installDebug [-Paywabayan.packDir=...]
adb shell am start -n com.haithamassoli.aywabayan/.MainActivity
```

## 4. Check the change

- Take screenshots of the screens you changed: `adb exec-out screencap -p > <scratch dir>/<name>.png`, or the
  harness' screenshot tool. Keep them out of the repository, and do not attach screenshots of mushaf
  pages or study texts to issues or pull requests: they show licensed pack content (see AGENTS.md).
- The UI language follows the app locale. Check Arabic and English:

  ```sh
  adb shell cmd locale set-app-locales com.haithamassoli.aywabayan --locales en   # then ar
  ```

- Read [docs/rtl.md](../../../docs/rtl.md) and check what it lists: the layout stays right to left in English,
  English text keeps its punctuation at its end, directional icons point the right way.
- Check dark mode when you changed colours (`adb shell cmd uimode night yes`, then `no`).

## 5. Report

End with one line, `PASS` or `BLOCKED: <reason>`, followed by what you looked at and the screenshot paths. Do not
report PASS for a screen you did not see.

Leave the device as you found it: set the app locale back to `ar` (the app makes Arabic its default on the first
launch, see `DefaultAppLanguage.kt`) and restore night mode.
