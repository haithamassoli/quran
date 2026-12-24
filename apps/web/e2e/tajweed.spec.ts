import { expect, type Page, test } from "@playwright/test";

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
  await page.route("**/api/mushaf/**", async (route) => {
    const [, , , name, id] = new URL(route.request().url()).pathname.split("/");
    if (name === "catalog")
      return route.fulfill({
        json: {
          surahs: [{ surah: 1, page: 1, end: 604, name: "نموذج", count: 7, title: 0, place: 0 }],
          juz: [{ juz: 1, page: 1, name: "جزء", surah: 1, ayah: 1 }],
          quarters: [],
          books: [{ book: 1, name: "كتاب", author: "مؤلف" }],
        },
      });
    if (name === "page") {
      const words = Object.entries(ayahsPerLine).flatMap(([line, ayahs]) =>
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
      );
      return route.fulfill({
        json: {
          page: Number(id),
          surahs: [1],
          juz: 1,
          ayahs: [1, 2, 3, 4, 5, 6, 7].map((ayah) => ({
            surah: 1,
            ayah,
            key: 1000 + ayah,
            page: 1,
            text: "نص تجريبي",
            section: 1,
          })),
          lines: Array.from({ length: 15 }, (_, i) => ({
            line: i + 1,
            type: 3,
            empty: Number(!ayahsPerLine[i + 1]),
          })),
          words,
          rects: [],
          markers: [],
          headers: [],
        },
      });
    }
    if (name === "lines" || name === "ornaments")
      return route.fulfill({
        contentType: "image/svg+xml",
        body: '<svg xmlns="http://www.w3.org/2000/svg" width="20" height="20"><circle cx="10" cy="10" r="2"/></svg>',
      });
    if (name === "fonts") return route.abort();
    return route.fulfill({ status: 404 });
  });
}

test("a font that is not the reviewed one keeps the ordinary page, with a retry", async ({
  page,
}) => {
  await reader(page);
  let downloads = 0;
  await page.route("https://verses.quran.foundation/**", (route) => {
    downloads++;
    return route.fulfill({ contentType: "font/ttf", body: "not the reviewed font" });
  });
  await page.goto("/surah/1");
  await page.getByRole("button", { name: "القراءة والعرض: وضع القراءة", exact: true }).click();
  await page.getByRole("button", { name: "المصحف المجوّد", exact: true }).click();

  const message = page
    .locator("[data-page='1']")
    .getByRole("status")
    .filter({ hasText: "تعذّر تحميل ألوان التجويد" });
  await expect(message).toBeVisible();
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
  // «القراءة والعرض», which holds the modes beside the rails, came with the page (reader.tsx).
  await page.waitForLoadState("networkidle");
  offline = true;
  await page.getByRole("button", { name: "القراءة والعرض: وضع القراءة", exact: true }).click();
  await page.getByRole("button", { name: "المصحف المجوّد", exact: true }).click();

  const message = page
    .locator("[data-page='1']")
    .getByRole("status")
    .filter({ hasText: "تعذّر تحميل ألوان التجويد" });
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
  // «القراءة والعرض», which holds the modes beside the rails, came with the page (reader.tsx).
  await page.waitForLoadState("networkidle");
  offline = true;
  const message = page
    .locator("[data-page='1']")
    .getByRole("status")
    .filter({ hasText: "تعذّر تحميل ألوان التجويد" });
  await page.getByRole("button", { name: "القراءة والعرض: وضع القراءة", exact: true }).click();
  await page.getByRole("button", { name: "المصحف المجوّد", exact: true }).click();
  await expect(message).toBeVisible();
  await message.getByRole("button", { name: "إغلاق" }).click();
  await expect(message).toBeHidden();

  await page.getByRole("button", { name: "القراءة والعرض: المصحف المجوّد", exact: true }).click();
  await page.getByRole("button", { name: "وضع القراءة", exact: true }).click();
  await page.getByRole("button", { name: "القراءة والعرض: وضع القراءة", exact: true }).click();
  await page.getByRole("button", { name: "المصحف المجوّد", exact: true }).click();
  await expect(message).toBeVisible();
});

test("the colour key names each colour and keeps the one chosen", async ({ page }) => {
  await reader(page);
  await page.route("https://verses.quran.foundation/**", (route) => route.abort());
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
