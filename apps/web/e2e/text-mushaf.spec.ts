import { expect, type Page, test } from "@playwright/test";

// The text mushaf a page at a time and the tafsir mode's text size, on synthetic pages: CI has no data pack. The
// column of all the pages, the default direction, has its own file (text-column.spec.ts).
async function reader(page: Page) {
  await page.addInitScript(() => {
    localStorage.setItem("reader-tour", "1");
    localStorage.setItem("reader-vertical", "0");
  });
  await page.route("**/api/mushaf/**", async (route) => {
    const url = new URL(route.request().url());
    const [, , , name, id] = url.pathname.split("/");
    if (name === "catalog")
      return route.fulfill({
        json: {
          surahs: [{ surah: 1, page: 1, end: 604, name: "نموذج", count: 2, title: 0, place: 0 }],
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
          ayahs: [
            { surah: 1, ayah: 1, key: 1001, page: number, text: "نص تجريبي", section: 1 },
            { surah: 1, ayah: 2, key: 1002, page: number, text: "آية ثانية", section: 1 },
          ],
          lines: Array.from({ length: 15 }, (_, i) => ({
            line: i + 1,
            type: 3,
            empty: Number(i !== 7 && i !== 8),
          })),
          words: [
            {
              key: 1001001,
              surah: 1,
              ayah: 1,
              word: 1,
              line: 8,
              text: "نص",
              left: 0.4,
              right: 0.6,
            },
            {
              key: 1002001,
              surah: 1,
              ayah: 2,
              word: 1,
              line: 9,
              text: "آية",
              left: 0.4,
              right: 0.6,
            },
          ],
          rects: [],
          markers: [
            { key: 1001, line: 8, x: 0.3, y: 0.5 },
            { key: 1002, line: 9, x: 0.3, y: 0.5 },
          ],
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
    return route.fulfill({ status: 404 });
  });
}
const button = (page: Page, name: string) => page.getByRole("button", { name, exact: true });
const stored = (page: Page, key: string) => page.evaluate((k) => localStorage.getItem(k), key);

async function openText(page: Page) {
  await page.goto("/#page-1");
  await button(page, "القراءة والعرض: وضع القراءة").click();
  await page.getByRole("button", { name: "المصحف النصي", exact: true }).click();
  await expect(page.getByText("سورة نموذج")).toBeVisible();
}

test("the text mushaf sizes its text with Ctrl and the wheel, and teaches it once", async ({
  page,
}) => {
  await page.setViewportSize({ width: 768, height: 1024 });
  // The tip waits 700 ms before it comes: a fake clock lets the test run that wait after the reload below.
  await page.clock.install();
  await reader(page);
  await openText(page);
  await expect(page.getByText("تلميح", { exact: true })).toBeVisible();
  const ayah = page.locator(".text-ayah").first();
  const size = () => ayah.evaluate((element) => getComputedStyle(element).fontSize);
  const before = await size();
  await ayah.hover();
  await page.keyboard.down("Control");
  await page.mouse.wheel(0, -100);
  await page.keyboard.up("Control");
  await expect.poll(() => stored(page, "reader-textScale")).toBe("1.1");
  // The scale is stored before the text is drawn at it.
  await expect.poll(size).not.toBe(before);
  // The first resize sends the tip away for good.
  await expect(page.getByText("تلميح", { exact: true })).toHaveCount(0);
  expect(await stored(page, "reader-tip-text")).toBe("1");
  // + and − step it while the text has the focus.
  await ayah.getByRole("button").first().focus();
  await page.keyboard.press("-");
  await expect.poll(() => stored(page, "reader-textScale")).toBe("1");
  // A click on the ayah's number opens its sheet.
  await button(page, "خيارات الآية ١ من سورة نموذج").click();
  await expect(page.getByRole("dialog")).toBeVisible();
  await page.keyboard.press("Escape");
  await page.reload();
  await expect(page.getByText("سورة نموذج")).toBeVisible();
  // Past the moment a tip not yet learned would come (tip.tsx), with every timer due by then fired.
  await page.clock.runFor(1000);
  await expect(page.getByText("تلميح", { exact: true })).toHaveCount(0);
});

test("a wide window shows the page beside the text, and the page points at its ayah", async ({
  page,
}) => {
  await page.setViewportSize({ width: 1280, height: 800 });
  await reader(page);
  await openText(page);
  await button(page, "إغلاق التلميح").click();
  await expect(page.getByText("تلميح", { exact: true })).toHaveCount(0);
  await page.locator(".page-pane [data-word='1002001']").click();
  await expect(page.locator(".text-ayah[aria-current]")).toHaveText(/آية ثانية/);
  // A word points at its ayah here instead of opening its study.
  await expect(page.getByRole("dialog")).toHaveCount(0);
  await page.locator(".page-pane [data-ayah='1001']").click();
  await expect(page.locator(".text-ayah[aria-current]")).toHaveText(/نص تجريبي/);
  await expect(page.getByRole("dialog")).toBeVisible();
});

test("the tafsir picker leaves the Quran text alone to the text mushaf", async ({ page }) => {
  await reader(page);
  await page.goto("/#page-1");
  await button(page, "القراءة والعرض: وضع القراءة").click();
  await page.getByRole("button", { name: "وضع التفسير", exact: true }).click();
  await expect(page.getByText("تفسير تجريبي")).toBeVisible();
  await button(page, "اختيار التفاسير").click();
  await expect(page.getByRole("checkbox", { name: "كتاب" })).toBeChecked();
  await expect(page.getByRole("checkbox", { name: "نص القرآن" })).toHaveCount(0);
});

test("the tafsir manager finds a book by its author and shows one category alone", async ({
  page,
}) => {
  await reader(page);
  await page.goto("/#page-1");
  await button(page, "القراءة والعرض: وضع القراءة").click();
  await page.getByRole("button", { name: "وضع التفسير", exact: true }).click();
  await button(page, "اختيار التفاسير").click();
  await button(page, "تحميل المزيد من التفاسير").click();
  const dialog = page.getByRole("dialog", { name: "التفاسير الإضافية" });
  const downloads = dialog.getByRole("button", { name: /^تحميل / });
  // The author's name with another spelling of its last letter, and a book whose title does not hold it.
  const search = dialog.getByRole("textbox", { name: "ابحث عن تفسير أو مؤلف" });
  await search.fill("ابن الجوزى");
  await expect(downloads.first()).toHaveAccessibleName("تحميل زاد المسير في علم التفسير");
  await search.fill("كتاب لا وجود له");
  await expect(dialog.getByText("لا تفسير يطابق بحثك")).toBeVisible();
  await button(page, "مسح البحث").click();
  await dialog.getByRole("button", { name: "أمهات التفاسير", exact: true }).click();
  await expect(downloads).toHaveCount(1);
  await expect(downloads).toHaveAccessibleName("تحميل تفسير القُرْطبي");
});

// Needs the reader to ask `takeQuranOnly()` (study/choices.ts) for the mode it opens in.
test("a tafsir mode left on the Quran text alone opens as the text mushaf", async ({ page }) => {
  await reader(page);
  await page.addInitScript(() => {
    if (sessionStorage.getItem("seeded")) return;
    sessionStorage.setItem("seeded", "1");
    localStorage.setItem("reader-mode", "tafsir");
    localStorage.setItem("aywabayan.tafsir", JSON.stringify({ books: [1], only: true }));
  });
  await page.goto("/#page-1");
  await expect(page.getByText("سورة نموذج")).toBeVisible();
  await expect(button(page, "القراءة والعرض: المصحف النصي")).toBeVisible();
  expect(await stored(page, "reader-mode")).toBe("text");
  // The books chosen behind it stay chosen.
  await button(page, "القراءة والعرض: المصحف النصي").click();
  await page.getByRole("button", { name: "وضع التفسير", exact: true }).click();
  await expect(page.getByText("تفسير تجريبي")).toBeVisible();
});
