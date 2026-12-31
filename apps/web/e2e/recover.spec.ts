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

for (const { storage, reloads } of [
  { storage: "counted", reloads: 3 },
  { storage: "blocked", reloads: 1 },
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

test("a stylesheet that did not come is asked for again without a reload", async ({ page }) => {
  await reader(page);
  const seen = watch(page);
  const file = await fileOf(page, "/surah/1", "css");
  await page.route(`**${file}`, (route) => route.abort("connectionreset"), { times: 1 });
  await page.goto("/surah/1");
  await expect(page.locator("[data-page='1']")).toBeVisible();
  await expect
    .poll(() =>
      page.evaluate(
        (path) =>
          [...document.styleSheets].some(
            ({ href, cssRules }) => href?.endsWith(path) && cssRules.length > 0,
          ),
        file,
      ),
    )
    .toBe(true);
  expect(seen.documents).toBe(1);
});

test("a page in use is not reloaded when code it asks for later does not come", async ({
  page,
}) => {
  await reader(page);
  const seen = watch(page);
  await page.goto("/surah/1");
  await expect(page.locator("[data-page='1']")).toBeVisible();
  await page.evaluate(
    () =>
      new Promise((resolve) => {
        const script = document.createElement("script");
        script.src = "/_next/static/chunks/missing.js";
        script.addEventListener("error", resolve);
        document.head.append(script);
      }),
  );
  await goOn(page);
  expect(seen).toMatchObject({ documents: 1, asked: 0 });
});
