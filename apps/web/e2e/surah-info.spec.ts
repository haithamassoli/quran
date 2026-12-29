import { expect, type Page, test } from "@playwright/test";
import { catalog, lines, mushaf, pageOf } from "./reader";

// The card of a surah and every way to it, on synthetic pages: CI has no data pack.
async function reader(page: Page, stored: Record<string, string> = {}, answers = {}) {
  await page.addInitScript((extra) => {
    const values = {
      "reader-tour": "1",
      "reader-tip-text": "1",
      "reader-tip-study": "1",
      ...extra,
    };
    for (const [key, value] of Object.entries(values)) localStorage.setItem(key, value);
  }, stored);
  await mushaf(page, {
    catalog: () => catalog(7),
    page: (id) => pageOf(id, { lines: lines(8), headers: [{ surah: 1, line: 1, y: 0.5 }] }),
    texts: (of) => of === "surahs" && [{ order: 5, goal: "مقصد تجريبي" }],
    tafsir: () => ({ 1001: "تفسير تجريبي" }),
    study: (segment) =>
      segment === "surah" ? { surah: { names: "أسماء تجريبية" } } : { word: { meaning: "معنى" } },
    ...answers,
  });
}
const button = (page: Page, name: string) => page.getByRole("button", { name, exact: true });
const card = (page: Page) => page.getByRole("dialog", { name: "بطاقة سورة نموذج" });
const banner = (page: Page) => page.locator("[data-page='1'] .chapter-press");

test("the surah's name opens its card on the page, whose ways lead to its study and its recitation", async ({
  page,
}) => {
  await reader(page);
  await page.route("https://everyayah.com/**", (route) => route.abort());
  await page.goto("/page/1");
  await banner(page).click();
  await expect(card(page).getByText("مكية")).toBeVisible();
  await expect(card(page).getByText("٧", { exact: true })).toBeVisible();
  await expect(card(page).getByText("مقصد تجريبي")).toBeVisible();
  await page.keyboard.press("Escape");
  await expect(card(page)).toHaveCount(0);

  // The name at the top of the page, from the keyboard, which gets its place back afterwards.
  const name = page.locator("[data-page='1'] .surah-name");
  await name.focus();
  await page.keyboard.press("Enter");
  await button(page, "إغلاق").click();
  await expect(card(page)).toHaveCount(0);
  await expect(name).toBeFocused();

  await page.keyboard.press("Enter");
  await card(page).getByRole("button", { name: "علوم السورة" }).click();
  await expect(button(page, "علوم السورة")).toHaveAttribute("aria-pressed", "true");
  await expect(page.getByText("أسماء تجريبية")).toBeVisible();
  await page.keyboard.press("Escape");

  await banner(page).click();
  await card(page).getByRole("button", { name: "استمع إلى السورة" }).click();
  await expect(card(page)).toHaveCount(0);
  await expect(button(page, "إنهاء التلاوة")).toBeVisible();
});

test("the lines around the surah's name keep their words, on a narrow page too", async ({
  page,
}) => {
  // Page 577: the banner on line 6 and words on the line above it, as the pack places them.
  const word = { surah: 74, ayah: 56, text: "كلمة" };
  await reader(
    page,
    {},
    {
      page: (id: string) =>
        pageOf(id, {
          ayahs: [{ surah: 74, ayah: 56, key: 74056, page: 577, text: "نص", section: 1 }],
          lines: lines(5),
          words: [
            { ...word, key: 74056009, word: 9, line: 5, left: 0.326851, right: 0.443518 },
            { ...word, key: 74056010, word: 10, line: 5, left: 0.226852, right: 0.318519 },
          ],
          markers: [{ key: 74056, line: 5, x: 0.048959, y: 0.484823 }],
          headers: [{ surah: 1, line: 6, y: 0.465517 }],
        }),
    },
  );
  await page.setViewportSize({ width: 320, height: 640 });
  await page.goto("/page/577");
  /** What a finger on the lowest pixels of [selector] meets. */
  const under = (selector: string) =>
    page.locator(`[data-page='577'] ${selector}`).evaluate((el) => {
      const box = el.getBoundingClientRect();
      const met = document.elementFromPoint(box.x + box.width / 2, box.bottom - 1);
      return met === el || el.contains(met);
    });
  expect(await under("[data-word='74056009']")).toBe(true);
  expect(await under("[data-reach='74056']")).toBe(true);
  // The banner's own middle is still its own.
  await page.locator("[data-page='577'] .chapter-press").click();
  await expect(card(page)).toBeVisible();
});

test("each of the names at the top of a narrow page takes the presses on it", async ({ page }) => {
  // Page 604, whose three names stand closer than a finger is wide.
  const names = ["الإخلاص", "الفلق", "الناس"];
  const surahs = names.map((name, i) => ({ ...catalog(5).surahs[0], surah: 112 + i, name }));
  await reader(
    page,
    {},
    {
      catalog: () => ({
        ...catalog(5),
        surahs: Array.from(
          { length: 114 },
          (_, i) => surahs[i - 111] ?? { ...surahs[0], surah: i + 1, name: "سورة" },
        ),
      }),
      page: (id: string) => pageOf(id, { surahs: [112, 113, 114] }),
    },
  );
  await page.setViewportSize({ width: 256, height: 560 });
  await page.goto("/page/604");
  const top = page.locator("[data-page='604'] .surah-name");
  await expect(top).toHaveText(names);
  const met = await top.evaluateAll((all) =>
    all.map((name) => {
      const { left, right, top, height } = name.getBoundingClientRect();
      return [left + 1, right - 1].map(
        (x) => document.elementFromPoint(x, top + height / 2)?.textContent,
      );
    }),
  );
  expect(met).toEqual(names.map((name) => [name, name]));
});

test("without what the server says of the surah the card keeps what is here", async ({ page }) => {
  await reader(page, {}, { texts: () => undefined });
  await page.goto("/page/1");
  await banner(page).click();
  await expect(card(page).getByText("الآيات")).toBeVisible();
  await expect(card(page).getByText("ترتيب النزول")).toHaveCount(0);
  await expect(card(page).getByText("مقصد السورة")).toHaveCount(0);
  await expect(card(page).getByRole("alert")).toHaveCount(0);
});

for (const mode of ["text", "tafsir"])
  test(`the title above the first ayah opens the card, ${mode}`, async ({ page }) => {
    await page.setViewportSize({ width: 390, height: 844 });
    await reader(page, { "reader-mode": mode });
    await page.goto("/page/1");
    await page.getByRole("heading", { name: "سورة نموذج" }).first().getByRole("button").click();
    await expect(card(page).getByText("مقصد تجريبي")).toBeVisible();
  });

test("the index opens the card of any surah and stays under it", async ({ page }) => {
  await reader(page);
  await page.goto("/page/1");
  await button(page, "الفهرس").click();
  const index = page.getByRole("dialog", { name: "الفهرس" });
  const info = index.getByRole("button", { name: "بطاقة سورة نموذج" });
  await info.click();
  await expect(card(page)).toBeVisible();
  await page.keyboard.press("Escape");
  await expect(card(page)).toHaveCount(0);
  await expect(index).toBeVisible();
  await expect(info).toBeFocused();
});

test("memorizing leaves the name to the page, and the card offers no recitation", async ({
  page,
}) => {
  await reader(page);
  await page.goto("/page/1?mode=practice");
  await expect(page.locator(".practice-stage [data-word]").first()).toBeAttached();
  await expect(page.locator(".chapter-press, .surah-name")).toHaveCount(0);
  await button(page, "الفهرس").click();
  await button(page, "بطاقة سورة نموذج").click();
  await expect(card(page).getByRole("button", { name: "علوم السورة" })).toBeVisible();
  await expect(card(page).getByRole("button", { name: "استمع إلى السورة" })).toHaveCount(0);
});

test.describe("on a touch screen", () => {
  test.use({ hasTouch: true, isMobile: true, viewport: { width: 390, height: 844 } });

  test("a tap and a long press open the card, and a tap on a page that scrolls by itself is for the bars", async ({
    page,
  }) => {
    await reader(page);
    await page.goto("/page/1");
    const bar = page.locator(".reader-top");
    await expect(bar).toHaveJSProperty("inert", true);
    await banner(page).tap();
    await expect(card(page)).toBeVisible();
    await button(page, "إغلاق").tap();
    await expect(card(page)).toHaveCount(0);

    const box = await banner(page).boundingBox();
    if (!box) throw new Error("The banner is not drawn");
    const touch = await page.context().newCDPSession(page);
    await touch.send("Input.dispatchTouchEvent", {
      type: "touchStart",
      touchPoints: [{ x: box.x + box.width / 2, y: box.y + box.height / 2 }],
    });
    await expect(card(page)).toBeVisible();
    await touch.send("Input.dispatchTouchEvent", { type: "touchEnd", touchPoints: [] });
    // The lifted finger is no tap on what lies around the card, nor is the click Chrome may send after it. The next is.
    await expect(card(page)).toHaveCount(1);
    await expect(card(page)).toHaveAttribute("closedby", "closerequest");
    await page.touchscreen.tap(box.x + box.width / 2, box.y + box.height / 2);
    await expect(card(page)).toHaveCount(0);

    await page.locator("[data-page='1'] [data-word]").first().tap();
    await expect(bar).toHaveJSProperty("inert", false);
    await button(page, "الأدوات").tap();
    await button(page, "التمرير التلقائي").tap();
    await expect(bar).toHaveJSProperty("inert", true);
    await banner(page).tap();
    await expect(bar).toHaveJSProperty("inert", false);
    await expect(card(page)).toHaveCount(0);
  });
});
