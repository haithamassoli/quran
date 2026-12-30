---
name: verify-ios
description: Build and run the Ay wa Bayan iOS app on a simulator to confirm that a change works. Use after changing shared/ui, shared/data or apps/ios when tests alone cannot show the result (layout, RTL, themes, gestures, sheets, pack loading). Needs macOS with Xcode. Ends with a PASS, FAIL or BLOCKED verdict and screenshots.
---

# Verify on iOS

Unit tests do not show a layout. Run the app and look at what changed. `node tools/docs.mjs for <path>...` names the
pages about the files you changed. The page of a feature says how to get to it, which rules must hold and what to look
at ("Check"): your PASS is measured against that and against what you changed. A change of shared code has no page of
its own: [docs/README.md](../../../docs/README.md#code-that-many-features-share) says where to look.

Read [getting-around.md](../../../docs/features/getting-around.md) first, and [links.md](../../../docs/features/links.md)
for the addresses: a link opens any page, ayah or mode, the bars stay over the page until a first tap hides them, and
the app remembers the tafsir mode between launches.

This needs macOS with Xcode; on any other OS report BLOCKED.

## 1. Get a simulator

Simulators may be shared with other agents and with the user.

- **If `simpilot` is installed** (`command -v simpilot`), the machine has a shared simulator pool. Lease one:

  ```sh
  simpilot acquire --project . --task minimal --owner "<agent/thread>"
  ```

  `minimal` is for plain screens. Take `media` for sound and the microphone, `notifications` for alerts and
  `widgets` for widgets. It prints `SIMPILOT_UDID` and `SIMPILOT_TOKEN`. Use only that UDID, run
  `simpilot heartbeat --token <TOKEN>` at least every 10 minutes, and **release the lease however the verification
  ends**, including a failed build or check, or stopping early: `simpilot release --token <TOKEN>`. Never boot, shut
  down, erase or delete simulators yourself, and never use `booted` as a device name. Run `pnpm check:changed --ios`
  with `SIMPILOT_UDID` exported, so its iOS tests use the leased simulator instead of leasing another (without it,
  `check:changed` leases one through simpilot by itself).
- **Otherwise** use a simulator the user names, or one that is already booted (`xcrun simctl list devices booted`),
  always by its UDID. Do not create or erase simulators unless the user asked for it.

Touch only this app on this simulator: do not terminate, uninstall or reset other apps.

## 2. Make sure the data pack is there

The Xcode build phase "Bundle Quran data pack" copies `build/quran-pack/quran-data` into the app. In a git
worktree there is none: pass `QURAN_PACK_DIR=<main checkout>/build/quran-pack/quran-data` as a build setting.
Without a pack the app only shows its "data pack missing" screen.

## 3. Record what you will change

Write down the simulator's appearance to put it back at the end: `xcrun simctl ui <UDID> appearance` (prints
`light` or `dark`). If you will change the app's own theme, also note what Settings shows for «المظهر», «السمة»,
«خلفية بيضاء للمظهر الفاتح» and «خلفية سوداء للمظهر الداكن». The app sets its own language and changes nothing on the
simulator.

## 4. Build, install, launch

```sh
xcodebuild -project apps/ios/iosApp.xcodeproj -scheme iosApp -configuration Debug \
  -destination "id=<UDID>" -derivedDataPath build/ios-derived CODE_SIGNING_ALLOWED=NO [QURAN_PACK_DIR=...] build
xcrun simctl install <UDID> build/ios-derived/Build/Products/Debug-iphonesimulator/AyWaBayan.app
xcrun simctl launch --terminate-running-process <UDID> com.haithamassoli.aywabayan.debug
```

To check the account, build with `CODE_SIGN_IDENTITY=-` in the place of `CODE_SIGNING_ALLOWED=NO`: nobody can sign in
to an unsigned app ([accounts-server.md](../../../docs/operations/accounts-server.md)). The same for a widget placed on
the Home Screen: the system does not read the settings of an unsigned copy, so it draws it once and never again.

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

- Screenshot the screens you changed: `xcrun simctl io <UDID> screenshot <scratch dir>/<name>.png`, or the
  harness' screenshot tool.
- The app must be in Arabic, system text included (the text selection menu), whatever the language of the
  simulator.
- Read [docs/internals/rtl.md](../../../docs/internals/rtl.md) and check what it lists: the layout stays right to left,
  Latin text keeps its punctuation at its end, directional icons point the right way.
- Sheets and the index drawer: open and dismiss them, including with a swipe.
- When you changed colours, check the four backgrounds, light, white, dark and black, and the themes of «السمة». With
  «المظهر» on «حسب النظام», `xcrun simctl ui <UDID> appearance dark|light` switches light and dark; white is light
  plus «خلفية بيضاء للمظهر الفاتح» in Settings, and black dark plus «خلفية سوداء للمظهر الداكن».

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
