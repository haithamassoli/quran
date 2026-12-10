---
name: verify-web
description: Run the Ay wa Bayan web app and look at a change in a real browser, in Arabic and English, light and dark, on phone and desktop widths. Use after changing apps/web, packages/ui or the parts of shared/core the web app shows, when tests alone cannot show the result (layout, RTL, styling, navigation). Ends with a PASS, FAIL or BLOCKED verdict and screenshots.
---

# Verify on the web

Typecheck and unit tests do not show a page. Open the pages your change touches and look at them. Do not report
PASS for a page you did not see rendered.

The web app does not use the data pack; it gets its data from `@aywabayan/core`. There is no "pack missing" state
to check here.

## 1. Get a server for this checkout

A page answering on `localhost:3000` proves nothing: it may be a server of another worktree or branch. Use a server
only when you know it serves this checkout:

- the URL the user gave you for this task, or
- a server you started yourself in this session.

Otherwise start one in the background on a free port, from this checkout. It builds `@aywabayan/core` with Gradle
first, so a JDK is needed.

```sh
PORT=$(node -e 'const s=require("net").createServer().listen(0,()=>{console.log(s.address().port);s.close()})')
pnpm dev -- --port "$PORT"          # then wait until http://localhost:$PORT/ar answers
```

Use that URL everywhere below. Stop the server you started when you are done, and never stop one you did not
start. Every page lives under a locale: `/ar/...` (the default, right to left) and `/en/...`.

## 2. Use the pages

Use the browser tools of your harness if it has them (a browser panel, Chrome DevTools, agent-browser): click
through the flow, read the console, inspect elements. Without them, use the Playwright the e2e tests already use;
no other browser tool is needed.

- A screenshot shows a state; it does not show that a flow works. For a flow (a link, a switcher, search), drive
  it with a throwaway script in your scratch directory, outside the repository:

  ```js
  // node flow.cjs <repo root> <base URL> <screenshot dir>
  const [root, base, out] = process.argv.slice(2);
  const { chromium } = require(require.resolve("@playwright/test", { paths: [`${root}/apps/web`] }));
  (async () => {
    const browser = await chromium.launch();
    const page = await browser.newPage({ viewport: { width: 390, height: 844 }, colorScheme: "light" });
    const errors = [];
    page.on("pageerror", (error) => errors.push(error.message));
    page.on("console", (message) => message.type() === "error" && errors.push(message.text()));
    await page.goto(`${base}/ar`);
    await page.getByRole("link", { name: "English" }).click(); // the flow under test
    await page.waitForURL(`${base}/en`);
    await page.screenshot({ path: `${out}/en-phone-light.png`, fullPage: true });
    console.log("errors:", errors);
    await browser.close();
  })();
  ```

- For a page that only needs looking at, a screenshot is enough:

  ```sh
  cd apps/web && pnpm exec playwright screenshot --full-page --viewport-size=390,844 --color-scheme=light \
    "http://localhost:$PORT/ar/surah/2" <scratch dir>/surah-ar-phone-light.png
  ```

- If you cannot drive the flow, say so in the report: a screenshot alone is not a PASS for a flow.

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
Pre-existing console errors count too: list them, and say whether your change caused them.
