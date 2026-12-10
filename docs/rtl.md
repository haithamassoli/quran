---
# Claude Code loads this file by itself when it touches a matching file: .claude/rules/rtl.md links here.
paths:
  - "shared/ui/src/**"
  - "apps/web/src/**"
  - "packages/ui/src/**"
---

# Right-to-left layout and text

Read this before changing a layout, a text style or an icon in `shared/ui` or `apps/web`; Claude Code loads it by
itself when it opens a file there. Most rules below fix a bug that was shipped once; the code next to each one
explains it in a comment. `tools/check-rtl.sh` (CI, pre-commit) enforces the ones a pattern can recognise: web
rule 3 and native rules 8 and 9.

**The apps are in Arabic only and laid out right to left**, on the web as on Android and iOS. There is no other
language to switch to. Text in Latin script still appears (a bookmark name typed in English, a file path in an error
message, a surah searched by its Latin name), so the rules for mixed text below still apply.

## Native app (`shared/ui`, Android and iOS)

### Layout direction

1. **The whole app is laid out right to left.** The mushaf is bound on the right, and the pager, the index drawer
   and the bars are arranged around that. `App` (`app/App.kt`) provides `LayoutDirection.Rtl` at the root; nothing
   below it should switch the layout to follow the device locale.
2. **The app language is Arabic whatever the device language.** Its strings live in `composeResources/values` with
   no translation folder. `AppLanguage.kt` (Android 13 and later) and `AppLanguage.swift` (iOS) also set the app
   locale to Arabic, so the system's own text (the text selection menu, accessibility labels) is Arabic too.
3. **Mushaf components force right to left themselves**, so they stay correct wherever they are placed:
   `MushafPager` (`reader/MushafPager.kt`), `PageSlider` (`reader/PageSlider.kt`) and `IndexDrawerHost`
   (`reader/IndexDrawerHost.kt`).
4. **A container that forces a direction gives the ambient one back to its content.** `MushafPager` and
   `IndexDrawerHost` read `LocalLayoutDirection.current` before forcing RTL and provide it again around the page
   and the drawer content. Do the same when you add such a container.
5. **The reader's top bar is laid out left to right on purpose** (`ReaderBars.kt`): the index button stays on the
   drawer's side, the right. It is not a bug to fix.

### Text

6. **A paragraph takes its direction from its own text** (`TextDirection.Content`). Without it, the RTL layout
   forces every paragraph right to left, and Latin text gets its full stop or ellipsis at the wrong end.
   `withContentDirection` in `designsystem/theme/AyWaBayanTheme.kt` sets this on every typography style, and
   `MaterialTheme` hands it to every `Text`.
7. **`BasicText` and text drawn with a `TextMeasurer` do not read the theme.** Set
   `textDirection = TextDirection.Content` on their `TextStyle` yourself (see the surah names in `ReaderBars.kt`).
8. **Alignment names a side of the screen.** The theme aligns text with `TextAlign.Right` in the RTL layout, not
   `TextAlign.Start`: `Start` and `End` follow the paragraph direction, so they move Latin text to the other edge.
   When a text must sit at one edge of a row, write `TextAlign.Left` or `TextAlign.Right` (see the value column in
   `study/panel/StudyStatistics.kt`).
9. **Do not keep an Arabic line on one line with `softWrap = false`.** An unwrapped right-to-left paragraph is
   clipped at its start, which is the part the reader needs. Use `maxLines = 1` with `TextOverflow.Clip` and fade
   the end, as `FadingText` (`designsystem/components/FadingText.kt`) does.
10. **Numbers use Arabic-Indic digits** (`toArabicIndicDigits()` and `withArabicIndicDigits()` of `shared/core`),
    as the mushaf prints them. A count followed by a noun also needs Arabic plural forms: see "Numbers and counts"
    in [docs/arabic-text.md](arabic-text.md).

### Icons

11. **Directional icons are mirrored with `Modifier.mirroredInRtl()`** (`designsystem/components/Icons.kt`), as
    `BackButton` does. Icons without a direction (search, settings, bookmark) are never mirrored.

## Web app (`apps/web`)

1. **Every page is Arabic and right to left.** The root layout (`src/app/layout.tsx`) sets `lang="ar"` and
   `dir="rtl"` on `<html>`. URLs carry no language prefix; `next.config.ts` redirects the old `/ar/...` and
   `/en/...` addresses.
2. **Text typed by the user**, such as the search field, gets `dir="auto"`.
3. **Use logical Tailwind classes only**: `ms-*`/`me-*`, `ps-*`/`pe-*`, `start-*`/`end-*`, `text-start`/`text-end`,
   `border-s`/`border-e`, `rounded-s`/`rounded-e`. Not `ml-*`, `pl-*`, `left-*`, `text-left` and the like. The
   page is always right to left, but logical classes say what is meant and keep components reusable.
4. **Directional icons turn with `rtl:rotate-180`** (the chevrons of the surah pager).
5. **Prefer your own control to a browser one that cannot be placed per direction.** The search field is
   `type="text"` with its own clear button, because the clear control of `type="search"` sits on the wrong side
   in RTL pages (`src/components/surah-index.tsx`).
6. **The web manifest declares `lang: "ar"` and `dir: "rtl"`** (`src/app/manifest.ts`).
7. **Numbers use Arabic-Indic digits**: format them with `formatNumber` (`src/lib/format.ts`). A count followed by
   a noun also needs Arabic plural forms: see "Numbers and counts" in [docs/arabic-text.md](arabic-text.md).

## Checking a change

- `sh tools/check-rtl.sh` finds physical Tailwind classes, `TextAlign.Start`/`End` and `softWrap = false`. When a
  line needs one anyway, put `rtl-check: allow` and the reason in a comment on that line or right above it.
- Look at the change in light and in dark mode.
- Native: check text that mixes Latin and Arabic (a bookmark named in English), a long surah name, and the drawer
  and pager directions. On a device set to another language the app must still be in Arabic.
- Web: check margins, icons and alignment on a phone and a desktop width.
