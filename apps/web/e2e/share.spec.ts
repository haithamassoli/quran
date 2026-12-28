import { expect, type Page, test } from "@playwright/test";

// The share page over a synthetic one-ayah surah, as reader.spec.ts builds its reader: CI has no data pack.
async function reader(page: Page) {
  await page.route("**/api/mushaf/**", async (route) => {
    const url = new URL(route.request().url());
    const [, , , name, id] = url.pathname.split("/");
    if (name === "catalog")
      return route.fulfill({
        json: {
          surahs: [{ surah: 1, page: 1, end: 604, name: "نموذج", count: 3, title: 0, place: 0 }],
          juz: [{ juz: 1, page: 1, name: "جزء", surah: 1, ayah: 1 }],
          quarters: [],
          books: [{ book: 1, name: "كتاب", author: "مؤلف" }],
        },
      });
    if (name === "page")
      return route.fulfill({
        json: {
          page: Number(id),
          surahs: [1],
          juz: 1,
          ayahs: [{ surah: 1, ayah: 1, key: 1001, page: Number(id), text: "نص", section: 1 }],
          lines: Array.from({ length: 15 }, (_, i) => ({ line: i + 1, type: 3, empty: 1 })),
          words: [],
          rects: [],
          markers: [{ key: 1001, line: 8, x: 0.3, y: 0.5 }],
          headers: [],
        },
      });
    if (name === "tafsir") return route.fulfill({ json: { 1001: "تفسير {الآية}¬حاشية¥" } });
    if (name === "lines" || name === "ornaments")
      return route.fulfill({
        contentType: "image/svg+xml",
        body: '<svg xmlns="http://www.w3.org/2000/svg" width="20" height="20"/>',
      });
    return route.abort();
  });
  await page.route("**/api/share/1", (route) =>
    route.fulfill({
      json: {
        ayahs: [1, 2, 3].map((ayah) => ({
          ayah,
          page: 1,
          uthmani: `نَصّٞ ${ayah}`,
          imlaei: "وَادْخُلِي جَنَّتِي",
        })),
      },
    }),
  );
  // Record what the page hands the system share sheet, which a test cannot open.
  await page.addInitScript(() => {
    Object.defineProperty(navigator, "share", {
      value: async (data: ShareData) => {
        (window as unknown as { shared: ShareData }).shared = data;
      },
    });
  });
}
const button = (page: Page, name: string) => page.getByRole("button", { name, exact: true });

test("an ayah range is shared as text in the chosen script, with its tafsir and link", async ({
  page,
}) => {
  await page.setViewportSize({ width: 375, height: 667 });
  await reader(page);
  await page.goto("/surah/1");
  await page.locator("[data-page='1'] [data-ayah]").click();
  await button(page, "مشاركة").click();
  const sheet = page.getByRole("dialog", { name: "مشاركة" });
  await expect(button(page, "مشاركة آية واحدة")).toBeVisible();

  await sheet.getByRole("radio", { name: "نص", exact: true }).click();
  await button(page, "إلى: الآية التالية").click();
  await button(page, "إلى: الآية التالية").click();
  await expect(button(page, "من: الآية السابقة")).toBeDisabled();
  await expect(button(page, "مشاركة ٣ آيات")).toBeEnabled();
  // The radio itself is hidden in its row: the row is what the reader taps.
  await sheet.getByText("بلا تشكيل", { exact: true }).click();
  await expect(sheet.getByRole("radio", { name: /بلا تشكيل/ })).toBeChecked();
  // Only the choices scroll to it, not the page with the share button at its foot.
  const scrolled = await sheet.locator(".share-body").evaluate((body) => {
    let top = 0;
    for (let el = body.parentElement; el; el = el.parentElement) top += el.scrollTop;
    return top;
  });
  expect(scrolled).toBe(0);
  await sheet.getByRole("combobox").selectOption({ label: "كتاب" });
  await expect(page.getByTestId("share-text")).toContainText("كتاب:");

  await button(page, "مشاركة ٣ آيات").click();
  const shared = await page.waitForFunction(
    () => (window as unknown as { shared?: ShareData }).shared,
  );
  expect(await shared.jsonValue()).toEqual({
    text: "﴿وادخلي جنّتي (١) وادخلي جنّتي (٢) وادخلي جنّتي (٣)﴾ [نموذج: ١-٣]\n\nكتاب:\n\n(١) تفسير ﴿الآية﴾",
    // The public site's, whichever server shares it.
    url: "https://quran.assoli.site/surah/1/1-3",
  });

  // Escape steps back to the ayah's sheet. The choices of how are remembered; the range starts again from the ayah.
  await page.keyboard.press("Escape");
  await expect(sheet).toHaveCount(0);
  await page.getByRole("dialog").getByRole("button", { name: "مشاركة", exact: true }).click();
  await expect(button(page, "مشاركة آية واحدة")).toBeEnabled();
  await expect(sheet.getByRole("radio", { name: "نص", exact: true })).toBeChecked();
  await expect(sheet.getByRole("radio", { name: /بلا تشكيل/ })).toBeChecked();
});

test("a picture takes the link along as its caption, unless it is turned off", async ({ page }) => {
  await page.setViewportSize({ width: 390, height: 844 });
  await reader(page);
  await page.addInitScript(() => {
    Object.defineProperty(navigator, "canShare", { value: () => true });
  });
  // Any face will do to draw a picture, which waits for the Quran's.
  await page.route("**/api/mushaf/fonts/*", (route) =>
    route.fulfill({ path: "src/lib/thmanyah/thmanyahsans-Regular.woff2" }),
  );
  await page.goto("/surah/1?mode=tajweed");
  await page.locator("[data-page='1'] [data-ayah]").click();
  await button(page, "مشاركة").click();
  const shared = async () => {
    await button(page, "مشاركة آية واحدة").click();
    const data = await page.waitForFunction(() => {
      const { shared } = window as unknown as { shared?: ShareData };
      return shared && { text: shared.text, files: shared.files?.length };
    });
    await page.evaluate(() => {
      (window as unknown as { shared?: ShareData }).shared = undefined;
    });
    return data.jsonValue();
  };
  await expect(button(page, "مشاركة آية واحدة")).toBeEnabled();
  expect(await shared()).toEqual({
    text: "نموذج: ١\nhttps://quran.assoli.site/surah/1/1",
    files: 1,
  });
  await page.getByRole("switch", { name: /فتح الرابط بالوضع الحالي/ }).click();
  expect((await shared())?.text).toContain("/surah/1/1?mode=tajweed");
  await page.getByRole("switch", { name: /إرفاق الرابط/ }).click();
  expect(await shared()).toEqual({ files: 1 });
});
