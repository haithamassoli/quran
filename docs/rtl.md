# Right-to-left layout and text

Read this before changing a layout, a text style or an icon in `shared/ui` or `apps/web`. Most rules below fix a
bug that was shipped once; the code next to each one explains it in a comment.

The two UIs follow different rules on purpose. **The native app is right to left in every language. The web app
follows the language.** Do not make one match the other.

## Native app (`shared/ui`, Android and iOS)

### Layout direction

1. **The whole app is laid out right to left, English included.** The mushaf is bound on the right, and the
   pager, the index drawer and the bars are arranged around that. `App` (`app/App.kt`) provides
   `LayoutDirection.Rtl` at the root; nothing below it should switch the layout to follow the locale.
2. **Mushaf components force right to left themselves**, so they stay correct wherever they are placed:
   `MushafPager` (`reader/MushafPager.kt`), `PageSlider` (`reader/PageSlider.kt`) and `IndexDrawerHost`
   (`reader/IndexDrawerHost.kt`).
3. **A container that forces a direction gives the ambient one back to its content.** `MushafPager` and
   `IndexDrawerHost` read `LocalLayoutDirection.current` before forcing RTL and provide it again around the page
   and the drawer content. Do the same when you add such a container.
4. **The reader's top bar is laid out left to right on purpose** (`ReaderBars.kt`): the index button stays on the
   drawer's side, the right, in every language. It is not a bug to fix.

### Text

5. **A paragraph takes its direction from its own text** (`TextDirection.Content`). Without it, the RTL layout
   forces every paragraph right to left, and English text gets its full stop, ellipsis or "AM" at the wrong end.
   `withContentDirection` in `designsystem/theme/AyWaBayanTheme.kt` sets this on every typography style, and
   `MaterialTheme` hands it to every `Text`.
6. **`BasicText` and text drawn with a `TextMeasurer` do not read the theme.** Set
   `textDirection = TextDirection.Content` on their `TextStyle` yourself (see the surah names in `ReaderBars.kt`).
7. **Alignment names a side of the screen.** The theme aligns text with `TextAlign.Right` in the RTL layout, not
   `TextAlign.Start`: `Start` and `End` follow the paragraph direction, so they move English text to the other
   edge. When a text must sit at one edge of a row, write `TextAlign.Left` or `TextAlign.Right` (see the value
   column in `study/panel/StudyStatistics.kt`).
8. **Do not keep an Arabic line on one line with `softWrap = false`.** An unwrapped right-to-left paragraph is
   clipped at its start, which is the part the reader needs. Use `maxLines = 1` with `TextOverflow.Clip` and fade
   the end, as `FadingText` (`designsystem/components/FadingText.kt`) does.

### Icons

9. **Directional icons are mirrored with `Modifier.mirroredInRtl()`** (`designsystem/components/Icons.kt`), as
   `BackButton` does. Icons without a direction (search, settings, bookmark) are never mirrored.

## Web app (`apps/web`)

1. **The page direction follows the locale.** `[locale]/layout.tsx` sets `dir={directionOf(locale)}` on `<html>`;
   `directionOf` in `src/i18n/routing.ts` lists the RTL locales. Arabic is the default locale.
2. **Quran text is always right to left**, whatever the page language: give its element `dir="rtl"` (see the
   surah heading in `[locale]/surah/[id]/page.tsx`). Text typed by the user, such as the search field, gets
   `dir="auto"`.
3. **Use logical Tailwind classes only**: `ms-*`/`me-*`, `ps-*`/`pe-*`, `start-*`/`end-*`, `text-start`/`text-end`,
   `border-s`/`border-e`, `rounded-s`/`rounded-e`. Not `ml-*`, `pl-*`, `left-*`, `text-left` and the like, which
   stay on the same side in both directions.
4. **Directional icons turn with `rtl:rotate-180`** (the chevrons of the surah pager).
5. **Prefer your own control to a browser one that cannot be placed per direction.** The search field is
   `type="text"` with its own clear button, because the clear control of `type="search"` sits on the wrong side
   in RTL pages (`src/components/surah-index.tsx`).
6. **The web manifest declares `dir: "rtl"`** (`src/app/manifest.ts`).

## Checking a change

- Look at the change in Arabic and in English, in light and in dark mode.
- Native: check text that mixes English and Arabic, a long surah name, and the drawer and pager directions.
- Web: switch between `/ar/...` and `/en/...` and check margins, icons and alignment on both.
