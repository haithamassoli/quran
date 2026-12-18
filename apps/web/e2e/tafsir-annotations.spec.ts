import { expect, type Page, test } from "@playwright/test";

// A long tafsir, so that the highlighted passage is far below the top of the study sheet that opens it again.
const sentences = Array.from({ length: 40 }, (_, i) => `هذه الجملة رقم ${i + 1} من التفسير.`);

// Synthetic geometry and labels exercise the reader in CI without a data pack (as tafsir-marks.spec.ts).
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
    if (name === "page")
      return route.fulfill({
        json: {
          page: Number(id),
          surahs: [1],
          juz: 1,
          ayahs: [
            { surah: 1, ayah: 1, key: 1001, page: Number(id), text: "نص تجريبي", section: 1 },
          ],
          lines: Array.from({ length: 15 }, (_, i) => ({
            line: i + 1,
            type: 3,
            empty: Number(i !== 7),
          })),
          words: [],
          rects: [],
          markers: [{ key: 1001, line: 8, x: 0.3, y: 0.5 }],
          headers: [],
        },
      });
    if (name === "lines" || name === "ornaments")
      return route.fulfill({
        contentType: "image/svg+xml",
        body: '<svg xmlns="http://www.w3.org/2000/svg" width="20" height="20"><circle cx="10" cy="10" r="2"/></svg>',
      });
    if (name === "fonts") return route.abort();
    if (name === "tafsir") return route.fulfill({ json: { 1001: sentences.join(" ") } });
    return route.fulfill({ status: 404 });
  });
}

/**
 * A passage highlighted in the tafsir mode is listed in «التظليلات» with its colour, and its row opens the study sheet
 * on that tafsir scrolled to the passage, still highlighted.
 */
test("a highlighted passage is listed in the index and its row reveals it", async ({ page }) => {
  await reader(page);
  await page.goto("/surah/1");
  await page.getByRole("button", { name: "وضع القراءة", exact: true }).click();
  await page.getByRole("menuitem", { name: "وضع التفسير" }).click();

  const passage = page.locator("[data-segment]").filter({ hasText: "رقم ٣٥ من" });
  await passage.click();
  const toolbar = page.getByRole("toolbar", { name: "أدوات الجملة" });
  await toolbar.getByRole("button", { name: "تظليل «تدبّر»" }).click();
  await expect(
    toolbar.getByRole("button", { name: "تظليل «تدبّر»، محدد. المس لإزالته" }),
  ).toHaveAttribute("aria-pressed", "true");
  await page.keyboard.press("Escape");
  await expect(toolbar).toHaveCount(0);
  await expect(page.locator(".annotation[data-color='reflection']")).toHaveText(
    "هذه الجملة رقم ٣٥ من التفسير.",
  );

  await page.getByRole("button", { name: "الفهرس", exact: true }).click();
  await page.getByRole("button", { name: "التظليلات", exact: true }).click();
  const row = page.getByRole("button", { name: /هذه الجملة رقم ٣٥ من التفسير/ });
  await expect(row).toContainText("تدبّر");
  await expect(row).toContainText("كتاب");
  await row.click();

  const study = page.getByRole("dialog", { name: /^تفسير/ });
  const revealed = study.locator(".annotation[data-color='reflection']");
  await expect(revealed).toHaveText("هذه الجملة رقم ٣٥ من التفسير.");
  await expect(revealed).toBeInViewport();
});
