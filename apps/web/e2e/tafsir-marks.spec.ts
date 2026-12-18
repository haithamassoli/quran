import { expect, type Page, test } from "@playwright/test";

// Synthetic geometry and labels exercise the reader in CI without a data pack.
async function reader(page: Page) {
  await page.route("**/api/mushaf/**", async (route) => {
    const url = new URL(route.request().url());
    const [, , , name, id] = url.pathname.split("/");
    if (name === "catalog")
      return route.fulfill({
        json: {
          surahs: [{ surah: 1, page: 1, end: 604, name: "نموذج", count: 1, title: 0, place: 0 }],
          juz: [{ juz: 1, page: 1, name: "جزء", surah: 1, ayah: 1 }],
          quarters: [],
          books: [{ book: 1, name: "كتاب", author: "مؤلف" }],
        },
      });
    if (name === "page") {
      const number = Number(id);
      return route.fulfill({
        json: {
          page: number,
          surahs: [1],
          juz: 1,
          ayahs: [{ surah: 1, ayah: 1, key: 1001, page: number, text: "نص تجريبي", section: 1 }],
          lines: Array.from({ length: 15 }, (_, i) => ({
            line: i + 1,
            type: 3,
            empty: Number(i !== 7),
          })),
          words: [
            {
              key: 1001001,
              surah: 1,
              ayah: 1,
              word: 1,
              line: 8,
              text: "نموذج",
              left: 0.4,
              right: 0.6,
            },
          ],
          rects: [],
          markers: [{ key: 1001, line: 8, x: 0.3, y: 0.5 }],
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
    if (name === "tafsir") return route.fulfill({ json: { 1001: "تفسير تجريبي" } });
    if (name === "study") return route.fulfill({ json: { word: { meaning: "معنى تجريبي" } } });
    return route.fulfill({ status: 404 });
  });
}
const button = (page: Page, name: string) => page.getByRole("button", { name, exact: true });

/**
 * A tafsir carries its own star, note and bookmark, apart from its ayah's (navigation/library.ts `Saved.book`); the
 * index lists them with the book's name and opens that tafsir again. «نسخ الآية» and «نسخ النص» say they copied.
 */
test("a tafsir's star is listed with its book and opens that book again", async ({ page }) => {
  await reader(page);
  await page.goto("/surah/1");
  await page.locator("[data-page='1'] [data-ayah]").click();
  await page.getByRole("button", { name: /^المكتبة/ }).click();
  const study = page.getByRole("dialog").last();
  await study.getByRole("button", { name: "إعراب الآية", exact: true }).click();
  await expect(study.getByText("تفسير تجريبي")).toBeVisible();
  const star = study.getByRole("button", { name: "إضافة إلى المفضلة", exact: true });
  await expect(star).toHaveAttribute("aria-pressed", "false");
  await star.click();
  await expect(star).toHaveAttribute("aria-pressed", "true");
  await page.keyboard.press("Escape");
  await expect(page.getByRole("dialog")).toHaveCount(0);

  await button(page, "الفهرس").click();
  await button(page, "المفضلة").click();
  const row = page.getByRole("button", { name: /إعراب الآية/ });
  await expect(row).toBeVisible();
  await row.click();
  const reopened = page.getByRole("dialog").last();
  await expect(reopened.getByRole("button", { name: "إعراب الآية", exact: true })).toHaveAttribute(
    "aria-pressed",
    "true",
  );
  await expect(
    reopened.getByRole("button", { name: "إضافة إلى المفضلة", exact: true }),
  ).toHaveAttribute("aria-pressed", "true");
  await page.keyboard.press("Escape");
  // The ayah's own star stays off: its sheet still offers to add it.
  await page.locator("[data-page='1'] [data-ayah]").click();
  await expect(button(page, "إضافة إلى المفضلة")).toBeVisible();
});

test("copying the ayah and a tafsir puts their text on the clipboard and says so", async ({
  page,
  context,
}) => {
  await context.grantPermissions(["clipboard-read", "clipboard-write"]);
  await reader(page);
  await page.goto("/surah/1");
  await page.locator("[data-page='1'] [data-ayah]").click();
  await button(page, "نسخ الآية").click();
  await expect(page.getByRole("status").filter({ hasText: "نُسخت الآية" })).toBeVisible();
  await expect(page.getByRole("dialog")).toHaveCount(0);
  expect(await page.evaluate(() => navigator.clipboard.readText())).toBe("﴿نص تجريبي﴾ [نموذج: ١]");

  await page.locator("[data-page='1'] [data-ayah]").click();
  await page.getByRole("button", { name: /^المكتبة/ }).click();
  await page.getByRole("dialog").last().getByRole("button", { name: "نسخ النص" }).click();
  await expect(page.getByRole("status").filter({ hasText: "نُسخ النص" })).toBeVisible();
  expect(await page.evaluate(() => navigator.clipboard.readText())).toBe(
    "﴿نص تجريبي﴾ [نموذج: ١]\n\nكتاب:\n\nتفسير تجريبي",
  );
});
