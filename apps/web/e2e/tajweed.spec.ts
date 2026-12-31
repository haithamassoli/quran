import { expect, type Page, test } from "@playwright/test";
import { catalog, lines, mushaf, pageOf } from "./reader";

/*
 * The tajweed mushaf without a data pack or the font host. Page 1 is synthetic but holds as many ayahs per line as
 * the native index's row for it, so the index route (served from the repository) pairs with it; the stubbed font
 * host answers with bytes whose SHA-256 is not the reviewed one, which must keep the ordinary page.
 */
const ayahsPerLine: Record<number, number[]> = {
  6: [1],
  7: [2],
  8: [3, 4],
  9: [5, 6],
  10: [6, 7],
  11: [7],
  12: [7],
};

async function reader(page: Page) {
  // Upright: one page, without its facing neighbour.
  await page.setViewportSize({ width: 768, height: 1024 });
  await page.addInitScript(() => localStorage.setItem("reader-tour", "1"));
  // No font host: the ordinary page draws from its line images. A test that stubs the host routes it again.
  await page.route("https://verses.quran.foundation/**", (route) => route.abort());
  await mushaf(page, {
    catalog: () => catalog(7),
    page: (id) =>
      pageOf(id, {
        ayahs: [1, 2, 3, 4, 5, 6, 7].map((ayah) => ({
          surah: 1,
          ayah,
          key: 1000 + ayah,
          page: 1,
          text: "نص تجريبي",
          section: 1,
        })),
        lines: lines(...Object.keys(ayahsPerLine).map(Number)),
        words: Object.entries(ayahsPerLine).flatMap(([line, ayahs]) =>
          ayahs.map((ayah, i) => ({
            key: 1_000_000 + ayah * 1000 + Number(line),
            surah: 1,
            ayah,
            word: Number(line),
            line: Number(line),
            text: "نموذج",
            left: 1 - (i + 1) / ayahs.length,
            right: 1 - i / ayahs.length,
          })),
        ),
        markers: [],
      }),
  });
}

async function chooseTajweed(page: Page) {
  await page.getByRole("button", { name: "الوضع: المصحف", exact: true }).click();
  await page.getByRole("menuitem", { name: "المصحف المجوّد" }).click();
}
/** What the page says when its colours did not come, in a live region that is there before it. */
const failure = (page: Page) =>
  page
    .locator("[data-page='1'] [role='status'] > div")
    .filter({ hasText: "تعذّر تحميل ألوان التجويد" });

test("a font that is not the reviewed one keeps the ordinary page, with a retry", async ({
  page,
}) => {
  await reader(page);
  let downloads = 0;
  let answer = () => {};
  const held = new Promise<void>((resolve) => {
    answer = resolve;
  });
  await page.route("https://verses.quran.foundation/**", async (route) => {
    downloads++;
    await held;
    return route.fulfill({ contentType: "font/ttf", body: "not the reviewed font" });
  });
  await page.goto("/surah/1");
  await chooseTajweed(page);

  // A screen reader speaks what changes inside a live region it already knows, not one that comes with its text.
  await expect(page.locator("[data-page='1'] [role='progressbar']")).toBeVisible();
  const regions = page.locator("[data-page='1'] [role='status']");
  await expect(regions).toHaveCount(1);
  await expect(regions).toBeEmpty();
  const region = await regions.elementHandle();
  answer();

  const message = failure(page);
  await expect(message).toBeVisible();
  expect(await region?.textContent()).toContain("تعذّر تحميل ألوان التجويد");
  expect(downloads).toBeGreaterThan(0);
  // The plain line images stay in place of the coloured lines.
  await expect(page.locator("[data-page='1'] .tajweed-run")).toHaveCount(0);
  await expect(page.locator("[data-page='1'] .ink")).toHaveCount(7);

  const before = downloads;
  await message.getByRole("button", { name: "إعادة المحاولة" }).click();
  await expect(message).toBeVisible();
  expect(downloads).toBeGreaterThan(before);
  await message.getByRole("button", { name: "إغلاق" }).click();
  await expect(message).toHaveCount(0);

  // The mode is kept for the next visit.
  await expect.poll(() => page.evaluate(() => localStorage.getItem("reader-mode"))).toBe("tajweed");
});

test("a font host that never answers leaves the opening page to its line images, with nothing asked for twice", async ({
  page,
}) => {
  await reader(page);
  await page.route("https://verses.quran.foundation/**", () => {});
  // The page's first script (boot.tsx) asks before the site's own code and stylesheets are here, and the reader takes
  // its answers over (data.ts `takeEarly`): without the script, or with a name the two no longer agree on, the reader
  // would still open, only later or with everything downloaded twice.
  let release = () => {};
  const code = new Promise<void>((resolve) => {
    release = resolve;
  });
  await page.route("**/_next/static/**", (route) => code.then(() => route.continue()));
  const asked: string[] = [];
  page.on("request", (request) => {
    const { pathname } = new URL(request.url());
    if (/^\/api\/(tajweed\/|mushaf\/(catalog|page\/1$))|\/p1\.ttf$/.test(pathname))
      asked.push(pathname.split("/").slice(-2).join("/"));
  });
  const opening = ["mushaf/catalog", "page/1", "tajweed/1", "ttf/p1.ttf"];
  await page.goto("/", { waitUntil: "commit" });
  await expect.poll(() => asked.toSorted()).toEqual(opening);
  release();
  await expect(page.locator("[data-page='1'] .ink")).toHaveCount(7);
  expect(asked.toSorted()).toEqual(opening);
});

test("line images given up for a font that came late draw the page after all when the font is no good", async ({
  page,
}) => {
  await reader(page);
  let answer = () => {};
  const font = new Promise<void>((resolve) => {
    answer = resolve;
  });
  await page.route("https://verses.quran.foundation/**", async (route) => {
    await font;
    return route.fulfill({ contentType: "font/ttf", body: "not the reviewed font" });
  });
  // On a slow connection the font host answers while the reader's code and the line images are still on their way. Not
  // the stylesheets: Chrome keeps the images waiting for those.
  let release = () => {};
  const code = new Promise<void>((resolve) => {
    release = resolve;
  });
  await page.route("**/_next/static/**/*.js", (route) => code.then(() => route.continue()));
  let asked = 0;
  await page.route("**/api/mushaf/lines/1/*.png", (route) => {
    asked++;
    return asked > 7 ? route.fallback() : undefined;
  });
  let stopped = 0;
  page.on("requestfailed", (request) => {
    if (request.url().includes("/api/mushaf/lines/")) stopped++;
  });
  await page.goto("/", { waitUntil: "commit" });
  await expect.poll(() => asked).toBe(7);
  answer();
  await expect.poll(() => stopped).toBe(7);
  release();
  await expect(page.locator("[data-page='1'] .ink")).toHaveCount(7);
  expect(asked).toBe(14);
});

test("the tajweed code that could not be loaded keeps the ordinary page, with a retry that loads it", async ({
  page,
}) => {
  await reader(page);
  let downloads = 0;
  await page.route("https://verses.quran.foundation/**", (route) => {
    downloads++;
    return route.fulfill({ contentType: "font/ttf", body: "not the reviewed font" });
  });
  // The connection drops once the reader is open: the tajweed mode's own code cannot arrive.
  let offline = false;
  await page.route("**/_next/static/chunks/**", (route) =>
    offline ? route.abort("internetdisconnected") : route.continue(),
  );
  await page.goto("/surah/1");
  await expect(page.locator("[data-page='1'] .ink")).toHaveCount(7);
  // The controls, the menu of the modes with them, have come by now.
  await page.waitForLoadState("networkidle");
  offline = true;
  await chooseTajweed(page);

  const message = failure(page);
  await expect(message).toBeVisible();
  await expect(page.locator("[data-page='1'] .ink")).toHaveCount(7);
  // The ordinary page asked for its fonts already (and drew from its images when they did not match): only the
  // tajweed code's own request counts from here.
  const before = downloads;

  // Back online, «إعادة المحاولة» imports the code again, which asks for the page's font.
  offline = false;
  await message.getByRole("button", { name: "إعادة المحاولة" }).click();
  await expect.poll(() => downloads).toBeGreaterThan(before);
  await expect(message).toBeVisible();
});

test("the tajweed code's failure is told again after its message was closed and the mode taken again", async ({
  page,
}) => {
  await reader(page);
  let offline = false;
  await page.route("**/_next/static/chunks/**", (route) =>
    offline ? route.abort("internetdisconnected") : route.continue(),
  );
  await page.goto("/surah/1");
  await expect(page.locator("[data-page='1'] .ink")).toHaveCount(7);
  // The controls, the menu of the modes with them, have come by now.
  await page.waitForLoadState("networkidle");
  offline = true;
  const message = failure(page);
  await chooseTajweed(page);
  await expect(message).toBeVisible();
  await message.getByRole("button", { name: "إغلاق" }).click();
  await expect(message).toBeHidden();

  await page.getByRole("button", { name: "الوضع: المصحف المجوّد", exact: true }).click();
  await page.getByRole("menuitem", { name: "المصحف", exact: true }).click();
  await chooseTajweed(page);
  await expect(message).toBeVisible();
});

test("the colour key names each colour and keeps the one chosen", async ({ page }) => {
  await reader(page);
  await page.addInitScript(() => localStorage.setItem("reader-mode", "tajweed"));
  await page.goto("/surah/1");
  await page.getByRole("button", { name: "مفتاح ألوان التجويد", exact: true }).click();
  const key = page.getByRole("dialog", { name: "مفتاح ألوان التجويد" });
  // Every rule, the madds together, and the eight rules.
  await expect(key.locator("[aria-pressed]")).toHaveCount(10);
  await expect(key.getByRole("button", { name: "كل الأحكام", pressed: true })).toBeVisible();
  const normal = key.getByRole("button", { name: "مدّ طبيعي حركتان" });
  await expect(normal.locator(".tajweed-swatch")).toHaveCSS(
    "background-image",
    /^conic-gradient\(rgb\(153, 112, 0\)/,
  );
  // The native file's numbers for page 1.
  await expect(key.getByRole("button", { name: "مدّ لازم" })).toContainText("كلمة واحدة");
  await expect(key.getByText("خطوط مجمع الملك فهد من مؤسسة القرآن")).toBeVisible();

  await key.getByRole("button", { name: /^قلقلة/ }).click();
  await expect(key).toBeHidden();
  const palette = page.getByRole("button", { name: "مفتاح ألوان التجويد، التركيز على: قلقلة" });
  await expect(palette.locator(".tajweed-swatch")).toBeVisible();
  await page.reload();
  await palette.click();
  await expect(key.getByRole("button", { name: /^قلقلة/, pressed: true })).toBeVisible();
});
