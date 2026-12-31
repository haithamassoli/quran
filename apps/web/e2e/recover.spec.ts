import { expect, type Page, test } from "@playwright/test";
import { reader } from "./reader";

// A visit whose files did not all come (src/reader/recover.tsx): the page opens by itself, and is never reloaded for
// nothing.

/** The path of the first file of [kind] that the page at [path] names. */
async function fileOf(page: Page, path: string, kind: "js" | "css") {
  const html = await (await page.request.get(path)).text();
  const found = new RegExp(`(?:src|href)="(/_next/static/[^"]+\\.${kind})"`).exec(html)?.[1];
  if (!found) throw new Error(`No .${kind} in ${path}`);
  return found;
}

/** Counts the documents the page loads, and the files its first script asks for again. */
function watch(page: Page) {
  const seen = { documents: 0, asked: 0 };
  page.on("request", (request) => {
    if (request.isNavigationRequest()) seen.documents++;
  });
  page.on("response", (response) => {
    const request = response.request();
    if (request.resourceType() === "fetch" && request.url().includes("/_next/static/"))
      seen.asked++;
  });
  return seen;
}

/** The page has gone on for a round trip to the server; it throws if the page was reloaded meanwhile. */
const goOn = (page: Page) => page.evaluate(async () => (await fetch("/robots.txt")).text());

test("a visit that lost a script opens once the site answers", async ({ page }) => {
  await reader(page);
  const seen = watch(page);
  const file = await fileOf(page, "/surah/1", "js");
  // The second time it is the page's first script that asks, and finds the connection still gone.
  await page.route(`**${file}`, (route) => route.abort("connectionreset"), { times: 2 });
  await page.goto("/surah/1", { waitUntil: "commit" });
  await expect(page.locator("[data-page='1']")).toBeVisible();
  expect(seen.documents).toBe(2);
});

test("a server that is busy for a moment costs one reload and not all of them", async ({
  page,
}) => {
  await reader(page);
  const seen = watch(page);
  const file = await fileOf(page, "/surah/1", "js");
  await page.route(`**${file}`, (route) => route.fulfill({ status: 503 }), { times: 3 });
  await page.goto("/surah/1", { waitUntil: "commit" });
  await expect(page.locator("[data-page='1']")).toBeVisible();
  expect(seen.documents).toBe(2);
});

for (const { storage, reloads } of [
  { storage: "counted", reloads: 3 },
  { storage: "blocked", reloads: 0 },
]) {
  test(`a file that stays missing does not reload the page for ever, with its storage ${storage}`, async ({
    page,
  }) => {
    await reader(page);
    if (storage === "blocked")
      await page.addInitScript(() =>
        Object.defineProperty(window, "sessionStorage", {
          get() {
            throw new DOMException("Blocked", "SecurityError");
          },
        }),
      );
    const seen = watch(page);
    const file = await fileOf(page, "/surah/1", "js");
    await page.route(`**${file}`, (route) => route.fulfill({ status: 404 }));
    await page.goto("/surah/1", { waitUntil: "commit" });
    await expect.poll(() => seen.asked).toBe(reloads + 1);
    await goOn(page);
    expect(seen.documents).toBe(reloads + 1);
  });
}

/**
 * Holds the page's script until a stylesheet has failed, as Safari and Firefox do: they run it only when the stylesheets
 * above it are settled. Chrome does on a busy machine at most.
 */
async function runLate(page: Page) {
  await page.route("**/surah/1", async (route) => {
    const response = await route.fetch();
    const html = await response.text();
    const held = html.replace(
      /<script type="module"[^>]*>(?=[^<]*__readerRuns)/,
      "<script type=held>",
    );
    expect(held).not.toBe(html);
    await route.fulfill({ response, body: held });
  });
  await page.addInitScript(() => {
    const run = (event: Event) => {
      if (!(event.target instanceof HTMLLinkElement)) return;
      removeEventListener("error", run, true);
      const script = document.createElement("script");
      script.text = document.querySelector("script[type=held]")?.textContent ?? "";
      document.head.append(script);
    };
    addEventListener("error", run, true);
  });
}

for (const late of [false, true]) {
  const when = late ? "before the script ran" : "while the script listened";

  test(`a stylesheet that failed ${when} is asked for again without a reload`, async ({ page }) => {
    await reader(page);
    if (late) await runLate(page);
    const seen = watch(page);
    const file = await fileOf(page, "/surah/1", "css");
    // The site has it again after a dropped connection and an answer of a server in trouble.
    let asked = 0;
    await page.route(`**${file}`, (route) => {
      asked++;
      if (asked === 1) return route.abort("connectionreset");
      return asked === 2 ? route.fulfill({ status: 503 }) : route.continue();
    });
    await page.goto("/surah/1");
    await expect(page.locator("[data-page='1']")).toBeVisible();
    // A stylesheet that is still broken does not let its rules be read.
    await expect
      .poll(() =>
        page.evaluate(
          (path) =>
            [...document.styleSheets].some((sheet) => {
              try {
                return sheet.href?.endsWith(path) && sheet.cssRules.length > 0;
              } catch {
                return false;
              }
            }),
          file,
        ),
      )
      .toBe(true);
    expect(seen.documents).toBe(1);
  });
}

test("a visit that lost its files before the script ran opens as well", async ({ page }) => {
  await reader(page);
  await runLate(page);
  const seen = watch(page);
  const [script, sheet] = [
    await fileOf(page, "/surah/1", "js"),
    await fileOf(page, "/surah/1", "css"),
  ];
  // The stylesheet fails last, so that nobody hears of the script.
  let lost = () => {};
  const scriptLost = new Promise<void>((resolve) => {
    lost = resolve;
  });
  page.on("requestfailed", (request) => {
    if (request.url().endsWith(script)) lost();
  });
  await page.route(`**${script}`, (route) => route.abort("connectionreset"), { times: 1 });
  await page.route(
    `**${sheet}`,
    async (route) => {
      await scriptLost;
      await route.abort("connectionreset");
    },
    { times: 1 },
  );
  await page.goto("/surah/1", { waitUntil: "commit" });
  await expect(page.locator("[data-page='1']")).toBeVisible();
  expect(seen.documents).toBe(2);
});

test("a page in use is not reloaded when code it asks for later does not come", async ({
  page,
}) => {
  await reader(page);
  const seen = watch(page);
  await page.goto("/surah/1");
  await expect(page.locator("[data-page='1']")).toBeVisible();
  await page.evaluate(async () => {
    const script = document.createElement("script");
    script.src = "/_next/static/chunks/missing.js";
    const sheet = document.createElement("link");
    sheet.rel = "stylesheet";
    sheet.href = "/_next/static/chunks/missing.css";
    for (const element of [script, sheet])
      await new Promise((resolve) => {
        element.addEventListener("error", resolve);
        document.head.append(element);
      });
  });
  await goOn(page);
  expect(seen).toMatchObject({ documents: 1, asked: 0 });
});

test("a file that the reader opens without is not asked for on and on", async ({ page }) => {
  await reader(page);
  await page.clock.install();
  const file = "/_next/static/chunks/spare.js";
  await page.route("**/surah/1", async (route) => {
    const response = await route.fetch();
    const body = (await response.text()).replace(
      "</head>",
      `<script async src="${file}"></script></head>`,
    );
    await route.fulfill({ response, body });
  });
  let asked = 0;
  await page.route(`**${file}`, (route) => {
    asked++;
    return route.abort("connectionreset");
  });
  await page.goto("/surah/1");
  await expect(page.locator("[data-page='1']")).toBeVisible();
  const before = asked;
  expect(before).toBeGreaterThan(0);
  await page.clock.runFor(30_000);
  await goOn(page);
  expect(asked).toBe(before);
});

test("a visit asks at once when the browser says that the connection is back", async ({ page }) => {
  await reader(page);
  await page.clock.install();
  let asked = 0;
  let gone = true;
  await page.route(`**${await fileOf(page, "/surah/1", "js")}`, (route) => {
    asked++;
    return gone ? route.abort("internetdisconnected") : route.continue();
  });
  await page.goto("/surah/1");
  // After some questions the pauses are long, and with the clock standing still the next one never ends.
  for (let half = 0; half < 4; half++) {
    await page.clock.runFor(30_000);
    await goOn(page);
  }
  await page.clock.pauseAt(await page.evaluate(() => Date.now() + 100));
  await goOn(page);
  const before = asked;
  expect(before).toBeGreaterThan(2);
  gone = false;
  await page.evaluate(() => dispatchEvent(new Event("online")));
  await expect.poll(() => asked).toBeGreaterThan(before);
  await page.clock.resume();
  await expect(page.locator("[data-page='1']")).toBeVisible();
});

test("a file that something blocks is not asked for all day", async ({ page }) => {
  await reader(page);
  await page.clock.install();
  const seen = watch(page);
  let asked = 0;
  await page.route(`**${await fileOf(page, "/surah/1", "js")}`, (route) => {
    asked++;
    return route.abort("blockedbyclient");
  });
  await page.goto("/surah/1");
  /** Half a minute for each question, and more of them than it asks. */
  const minutes = async (count: number) => {
    for (let half = 0; half < count * 2; half++) {
      await page.clock.runFor(30_000);
      await goOn(page);
    }
  };
  await minutes(30);
  const before = asked;
  expect(before).toBeGreaterThan(2);
  await minutes(5);
  expect(asked).toBe(before);
  expect(seen.documents).toBe(1);
});

test("a file that the code asks for before the reader runs does not reload the page", async ({
  page,
}) => {
  await reader(page);
  const seen = watch(page);
  const early = "/_next/static/chunks/early.js";
  await page.route("**/surah/1", async (route) => {
    const response = await route.fetch();
    // As the bundler puts one in.
    const add = `const s=document.createElement("script");s.src="${early}";document.head.append(s)`;
    const body = (await response.text()).replace("</head>", `<script>${add}</script></head>`);
    await route.fulfill({ response, body });
  });
  const failed = page.waitForResponse(`**${early}`);
  // The reader cannot run before the page has had the time to be loaded again.
  await page.route(`**${await fileOf(page, "/surah/1", "js")}`, async (route) => {
    await failed;
    await goOn(page);
    await goOn(page);
    await route.continue();
  });
  await page.goto("/surah/1");
  await expect(page.locator("[data-page='1']")).toBeVisible();
  expect(seen).toMatchObject({ documents: 1, asked: 0 });
});

test("a page without the reader is left alone by a script that did not come", async ({ page }) => {
  await page.clock.install();
  const seen = watch(page);
  let asked = 0;
  await page.route(`**${await fileOf(page, "/privacy", "js")}`, (route) => {
    asked++;
    return route.abort("connectionreset");
  });
  await page.goto("/privacy");
  await page.clock.runFor(30_000);
  await goOn(page);
  // The page's own request, and at most one before the script could know that no reader is in the page.
  expect(asked).toBeLessThanOrEqual(2);
  expect(seen.documents).toBe(1);
});
