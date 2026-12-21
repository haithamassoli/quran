import { expect, type Locator, type Page, test } from "@playwright/test";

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
  await page.getByRole("button", { name: /^تفسير الآية/ }).click();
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
  await page.getByRole("button", { name: /^تفسير الآية/ }).click();
  const study = page.getByRole("dialog").last();
  await study.getByRole("button", { name: "نسخ النص" }).click();
  await expect(page.locator("[popover]")).toHaveText("نُسخ النص");
  await expect(page.locator("[popover]")).toBeVisible();
  // The study sheet stays open and modal, hiding the popover from assistive tech: the sheet's own status says it.
  await expect(study.getByRole("status")).toHaveText("نُسخ النص");
  expect(await page.evaluate(() => navigator.clipboard.readText())).toBe(
    "﴿نص تجريبي﴾ [نموذج: ١]\n\nكتاب:\n\nتفسير تجريبي",
  );
});

/** A swipe that reaches the reader's handler, as a finger moving 200px to the right. */
async function swipe(target: Locator) {
  await target.evaluate((element) => {
    const touch = (x: number) =>
      new Touch({ identifier: 1, target: element, clientX: x, clientY: 400 });
    const init = { bubbles: true, cancelable: true };
    element.dispatchEvent(
      new TouchEvent("touchstart", {
        ...init,
        touches: [touch(100)],
        changedTouches: [touch(100)],
      }),
    );
    element.dispatchEvent(
      new TouchEvent("touchend", { ...init, touches: [], changedTouches: [touch(300)] }),
    );
  });
}

test.describe("on a touch screen", () => {
  test.use({ hasTouch: true });

  test("a swipe in a tafsir's note editor keeps the page and the draft", async ({ page }) => {
    await reader(page);
    await page.goto("/surah/1");
    await button(page, "القراءة والعرض: وضع القراءة").click();
    await page.getByRole("button", { name: "وضع التفسير", exact: true }).click();
    await expect(page.getByText("تفسير تجريبي")).toBeVisible();
    await button(page, "خيارات كتاب").click();
    await page.getByRole("dialog").last().getByRole("button", { name: "إضافة ملاحظة" }).click();
    const draft = page.getByRole("dialog", { name: "إضافة ملاحظة" }).getByRole("textbox");
    await draft.fill("مسودة");
    // The editor is a portal of the tafsir card: React would hand its touches to the reader's swipe.
    await swipe(draft);
    await expect(draft).toHaveValue("مسودة");
    await expect(page).not.toHaveURL(/#page-2$/);

    // The same swipe on the page turns it, so the one above did reach the reader.
    await page.keyboard.press("Escape");
    await expect(page.getByRole("dialog")).toHaveCount(1);
    await page.keyboard.press("Escape");
    await expect(page.getByRole("dialog")).toHaveCount(0);
    await swipe(page.getByText("تفسير تجريبي"));
    await expect(page).toHaveURL(/#page-2$/);
  });
});

test("retrying a tafsir mark whose page failed to load opens that tafsir", async ({ page }) => {
  await page.addInitScript(() =>
    localStorage.setItem(
      "aywabayan.saved",
      JSON.stringify([{ key: 1001, page: 50, at: 1, book: 0 }]),
    ),
  );
  await reader(page);
  await page.route("**/api/mushaf/page/50", (route) => route.abort(), { times: 1 });
  await page.goto("/surah/1");
  await button(page, "الفهرس").click();
  await button(page, "المفضلة").click();
  await page.getByRole("button", { name: /إعراب الآية/ }).click();
  await button(page, "إعادة المحاولة").click();
  await expect(page).toHaveURL(/#ayah-1001$/);
  await expect(
    page.getByRole("dialog").last().getByRole("button", { name: "إعراب الآية", exact: true }),
  ).toHaveAttribute("aria-pressed", "true");
});

test("a tafsir's star that cannot be saved says so", async ({ page }) => {
  await page.addInitScript(() => {
    const setItem = Storage.prototype.setItem;
    Storage.prototype.setItem = function (this: Storage, key: string, value: string) {
      if (key === "aywabayan.saved") throw new DOMException("full", "QuotaExceededError");
      setItem.call(this, key, value);
    };
  });
  await reader(page);
  await page.goto("/surah/1");
  await page.locator("[data-page='1'] [data-ayah]").click();
  await page.getByRole("button", { name: /^تفسير الآية/ }).click();
  const study = page.getByRole("dialog").last();
  // Once the tafsir is shown, as a reader would: while it loads, its «جارٍ التحميل» is a second status in the sheet,
  // and under load the notice could be gone (it shows for 2.6 s) by the time that one went.
  await expect(study.getByText("تفسير تجريبي")).toBeVisible();
  const star = study.getByRole("button", { name: "إضافة إلى المفضلة", exact: true });
  await star.click();
  await expect(study.getByRole("status")).toHaveText(
    "تعذّر حفظ التغييرات على هذا الجهاز. تحقّق من مساحة التخزين وأذونات المتصفح.",
  );
  await expect(star).toHaveAttribute("aria-pressed", "false");
});
