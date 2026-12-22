// Screenshots of web pages at the three widths and in the light and dark themes, with the checks a
// screenshot cannot show: console errors, the HTTP status, lang/dir, the theme applied and sideways scrolling. Uses
// the Playwright of apps/web, so nothing else needs installing.
//
//   node .agents/skills/verify-web/scripts/screenshots.mjs <base URL> <out dir> <path>...
//   node .agents/skills/verify-web/scripts/screenshots.mjs http://localhost:4123 /tmp/shots / /surah/2 /surah/114
//
// Prints one line per page, width and theme, then the problems found; exits 1 when there is one, 2 on bad usage.
// It only looks: a flow (search, links, the theme menu) still needs driving, see SKILL.md.

import { mkdirSync } from "node:fs";
import { createRequire } from "node:module";
import { fileURLToPath } from "node:url";

const WIDTHS = [
  ["phone", 390, 844],
  ["tablet", 768, 1024],
  ["desktop", 1280, 800],
];
// "system" is left out: it resolves to light or dark, which are both taken explicitly.
const THEMES = ["light", "dark"];

const [base, out, ...paths] = process.argv.slice(2);
if (!base || !out || paths.length === 0) {
  console.error("usage: screenshots.mjs <base URL> <out dir> <path>...");
  process.exit(2);
}

const root = fileURLToPath(new URL("../../../../", import.meta.url));
const { chromium } = createRequire(`${root}apps/web/package.json`)("@playwright/test");

mkdirSync(out, { recursive: true });
console.log(`Screenshots in ${out}`);
// "<path>: <problem>" -> the widths and themes it was seen in, so a problem of every combination prints once.
const problems = new Map();
const browser = await chromium.launch();
try {
  for (const path of paths) {
    const slug = path.replace(/^\/|\/$/g, "").replace(/\//g, "-") || "home";
    for (const [widthName, width, height] of WIDTHS) {
      for (const theme of THEMES) {
        // The system scheme is the opposite of the theme chosen: a style that follows prefers-color-scheme
        // instead of the stored theme shows up wrong, where a matching scheme would hide it.
        const context = await browser.newContext({
          viewport: { width, height },
          colorScheme: theme === "dark" ? "light" : "dark",
        });
        // next-themes reads its choice from localStorage before the first paint. A sandboxed or opaque frame
        // has no localStorage; it must not turn into a console error of the page.
        await context.addInitScript((value) => {
          try {
            localStorage.setItem("theme", value);
          } catch {}
        }, theme);
        const label = `${path} ${widthName} ${theme}`;
        const file = `${slug}-${widthName}-${theme}.png`;
        const found = [];
        try {
          const page = await context.newPage();
          const errors = [];
          page.on("pageerror", (error) => errors.push(error.message));
          page.on(
            "console",
            (message) => message.type() === "error" && errors.push(message.text()),
          );

          // The dev server compiles a route on its first request, which can take longer than the default 30 s.
          const response = await page.goto(new URL(path, base).href, {
            waitUntil: "networkidle",
            timeout: 120_000,
          });
          const facts = await page.evaluate(() => ({
            lang: document.documentElement.lang,
            dir: document.documentElement.dir,
            theme: document.documentElement.dataset.theme,
            overflow: document.documentElement.scrollWidth - document.documentElement.clientWidth,
          }));
          await page.screenshot({ path: `${out}/${file}`, fullPage: true });

          if (response && !response.ok()) found.push(`HTTP ${response.status()}`);
          if (facts.lang !== "ar" || facts.dir !== "rtl")
            found.push(`lang=${facts.lang} dir=${facts.dir}`);
          if (facts.theme !== theme)
            found.push(`theme ${facts.theme ?? "none"} instead of ${theme}`);
          if (facts.overflow > 0) found.push(`scrolls sideways by ${facts.overflow}px`);
          for (const error of errors) found.push(`console: ${error}`);
        } catch (error) {
          // One page that cannot load must not lose the results of the others.
          found.push(`could not load or capture: ${error.message.split("\n")[0]}`);
        } finally {
          await context.close();
        }
        for (const problem of new Set(found)) {
          const key = `${path}: ${problem}`;
          problems.set(key, [...(problems.get(key) ?? []), `${widthName} ${theme}`]);
        }
        console.log(`${found.length === 0 ? "ok     " : "PROBLEM"} ${label} -> ${file}`);
      }
    }
  }
} finally {
  await browser.close();
}

if (problems.size > 0) {
  const everywhere = WIDTHS.length * THEMES.length;
  console.log(`\n${problems.size} problem(s):`);
  for (const [problem, seen] of problems) {
    console.log(
      `  ${problem} (${seen.length === everywhere ? "every width and theme" : seen.join(", ")})`,
    );
  }
  process.exit(1);
}
console.log(
  "\nNo problem found. Now look at the screenshots: these checks do not see a misplaced element.",
);
