---
name: verify-android
description: Build, install and look at the Ay wa Bayan Android app on an emulator or device to confirm that a change works. Use after changing shared/ui, shared/data or apps/android when tests alone cannot show the result (layout, RTL, themes, gestures, pack loading). Ends with a PASS, FAIL or BLOCKED verdict and screenshots.
---

# Verify on Android

Unit tests do not show a layout. Run the app and look at what changed. `node tools/docs.mjs for <path>...` names the
pages about the files you changed. The page of a feature says how to get to it, which rules must hold and what to look
at ("Check"): your PASS is measured against that and against what you changed. A change of shared code has no page of
its own: [docs/README.md](../../../docs/README.md#code-that-many-features-share) says where to look.

Read [getting-around.md](../../../docs/features/getting-around.md) first, and [links.md](../../../docs/features/links.md)
for the addresses: a link opens any page, ayah or mode, the bars stay over the page until a first tap hides them, and
the app remembers the tafsir mode between launches.

## 1. Pick one device

- If your harness offers device tools (a device panel, `agent-device`), use them to choose and drive the device.
- Otherwise run `adb devices` and use a device that is already listed. Do not create, wipe or cold-boot an
  emulator (AVD) unless the user asked for it; if none is running, stop and report BLOCKED.
- Export its serial, so that Gradle installs on it alone (`installDebug` otherwise installs on every connected
  device) and every `adb` command below talks to it:

  ```sh
  export ANDROID_SERIAL=<serial from adb devices>
  ```

Touch only this app on this device: do not stop, clear or uninstall other apps.

## 2. Make sure the data pack is there

Without a pack the app only shows its "data pack missing" screen, which is enough to check that screen and
nothing else.

- In the main checkout the pack is `build/quran-pack/quran-data` (built by `tools/quran-data/build_data.py`).
- In a git worktree there is none: point Gradle at the main checkout's pack with
  `-Paywabayan.packDir=<main checkout>/build/quran-pack`. Never copy pack files into the repository.

## 3. Record what you will change

Write down the app's language and the device's night mode before you change them, to put them back at the end.
If you will change the app's own theme, also note what Settings shows for «المظهر», «السمة», «خلفية بيضاء للمظهر
الفاتح» and «خلفية سوداء للمظهر الداكن».

```sh
adb shell cmd locale get-app-locales com.haithamassoli.aywabayan.debug   # e.g. "... are [ar]", or [] for the default
adb shell cmd uimode night                                          # "Night mode: no", "yes" or "auto"
```

## 4. Build, install, launch

The debug build is the app `com.haithamassoli.aywabayan.debug`, next to the store copy if the device has one; leave
that one alone. Its activity keeps the class name `com.haithamassoli.aywabayan.AppActivity`, so write it in full:
`<app id>/.AppActivity` would look for the class under the `.debug` ID.

```sh
./gradlew :apps:android:installDebug [-Paywabayan.packDir=...]
# -S restarts it if it was running
adb shell am start -S -n com.haithamassoli.aywabayan.debug/com.haithamassoli.aywabayan.AppActivity
```

## 5. Check the change

- Take screenshots of the screens you changed: `adb exec-out screencap -p > <scratch dir>/<name>.png`, or the
  harness' screenshot tool.
- When the change touches text or layout, check that the app stays in Arabic in another language. Set one,
  then restart the app: it sets its language back to Arabic as it starts.

  ```sh
  adb shell cmd locale set-app-locales com.haithamassoli.aywabayan.debug --locales en
  adb shell am start -S -n com.haithamassoli.aywabayan.debug/com.haithamassoli.aywabayan.AppActivity
  ```

- Read [docs/internals/rtl.md](../../../docs/internals/rtl.md) and check what it lists: the layout stays right to left,
  Latin text keeps its punctuation at its end, directional icons point the right way.
- When you changed colours, check the four backgrounds, light, white, dark and black, and the themes of «السمة». With
  «المظهر» on «حسب النظام», `adb shell cmd uimode night yes|no` switches light and dark; white is light plus «خلفية
  بيضاء للمظهر الفاتح» in Settings, and black dark plus «خلفية سوداء للمظهر الداكن».

## 6. Put the device back and report

Restore what you recorded in step 3, whatever the outcome: `set-app-locales` with the recorded locales (nothing
after `--locales` for an empty list), `cmd uimode night` with the recorded mode, and the app's theme settings if
you changed them.

End with one line:

- `PASS`: you saw every changed screen work.
- `FAIL: <what is wrong>`: the app does something wrong.
- `BLOCKED: <reason>`: you could not check (no device, no pack for a reader change, a build that does not start).

Then list what you looked at and the screenshot paths. A screen you did not see is not covered by PASS.

For a FAIL, give the steps that lead to it, the screenshot that shows it and one sentence on what is wrong. If you
fixed something and it still fails after three rounds, stop and hand it back with what you tried.
