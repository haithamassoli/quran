---
name: verify-web
description: Run the Ay wa Bayan web app and look at a change in a real browser, in its four themes, on phone, tablet and desktop widths. Use after changing apps/web, packages/ui or the parts of shared/core the web app shows, when tests alone cannot show the result (layout, RTL, styling, navigation). Ends with a PASS, FAIL or BLOCKED verdict and screenshots.
---

# Verify on the web

Typecheck and unit tests do not show a page. Open the pages your change touches and look at them. Do not report
PASS for a page you did not see rendered.

The web app does not use the data pack; it gets its data from `@aywabayan/core`. There is no "pack missing" state
to check here. [docs/feature-map.md](../../../docs/feature-map.md) lists the pages, what each one must show and
which pages a change reaches: it is the list your PASS is measured against.

Gotchas:

- The surah pages show a card saying the ayah text is not published yet. That is the current product, not a bug.
- Surah 1 has no previous link and surah 114 no next link; a pager change needs both ends.
- `/surah/115` and unknown paths must answer 404, so the script below reports them as a problem: expected there.

## 1. Get a server for this checkout

A page answering on `localhost:3000` proves nothing: it may be a server of another worktree or branch. Use a server
only when you know it serves this checkout:

- the URL the user gave you for this task, or
- a server you started yourself in this session.

Otherwise start one in the background on a free port, from this checkout. It builds `@aywabayan/core` with Gradle
first, so a JDK is needed.

```sh
PORT=$(node -e 'const s=require("net").createServer().listen(0,()=>{console.log(s.address().port);s.close()})')
pnpm dev -- --port "$PORT"          # then wait until http://localhost:$PORT answers
```

Use that URL everywhere below. Stop the server you started when you are done, and never stop one you did not
start. The site is in Arabic only, with no language prefix in its URLs.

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
    await page.goto(base);
    await page.getByRole("link", { name: /البقرة/ }).click(); // the flow under test
    await page.waitForURL(`${base}/surah/2`);
    await page.screenshot({ path: `${out}/surah-phone-light.png`, fullPage: true });
    console.log("errors:", errors);
    await browser.close();
  })();
  ```

- For pages that only need looking at, `scripts/screenshots.mjs` takes each page at the three widths in the light,
  dark and sepia themes, each under the opposite system colour scheme, and reports what a screenshot does not
  show: console errors, the HTTP status, `lang` and `dir`, the theme applied and sideways scrolling. Then open the
  screenshots and look at them.

  ```sh
  node .agents/skills/verify-web/scripts/screenshots.mjs "http://localhost:$PORT" <scratch dir> / /surah/2
  ```

- If you cannot drive the flow, say so in the report: a screenshot alone is not a PASS for a flow.

Check, for each page the change touches:

- **The flow itself.** Go through what changed: links, search, the theme switcher. Read the browser
  console for errors and hydration warnings.
- **Texts.** They come from `apps/web/messages/ar.json`; a missing key shows its name.
- **Direction.** Every page is right to left: margins, icons and alignment sit on the right side for it. See
  [docs/rtl.md](../../../docs/rtl.md), section "Web app".
- **Widths.** A phone (390 px), a tablet (768 px) and a desktop (1280 px): the Tailwind `sm`, `md` and `lg`
  breakpoints. Nothing scrolls sideways, nothing overlaps.
- **Themes.** «فاتح», «داكن» and «ورقي» (sepia); the script sets each through `localStorage`. «حسب النظام»
  follows `prefers-color-scheme`: check it, and the theme menu itself, when you changed either.

Keep screenshots in your scratch directory, not in the repository.

## 3. Report

End with one line, `PASS`, `FAIL: <what is wrong>` or `BLOCKED: <reason>`, then the pages, widths and themes
you looked at and the screenshot paths. A combination you did not check is not covered by PASS; list it.
Pre-existing console errors count too: list them, and say whether your change caused them.

For a FAIL, give the steps that lead to it, the screenshot that shows it and one sentence on what is wrong. If you
fixed something and it still fails after three rounds, stop and hand it back with what you tried.
