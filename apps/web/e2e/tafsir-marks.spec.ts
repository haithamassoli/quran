import { expect, type Locator, type Page, test } from "@playwright/test";
import { mushaf, texts } from "./reader";

const reader = (page: Page) => mushaf(page, texts);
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
  // A phone, where the sheets are modal.
  await page.setViewportSize({ width: 390, height: 844 });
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

/** A swipe that reaches the handler over [target], as a finger moving [by] pixels to the right. */
async function swipe(target: Locator, by = 200) {
  await target.evaluate((element, by) => {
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
      new TouchEvent("touchend", { ...init, touches: [], changedTouches: [touch(100 + by)] }),
    );
  }, by);
}

test.describe("on a touch screen", () => {
  test.use({ hasTouch: true });

  test("a swipe in a tafsir's note editor keeps the page and the draft", async ({ page }) => {
    await reader(page);
    await page.goto("/surah/1");
    await button(page, "الوضع: المصحف").click();
    await page.getByRole("menuitem", { name: "وضع التفسير" }).click();
    await expect(page.getByText("تفسير تجريبي")).toBeVisible();
    await button(page, "خيارات كتاب").click();
    await page.getByRole("dialog").last().getByRole("button", { name: "إضافة ملاحظة" }).click();
    const draft = page.getByRole("dialog", { name: "إضافة ملاحظة" }).getByRole("textbox");
    await draft.fill("مسودة");
    // The editor is a portal of the tafsir card: React would hand its touches to the reader's swipe.
    await swipe(draft);
    await expect(draft).toHaveValue("مسودة");
    await expect(page).not.toHaveURL(/\/page\/2(\?|$)/);

    // The same swipe on the page turns it, so the one above did reach the reader.
    await page.keyboard.press("Escape");
    await expect(page.getByRole("dialog")).toHaveCount(1);
    await page.keyboard.press("Escape");
    await expect(page.getByRole("dialog")).toHaveCount(0);
    await swipe(page.getByText("تفسير تجريبي"));
    await expect(page).toHaveURL(/\/page\/2(\?|$)/);
  });

  test("a swipe over the tafsir of an ayah goes to the next book and back", async ({ page }) => {
    await reader(page);
    await page.goto("/surah/1");
    await page.locator("[data-page='1'] [data-ayah]").click();
    await page.getByRole("button", { name: /^تفسير الآية/ }).click();
    const study = page.getByRole("dialog", { name: /^تفسير/ });
    const books = study.getByRole("group", { name: "التفسير", exact: true }).getByRole("button");
    const chosen = (index: number) =>
      expect(books.nth(index)).toHaveAttribute("aria-pressed", "true");
    // What the text is in, not the text: it is drawn again once it is cut into passages.
    const text = study.locator(":has(> .annotated)");
    await chosen(0);
    for (const [by, book] of [
      [200, 1],
      [200, 2],
      [-200, 1],
      [-200, 0],
      // There is none before the first.
      [-200, 0],
      [200, 1],
    ] as const) {
      await swipe(text, by);
      await chosen(book);
    }

    // The text is drawn again under the finger, as when it is cut into passages: the touch still ends on the old one.
    // Not before the real cut, which could take the element away before the touch begins.
    await expect(study.locator("[data-segment]").first()).toBeVisible();
    await study.locator(".annotated").evaluate((old) => {
      const send = (type: string, x: number) => {
        const touches = [new Touch({ identifier: 1, target: old, clientX: x, clientY: 400 })];
        const init = { bubbles: true, cancelable: true, changedTouches: touches };
        old.dispatchEvent(
          new TouchEvent(type, { ...init, touches: type === "touchend" ? [] : touches }),
        );
      };
      const drawn = old.cloneNode(true) as Element;
      send("touchstart", 100);
      old.replaceWith(drawn);
      send("touchend", 300);
      // React still holds the old one.
      drawn.replaceWith(old);
    });
    await chosen(2);

    // A passage selected in one book is not the next one's: the toolbar would act on a text out of sight.
    await study.locator("[data-segment]").first().click();
    const toolbar = page.getByRole("toolbar", { name: "أدوات الجملة" });
    await expect(toolbar).toBeVisible();
    await swipe(text, -200);
    await chosen(1);
    await expect(toolbar).toHaveCount(0);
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
  await expect(page).toHaveURL(/\/surah\/1\/1(\?|$)/);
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
  // A phone, where the sheet is modal and says it by itself.
  await page.setViewportSize({ width: 390, height: 844 });
  await page.goto("/surah/1");
  await page.locator("[data-page='1'] [data-ayah]").click();
  await page.getByRole("button", { name: /^تفسير الآية/ }).click();
  // By its name: the sheet of the ayah, which stays until this one is here, has the same text and a star of its own.
  const study = page.getByRole("dialog", { name: /^تفسير/ });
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
