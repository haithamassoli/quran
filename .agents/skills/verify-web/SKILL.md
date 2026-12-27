---
name: verify-web
description: Run the Ay wa Bayan web app and look at a change in a real browser, in its themes, on phone, tablet and desktop widths. Use after changing apps/web, packages/ui or the parts of shared/core the web app shows, when tests alone cannot show the result (layout, RTL, styling, navigation). Ends with a PASS, FAIL or BLOCKED verdict and screenshots.
---

# Verify on the web

Typecheck and unit tests do not show a page. Open the pages your change touches and look at them. Do not report
PASS for a page you did not see rendered.

`node tools/docs.mjs for <path>...` names the pages of the docs about the files you changed. The page of a feature says
how to get to it, which rules must hold and what to look at ("Check"): your PASS is measured against that and against
what you changed. A change of shared code has no page of its own:
[docs/README.md](../../../docs/README.md#code-that-many-features-share) says where to look, and
[links.md](../../../docs/features/links.md) has the addresses.

The server reads the mushaf from the data pack, `build/quran-pack` of the main checkout; a git worktree has none, so
start its server with `QURAN_PACK_DIR=<main checkout>/build/quran-pack`. Without a pack the site only shows «لا تتضمن
هذه النسخة بيانات المصحف», the index of surahs and the facts of each one, which is enough to check those pages and
nothing else.

Gotchas:

- The first visit to `/` opens the tour, and every page of the script below is a first visit: look at another address,
  such as `/page/50`, or set `reader-tour` to `1` in `localStorage`.
- Without a pack, surah 1 has no previous link and surah 114 no next link; a pager change needs both ends.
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
    await page.goto(`${base}/page/20`);
    await page.getByRole("button", { name: "البحث", exact: true }).click(); // the flow under test
    await page.getByRole("textbox").fill("٦٠٠");
    await page.getByRole("textbox").press("Enter");
    await page.waitForURL(`${base}/page/600`);
    await page.screenshot({ path: `${out}/page-phone-light.png`, fullPage: true });
    console.log("errors:", errors);
    await browser.close();
  })();
  ```

- For pages that only need looking at, `scripts/screenshots.mjs` takes each page at the three widths in the light
  and dark themes, each under the opposite system colour scheme, and reports what a screenshot does not
  show: console errors, the HTTP status, `lang` and `dir`, the theme applied and sideways scrolling. Then open the
  screenshots and look at them.

  ```sh
  node .agents/skills/verify-web/scripts/screenshots.mjs "http://localhost:$PORT" <scratch dir> /page/50 /surah/2
  ```

- If you cannot drive the flow, say so in the report: a screenshot alone is not a PASS for a flow.

Check, for each page the change touches:

- **The flow itself.** Go through what changed: links, search, the theme switcher. Read the browser
  console for errors and hydration warnings.
- **Texts.** They come from `apps/web/messages/ar.json`; a missing key shows its name.
- **Direction.** Every page is right to left: margins, icons and alignment sit on the right side for it. See
  the [rules for the web app](../../../docs/internals/rtl.md#web-app-appsweb).
- **Widths.** A phone (390 px), a tablet (768 px) and a desktop (1280 px): the Tailwind `sm`, `md` and `lg`
  breakpoints. Nothing scrolls sideways, nothing overlaps. In the reader also a phone on its side (844 × 390), which
  the script does not take.
- **Themes.** «فاتح» and «داكن»; the script sets each through `localStorage`. «حسب النظام»
  follows `prefers-color-scheme`: check it, and where the theme is chosen, when you changed either. When you changed
  colours, also the white and the black background and the themes of «السمة», in the settings.

Save screenshots in your scratch directory.

## 3. Report

End with one line, `PASS`, `FAIL: <what is wrong>` or `BLOCKED: <reason>`, then the pages, widths and themes
you looked at and the screenshot paths. A combination you did not check is not covered by PASS; list it.
Pre-existing console errors count too: list them, and say whether your change caused them.

For a FAIL, give the steps that lead to it, the screenshot that shows it and one sentence on what is wrong. If you
fixed something and it still fails after three rounds, stop and hand it back with what you tried.
