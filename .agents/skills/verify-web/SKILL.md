---
name: verify-web
description: Run the Ay wa Bayan web app and look at a change in a real browser, in Arabic and English, light and dark, on phone and desktop widths. Use after changing apps/web, packages/ui or the parts of shared/core the web app shows, when tests alone cannot show the result (layout, RTL, styling, navigation). Ends with a PASS, FAIL or BLOCKED verdict and screenshots.
---

# Verify on the web

Typecheck and unit tests do not show a page. Open the pages your change touches and look at them. Do not report
PASS for a page you did not see rendered.

The web app does not use the data pack; it gets its data from `@aywabayan/core`. There is no "pack missing" state
to check here.

## 1. Get a server

- Reuse a dev server that is already running: `curl -sf -o /dev/null http://localhost:3000/ar` succeeds. Never stop
  a server you did not start.
- Otherwise start one in the background with `pnpm dev` (it builds `@aywabayan/core` with Gradle first, so a JDK is
  needed) and wait until that URL answers. Stop it when you are done.
- Every page lives under a locale: `/ar/...` (the default, right to left) and `/en/...`.

## 2. Look at the pages

Use the browser tools of your harness if it has them (a browser panel, Chrome DevTools, agent-browser): they let you
click through the flow, read the console and inspect elements. Without them, the Playwright that the web app's e2e
tests already use takes screenshots; no other browser tool is needed:

```sh
cd apps/web
pnpm exec playwright screenshot --full-page --viewport-size=390,844 --color-scheme=light \
  http://localhost:3000/ar/surah/2 <scratch dir>/surah-ar-phone-light.png
```

Check, for each page the change touches:

- **The flow itself.** Go through what changed: links, search, the locale and theme switchers. Read the browser
  console for errors and hydration warnings.
- **Arabic and English.** `/ar/...` and `/en/...`. Texts come from `apps/web/messages/{ar,en}.json`; a missing key
  shows its name.
- **Direction.** The page is right to left in Arabic and left to right in English; Quran text is right to left in
  both. Margins, icons and alignment flip with the page. See [docs/rtl.md](../../../docs/rtl.md), section "Web app".
- **Widths.** A phone (390 px), a tablet (768 px) and a desktop (1280 px): the Tailwind `sm`, `md` and `lg`
  breakpoints. Nothing scrolls sideways, nothing overlaps.
- **Themes.** Light and dark (`--color-scheme`, which the app follows while its theme is "system"), and the theme
  switcher itself if you changed it.

Keep screenshots in your scratch directory, not in the repository.

## 3. Report

End with one line, `PASS`, `FAIL: <what is wrong>` or `BLOCKED: <reason>`, then the pages, locales, widths and themes
you looked at and the screenshot paths. A combination you did not check is not covered by PASS; list it.
