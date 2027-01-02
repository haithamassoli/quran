import { expect, type Locator, type Page, type Route, test } from "@playwright/test";
import { pageFont, pageFontIndex } from "./page-font";
import {
  catalog,
  coming,
  hold,
  leaveSession,
  lines,
  mushaf,
  pageOf,
  reader,
  savesData,
  similar,
  texts,
} from "./reader";
import { silence, silentClip } from "./silent-clip";
import { holdChunks, watchRecitation } from "./watch-recitation";

const button = (page: Page, name: string) => page.getByRole("button", { name, exact: true });
// «الأدوات», named «إغلاق» while it is open.
const toolsButton = (page: Page) => page.locator(".tools-btn");
// The page the slider is on. The rails' slider holds it negated, page 1 at its top (page-slider.tsx): its text says it.
const sliderAt = (page: Page, n: string) =>
  expect(page.getByRole("slider")).toHaveAttribute("aria-valuetext", `الصفحة ${n}`);
// The pages scroll in one column unless the reader chose the turning ones.
const turning = (page: Page) =>
  page.addInitScript(() => localStorage.setItem("reader-vertical", "0"));

test("the tour runs once, page search and arrows persist across visits", async ({ page }) => {
  await page.setViewportSize({ width: 768, height: 1024 });
  await reader(page);
  await page.goto("/");
  // «تخطَّ» skips the pictures, not the display setup: the tour closes on its last button.
  await button(page, "تخطَّ").click();
  await button(page, "افتح المصحف").click();
  await expect(button(page, "الصفحة السابقة")).toBeDisabled();
  await button(page, "البحث").click();
  await page.getByRole("textbox").fill("٦٠٤");
  await page.getByRole("textbox").press("Enter");
  await expect(button(page, "الصفحة التالية")).toBeDisabled();
  await expect(page).toHaveURL(/\/page\/604(\?|$)/);
  await page.keyboard.press("ArrowRight");
  await expect(page.locator("[data-page='603']")).toBeVisible();
  await expect.poll(() => page.evaluate(() => localStorage.getItem("reader-page"))).toBe("603");
  // The tour comes in its own chunk, after the page: no dialog at first proves nothing, the stored skip does.
  expect(await page.evaluate(() => localStorage.getItem("reader-tour"))).toBe("1");
  await page.goto("/");
  await expect(page.locator("[data-page='603']")).toBeVisible();
  await expect(page.getByRole("dialog")).toHaveCount(0);
});

test.describe("the news", () => {
  test.use({ storageState: { cookies: [], origins: [] } });

  test("shows once to a reader from before it, and leads to what it tells of", async ({ page }) => {
    await reader(page);
    await page.addInitScript(() => localStorage.setItem("reader-tour", "1"));
    await page.goto("/");
    await page
      .getByRole("dialog", { name: "ما الجديد" })
      .getByRole("button", { name: "وردي" })
      .click();
    await expect(page.getByRole("dialog", { name: "وردي" })).toBeVisible();
    await page.goto("/");
    // Its chunk is loaded by now, so it would cover this button.
    await button(page, "البحث").click();
    await expect(page.getByRole("dialog", { name: "ما الجديد" })).toHaveCount(0);
    expect(await page.evaluate(() => localStorage.getItem("reader-news"))).toBe("1");
  });

  test("a new reader has met it in the tour", async ({ page }) => {
    await page.setViewportSize({ width: 390, height: 844 });
    await reader(page);
    await page.goto("/");
    await button(page, "تخطَّ").click();
    // The strip of themes once made the page of a phone as wide as itself, with this button out of sight.
    await expect(button(page, "افتح المصحف")).toBeInViewport({ ratio: 1 });
    await button(page, "افتح المصحف").click();
    expect(await page.evaluate(() => localStorage.getItem("reader-news"))).toBe("1");
  });
});

test("reading, study, notes, favorites, tafsir and memorization use the same page", async ({
  page,
}) => {
  await reader(page);
  await page.goto("/surah/1");
  await page.locator("[data-page='1'] [data-word]").click();
  await expect(page.getByText("معنى تجريبي")).toBeVisible();
  await page.keyboard.press("Escape");
  await page.locator("[data-page='1'] [data-ayah]").click();
  await button(page, "إضافة إلى المفضلة").click();
  await button(page, "إضافة ملاحظة").click();
  await expect(button(page, "حفظ")).toBeDisabled();
  await page.locator("textarea").fill("ملاحظة للاختبار");
  await button(page, "حفظ").click();
  await expect(button(page, "تعديل الملاحظة")).toBeVisible();
  await page.keyboard.press("Escape");
  await button(page, "الفهرس").click();
  await button(page, "الملاحظات").click();
  await expect(page.getByText("ملاحظة للاختبار")).toBeVisible();
  await page.keyboard.press("Escape");
  await button(page, "الوضع: المصحف").click();
  await page.getByRole("menuitem", { name: "وضع التفسير" }).click();
  await expect(page.getByText("تفسير تجريبي")).toBeVisible();
  await button(page, "الوضع: وضع التفسير").click();
  await page.getByRole("menuitem", { name: "وضع الحفظ" }).click();
  await expect(page.locator(".ink")).toHaveCount(0);
  await button(page, "إظهار الآية التالية").click();
  await expect(page.locator(".ink")).toHaveCount(1);
  // Out of the session, the view it covered is back.
  await page.keyboard.press("Escape");
  await expect(button(page, "الوضع: وضع التفسير")).toBeVisible();
});

test("the continuous reader positions the current page inside the viewport", async ({ page }) => {
  await reader(page);
  await page.goto("/#page-50");
  // The vertical pages are the default, and Settings says so.
  await button(page, "الإعدادات").click();
  await button(page, "القراءة والصفحات").click();
  await expect(page.getByRole("radio", { name: "عمودية" })).toBeChecked();
  await button(page, "إغلاق").click();
  await expect(page.locator("[data-page='50']")).toBeInViewport({ ratio: 0.9 });
  await page.locator('[data-page="51"]').scrollIntoViewIfNeeded();
  await sliderAt(page, "٥١");
  // The pages around the one on screen, and no more (the measuring probe is outside the scroller).
  await expect(page.locator("[data-continuous] .mushaf")).toHaveCount(3);
  // Near the end, a window that makes the pages taller keeps the page read, not the old scroll position.
  await page.goto("/surah/1#page-600");
  await expect(page.locator("[data-page='600']")).toBeInViewport({ ratio: 0.9 });
  await page.setViewportSize({ width: 820, height: 1180 });
  await expect(page.locator("[data-page='600']")).toBeInViewport({ ratio: 0.9 });
  await sliderAt(page, "٦٠٠");
});

/**
 * Whether [element] is still as React built it now. React keeps on an element the props it was last built with: built
 * again it has others, which nothing on the page shows.
 */
async function asBuilt(element: Locator) {
  const props = await element.evaluateHandle((node) => {
    const kept = Object.entries(node).find(([name]) => name.startsWith("__reactProps$"));
    if (!kept) throw new Error("React keeps the props of an element elsewhere now");
    return kept[1];
  });
  return () => element.evaluate((node, props) => Object.values(node).includes(props), props);
}

for (const [view, vertical] of [
  ["scrolled", "1"],
  ["turned", "0"],
] as const) {
  test(`a page ${view} to is built once: its turn, the saved place, the bars and a sheet leave it alone`, async ({
    page,
  }) => {
    await page.addInitScript((value) => localStorage.setItem("reader-vertical", value), vertical);
    await page.setViewportSize({ width: 390, height: 844 });
    await reader(page);
    await page.goto("/surah/1");
    // Built beside the first page, before the reader comes to it.
    const untouched = await asBuilt(page.locator("[data-page='2'] [data-word]"));

    await page.keyboard.press("ArrowLeft");
    await expect(page).toHaveURL(/\/page\/2(\?|$)/);
    await expect
      .poll(() => page.evaluate(() => localStorage.getItem("aywabayan.history")))
      .toContain('"page":2');
    expect(await untouched()).toBe(true);

    const bars = page.locator(".reader-top");
    for (const hidden of [true, false]) {
      await page.mouse.click(195, 250);
      await expect(bars).toHaveJSProperty("inert", hidden);
    }
    await button(page, "الفهرس").click();
    await expect(page.getByRole("dialog")).toBeVisible();
    await page.keyboard.press("Escape");
    await expect(page.getByRole("dialog")).toHaveCount(0);
    expect(await untouched()).toBe(true);
  });
}

test("a phone on its side scrolls down a wide page, opens a link at its ayah and turns onto the same page", async ({
  page,
}) => {
  await reader(page);
  await page.route("**/api/mushaf/search?*", (route) =>
    route.fulfill({
      json: {
        ayahs: [{ key: 1001, surah: 1, ayah: 1, page: 50, text: "نص تجريبي", section: 1 }],
        topics: [],
      },
    }),
  );
  await page.setViewportSize({ width: 844, height: 390 });
  await page.goto("/#ayah-1001");
  const sheet = page.locator("[data-page='50']");
  const word = sheet.locator("[data-word]");
  // The ayah is on the eighth line, below the window at the top of a page this wide.
  await expect(word).toBeInViewport({ ratio: 1 });
  const box = await sheet.boundingBox();
  expect(box?.width).toBeGreaterThan(500);
  expect(box?.height).toBeGreaterThan(390 * 2);
  // Upright and back: the whole page, then its ayah again.
  await page.setViewportSize({ width: 390, height: 844 });
  await expect(sheet).toBeInViewport({ ratio: 1 });
  await page.setViewportSize({ width: 844, height: 390 });
  await expect(word).toBeInViewport({ ratio: 1 });
  await expect(page).toHaveURL(/\/surah\/1\/1(\?|$)/);
  // The next page from its top.
  await page.keyboard.press("ArrowLeft");
  await expect(page.locator("[data-page='51'] header")).toBeInViewport({ ratio: 1 });
  await expect(page).toHaveURL(/\/page\/51(\?|$)/);
});

test("the page slider lets go of a drag that comes back, and of one Escape took back", async ({
  page,
}) => {
  await reader(page);
  await page.goto("/#page-50");
  const thumb = page.getByRole("slider");
  const card = page.locator(".page-card");
  const box = await thumb.boundingBox();
  if (!box) throw new Error("The slider must be visible");
  const x = box.x + box.width / 2;
  const y = box.y + box.height / 2;
  // Down the rail and back to the same page: the slider commits nothing, and the card still goes.
  await page.mouse.move(x, y);
  await page.mouse.down();
  await page.mouse.move(x, y + 60, { steps: 4 });
  await expect(card).toBeVisible();
  await page.mouse.move(x, y, { steps: 4 });
  await page.mouse.up();
  await expect(card).toHaveCount(0);
  await sliderAt(page, "٥٠");
  // Escape during a drag puts the slider back, and the card with it.
  await page.mouse.down();
  await page.mouse.move(x, y + 60, { steps: 4 });
  await expect(card).toBeVisible();
  await page.keyboard.press("Escape");
  await page.mouse.up();
  await expect(card).toHaveCount(0);
  await sliderAt(page, "٥٠");
  await expect(page.locator("[data-page='50']")).toBeInViewport({ ratio: 0.9 });
});

test("a phone's toolbar opens the navigator and the tools above it, and Escape gives the focus back", async ({
  page,
}) => {
  await reader(page);
  await page.setViewportSize({ width: 390, height: 844 });
  await page.goto("/#page-50");
  // Named by the page and surah it shows; its action is its description.
  const chip = page.getByRole("button", { name: /^الصفحة .+، نموذج$/ });
  const navigator = page.getByRole("group", { name: "الانتقال إلى سورة أو صفحة" });
  await expect(button(page, "الصفحة ٥٠، نموذج")).toHaveAccessibleDescription(
    "الانتقال إلى سورة أو صفحة",
  );
  await chip.click();
  await expect(chip).toHaveAttribute("aria-expanded", "true");
  // Mid-surah, back is the start of the surah; the one surah has nothing after it.
  await button(page, "السورة السابقة: نموذج").click();
  await expect(page).toHaveURL(/\/page\/1(\?|$)/);
  await expect(navigator.getByRole("button", { name: "السورة التالية" })).toBeDisabled();
  // The step just pressed has nothing before it now, and its focus went to nothing, which closes nothing; where the
  // focus goes next, outside the toolbar, does.
  await expect(navigator.getByRole("button", { name: "السورة السابقة" })).toBeDisabled();
  await expect(navigator).toBeVisible();
  await button(page, "المصحف").focus();
  await expect(navigator).toHaveCount(0);
  await chip.click();
  // Escape closes the navigator without reaching the reader's own Escape, and the chip has the focus again.
  await page.keyboard.press("Escape");
  await expect(navigator).toHaveCount(0);
  await expect(chip).toBeFocused();
  await expect(chip).toHaveAttribute("aria-expanded", "false");

  const tools = toolsButton(page);
  await tools.click();
  await expect(tools).toHaveAttribute("aria-expanded", "true");
  await page.keyboard.press("Tab");
  await expect(page.getByRole("button", { name: /^حفظي/ })).toBeFocused();
  await page.keyboard.press("Escape");
  await expect(page.getByRole("button", { name: /^حفظي/ })).toHaveCount(0);
  await expect(tools).toBeFocused();
  // Tab out of the toolbar, past its tools and «استماع», closes the menu: the scrim keeps only the pointer away.
  await tools.click();
  for (let i = 0; i < 7; i++) await page.keyboard.press("Tab");
  await expect(button(page, "التمرير التلقائي")).toHaveCount(0);
  // A tool runs and closes the menu.
  await tools.click();
  await button(page, "العرض").click();
  await expect(page.getByRole("dialog")).toBeVisible();
  await expect(tools).toHaveAttribute("aria-expanded", "false");
});

test("a phone on its side keeps the tools of its rail behind one button, a taller window shows each", async ({
  page,
}) => {
  await reader(page);
  await page.setViewportSize({ width: 844, height: 390 });
  await page.goto("/#page-1");
  const tools = toolsButton(page);
  await expect(button(page, "العرض")).toHaveCount(0);
  await tools.click();
  await expect(button(page, "التمرير التلقائي")).toBeInViewport({ ratio: 1 });
  await page.keyboard.press("Escape");
  await expect(button(page, "العرض")).toHaveCount(0);
  await expect(tools).toBeFocused();
  // The whole menu of the modes is in sight beside the rail, without scrolling.
  await button(page, "الوضع: المصحف").click();
  await expect(page.getByRole("menuitem").first()).toBeInViewport({ ratio: 1 });
  await expect(page.getByRole("menuitem").last()).toBeInViewport({ ratio: 1 });
  await page.keyboard.press("Escape");
  // The window grows under the open menu, which gives way to the buttons themselves.
  await tools.click();
  await page.setViewportSize({ width: 1024, height: 768 });
  await expect(tools).toHaveCount(0);
  await expect(button(page, "العرض")).toHaveCount(1);
});

test("a phone on its side opens enlarged, and its size changes without a turn of the page", async ({
  page,
}) => {
  await reader(page);
  await page.setViewportSize({ width: 844, height: 390 });
  await page.goto("/#page-50");
  const sheet = page.locator("[data-page='50']");
  await expect(sheet).toBeInViewport();
  const wide = await sheet.boundingBox();
  await button(page, "حجم الصفحة: صفحة مكبّرة").click();
  await page.getByRole("menuitem", { name: "صفحة كاملة" }).click();
  await expect(sheet).toBeInViewport({ ratio: 0.9 });
  expect((await sheet.boundingBox())?.width).toBeLessThan(wide?.width ?? 0);
  await sliderAt(page, "٥٠");
  // What measures the sizes is taller than the window, and gives the reader nothing to scroll.
  expect(
    await page.locator(".reader").evaluate((it) => it.scrollHeight - it.clientHeight),
  ).toBeLessThanOrEqual(0);
});

for (const motion of ["turning", "vertical"])
  test(`an ayah chosen in the text is in sight on the enlarged page that comes late (${motion})`, async ({
    page,
  }) => {
    await mushaf(page, {
      page: (id) => {
        const own = pageOf(id);
        // At the foot of the page, out of a low window that shows its beginning.
        const words = own.words.map((word) => ({ ...word, line: 15 }));
        return {
          ...own,
          lines: lines(15),
          words,
          markers: [{ key: 1001, line: 15, x: 0.3, y: 0.5 }],
        };
      },
      ...texts,
    });
    if (motion === "turning") await turning(page);
    await page.setViewportSize({ width: 844, height: 390 });
    await page.goto("/surah/1/1?mode=text");
    // The drawn page has nothing to be drawn with until the reader has been in its mode for a while.
    let arrive = () => {};
    const arrived = new Promise<void>((resolve) => {
      arrive = resolve;
    });
    await page.route("**/api/mushaf/lines/**", async (route) => {
      await arrived;
      await route.fallback();
    });
    await button(page, "الوضع: المصحف النصي").click();
    await page.getByRole("menuitem", { name: "المصحف", exact: true }).click();
    const word = page.locator("[data-page='1'] [data-word='1001001']");
    await expect(page.locator(".page-placeholder").first()).toBeVisible();
    await expect(word).toHaveCount(0);
    // As it is drawn, not when something else happens to draw the reader again.
    const place = page.evaluate(
      () =>
        new Promise<number>((resolve) => {
          const look = () => {
            const word = document.querySelector("[data-page='1'] [data-word='1001001']");
            if (word) requestAnimationFrame(() => resolve(word.getBoundingClientRect().bottom));
            else requestAnimationFrame(look);
          };
          look();
        }),
    );
    arrive();
    expect(await place).toBeLessThanOrEqual(390);
    await expect(word).toBeInViewport({ ratio: 1 });
  });

test("a screen reader steps the rail's page slider off its first and its last page", async ({
  page,
}) => {
  // A screen reader's increment and decrement: the input's value written as the browser writes it, then its event.
  const adjust = (by: number) =>
    page.getByRole("slider").evaluate((input: HTMLInputElement, by) => {
      const value = Object.getOwnPropertyDescriptor(HTMLInputElement.prototype, "value");
      value?.set?.call(input, String(input.valueAsNumber + by));
      input.dispatchEvent(new Event("input", { bubbles: true }));
    }, by);
  await reader(page);
  await page.goto("/#page-1");
  await sliderAt(page, "١");
  // The rail holds the page negated: its increment says the next page.
  await adjust(1);
  await sliderAt(page, "٢");
  await page.goto("/surah/1#page-604");
  await sliderAt(page, "٦٠٤");
  await adjust(-1);
  await sliderAt(page, "٦٠٣");
});

test("sharing the app sends one link, the one that finds the store", async ({ page }) => {
  // Record what the page hands the system share sheet, which a test cannot open.
  await page.addInitScript(() => {
    Object.defineProperty(navigator, "share", {
      value: async (data: ShareData) => {
        (window as unknown as { shared: ShareData }).shared = data;
      },
    });
  });
  await reader(page);
  await page.goto("/#page-1");
  await button(page, "الإعدادات").click();
  await button(page, "المساعدة وعن التطبيق").click();
  await button(page, "شارك التطبيق").click();
  const text = await page.waitForFunction(
    () => (window as unknown as { shared?: ShareData }).shared?.text,
  );
  const shared = await text.jsonValue();
  expect(shared?.match(/https?:\S+/g)).toEqual(["https://quran.assoli.site/app"]);
});

test("retrying a failed search jump keeps the selected ayah", async ({ page }) => {
  await reader(page);
  await page.route("**/api/mushaf/search?*", (route) =>
    route.fulfill({
      json: {
        total: 1,
        ayahs: [{ surah: 1, ayah: 1, key: 1001, page: 50, text: "نتيجة البحث", section: 1 }],
      },
    }),
  );
  await page.route("**/api/mushaf/page/50", (route) => route.abort(), { times: 1 });
  await page.goto("/surah/1");
  await button(page, "البحث").click();
  await page.getByRole("textbox").fill("نتيجة");
  await page.getByText("نتيجة البحث").click();
  await button(page, "إعادة المحاولة").click();
  await expect(page.locator("[data-page='50']")).toBeVisible();
  await expect(page).toHaveURL(/\/surah\/1\/1(\?|$)/);
});

test("a missing line fails the whole page until retry succeeds", async ({ page }) => {
  await reader(page);
  // Missing until the retry: the page's own script (boot.tsx) asks for the line before the reader does.
  const line = "**/api/mushaf/lines/1/8.png";
  await page.route(line, (route) => route.abort());
  await page.goto("/surah/1");
  const retry = button(page, "إعادة المحاولة");
  await expect(retry).toBeVisible();
  await expect(page.locator(".mushaf")).toHaveCount(0);
  await page.unroute(line);
  await retry.click();
  await expect(page.locator("[data-page='1']")).toBeVisible();
});

test("compare and recall a saved pair without revealing the page", async ({ page }) => {
  await reader(page);
  const ayahs = ["نص تجريبي أول", "نص تجريبي ثان", "نص تجريبي أول", "تكملة"].map((text, i) => ({
    key: 1001 + i,
    surah: 1,
    ayah: i + 1,
    text,
  }));
  await page.route("**/api/mushaf/texts/ayahs", (route) => route.fulfill({ json: ayahs }));
  await enterPractice(page);
  await page.locator(".practice-stage [data-ayah]").click({ delay: 650 });
  await expect(page.getByText(/النص متطابق/)).toBeVisible();
  await button(page, "أظهر الإجابة").click();
  await expect(page.getByText("تكملة")).toBeVisible();
  await button(page, "التالي").click();
  await expect(page.locator("mark")).toHaveText(["أول", "ثان"]);
  await button(page, "اختبر نفسك").click();
  await expect(page.getByText(/تجريبي أول/)).toHaveCount(0);
  await button(page, "حفظ للمراجعة").click();
  await page.locator("textarea").fill("تذكير");
  await button(page, "حفظ").click();
  await button(page, "إغلاق").click();
  await expect(page.locator(".ink")).toHaveCount(0);
  // The installed reader has the texts in Cache Storage, in the index of the search. A network request for them must
  // not be needed.
  await page.evaluate(async (index) => {
    const cache = await caches.open("aywabayan-reader-v1");
    await cache.put("/api/mushaf/lookup", Response.json(index));
  }, ayahs);
  await page.route("**/api/mushaf/texts/ayahs", (route) => route.abort());
  await page.reload();
  await enterPractice(page);
  await button(page, "أدوات الحفظ").click();
  await button(page, "المتشابهات ومعينات الحفظ").click();
  await button(page, "للمراجعة").click();
  await page.getByRole("button", { name: /نموذج.*١.*نموذج.*٢/ }).click();
  await expect(page.getByText("تذكير")).toHaveCount(0);
  await button(page, "أظهر الإجابة").click();
  await expect(page.getByText("تذكير")).toBeVisible();
  await button(page, "تعديل المحفوظة").click();
  await button(page, "إزالة من المراجعة").click();
  await button(page, "إلغاء").click();
  await expect(page.locator("textarea")).toHaveValue("تذكير");
  await button(page, "إزالة من المراجعة").click();
  await button(page, "إزالة من المراجعة").click();
  await expect(page.getByText(/احفظ مقارنة/)).toBeVisible();
});

test("a tap on an underlined word opens the scholars' card, whose places compare with the ayah", async ({
  page,
}) => {
  await reader(page);
  await similar(
    page,
    "1\t1:1:1-3/3,1:2:1-3/3\tضابط تجريبي\tتوجيه تجريبي\tمرجع تجريبي\n2\t1:1:1/1,1:3:1/1\tضابط آخر\n",
    "111",
  );
  await page.route("**/api/mushaf/texts/ayahs", (route) =>
    route.fulfill({
      json: ["نص تجريبي أول", "نص تجريبي ثان", "كلام ثالث"].map((text, i) => ({
        key: 1001 + i,
        surah: 1,
        ayah: i + 1,
        text,
      })),
    }),
  );
  await page.goto("/#page-1");
  const word = page.locator("[data-page='1'] [data-word]");
  await expect(word).toBeVisible();
  await expect(page.locator(".similar-line")).toHaveCount(0);
  await button(page, "العرض").click();
  await page.getByRole("switch", { name: /المتشابهات/ }).click();
  await button(page, "إغلاق").click();
  await expect(page.locator("[data-page='1'] .similar-line")).toHaveCount(1);
  await word.click();
  const sheet = page.getByRole("dialog", { name: "المتشابهات ومعينات الحفظ" });
  // The card of the pressed word comes before the closer one of its ayah.
  const card = sheet.getByRole("article");
  await expect(card.first()).toContainText("ضابط آخر");
  await expect(card.nth(1)).toContainText("ضابط تجريبي");
  await expect(card.nth(1).locator("mark")).toHaveText(["أول", "ثان"]);
  await expect(sheet.getByText("توجيه تجريبي")).toBeHidden();
  await sheet.getByText("التوجيه").click();
  await expect(sheet.getByText("مرجع تجريبي")).toBeVisible();
  await card
    .nth(1)
    .getByRole("button", { name: /نموذج ٢/ })
    .click();
  await expect(sheet.getByText("ضابط تجريبي")).toBeVisible();
  // The rule would say the words a test hides.
  await button(page, "اختبر نفسك").click();
  await expect(sheet.getByText("ضابط تجريبي")).toHaveCount(0);
  await expect(sheet.getByText("أول")).toHaveCount(0);
  await button(page, "رجوع").click();
  await expect(card).toHaveCount(2);
  await button(page, "إغلاق").click();

  // The other button still studies the word, and the ayah's actions lead to the cards without the lines.
  await word.click({ button: "right" });
  await expect(page.getByText("معنى تجريبي")).toBeVisible();
  await button(page, "إغلاق").click();
  await page.locator("[data-page='1'] .verse").click();
  await button(page, "المتشابهات").click();
  await expect(card).toHaveCount(2);
  await button(page, "إغلاق").click();
  await enterPractice(page);
  await expect(page.locator(".practice-stage .word")).toBeVisible();
  await expect(page.locator(".similar-line")).toHaveCount(0);
});

test("landscape pairs pages in RTL order and keeps the linked page on rotation", async ({
  page,
}) => {
  await reader(page);
  await turning(page);
  await page.setViewportSize({ width: 1180, height: 820 });
  await page.goto("/#page-2");
  const sheet = (n: number) => page.locator(`[data-page='${n}']`);
  await expect(sheet(1)).toBeInViewport({ ratio: 1 });
  await expect(sheet(2)).toBeInViewport({ ratio: 1 });
  const right = await sheet(1).boundingBox();
  const left = await sheet(2).boundingBox();
  if (!right || !left) throw new Error("Both pages must be visible");
  // The pages meet at the spine: the odd one starts where the even one ends.
  expect(right.x).toBeGreaterThanOrEqual(left.x + left.width - 1);
  expect(right.x).toBeGreaterThan(left.x);
  await expect(button(page, "الصفحة السابقة")).toBeDisabled();
  await page.setViewportSize({ width: 820, height: 1180 });
  // One page at a time: the linked one on screen, its neighbours ready beside it.
  await expect(sheet(2)).toBeInViewport({ ratio: 0.9 });
  await expect(sheet(1)).not.toBeInViewport();
  await page.setViewportSize({ width: 1280, height: 800 });
  await expect(sheet(1)).toBeVisible();
  // The neighbours are drawn beside the pages on screen: a turn shows in the viewport and in the slider.
  await button(page, "الصفحة التالية").click();
  await expect(sheet(3)).toBeInViewport({ ratio: 0.9 });
  await expect(sheet(4)).toBeInViewport({ ratio: 0.9 });
  await sliderAt(page, "٣");
  await page.keyboard.press("ArrowRight");
  await expect(sheet(1)).toBeInViewport({ ratio: 0.9 });
  await sliderAt(page, "١");
  // With the focus on the pages the browser does not scroll them as well.
  await page.locator(".pager-viewport").focus();
  await page.keyboard.press("ArrowLeft");
  await expect(sheet(3)).toBeInViewport({ ratio: 0.9 });
  await sliderAt(page, "٣");
  await expect(sheet(5)).not.toBeInViewport();
  await button(page, "حجم الصفحة: صفحتان متقابلتان").click();
  await page.getByRole("menuitem", { name: "صفحة مكبّرة" }).click();
  await expect(sheet(3)).toBeInViewport();
  await expect(sheet(4)).toHaveCount(0);
  await button(page, "حجم الصفحة: صفحة مكبّرة").click();
  await page.getByRole("menuitem", { name: "صفحتان متقابلتان" }).click();
  await expect(sheet(4)).toBeInViewport({ ratio: 0.9 });
  await page.goto("/surah/1#page-604");
  await expect(sheet(603)).toBeVisible();
  await expect(sheet(604)).toBeVisible();
  await expect(button(page, "الصفحة التالية")).toBeDisabled();
});

// Turned faster than the pages can come, as by a reader who leafs through the mushaf.
test.describe("the turning pages, turned one after another", () => {
  const middle = (page: Page) =>
    page.locator(".pager-viewport").evaluate((pages) => 1 - pages.scrollLeft / pages.clientWidth);
  const number = (page: Page, text: string) =>
    page.locator(".pager .page-placeholder").filter({ hasText: new RegExp(`^${text}$`) });

  test("by keys go at once, and load the page they end on alone", async ({ page }) => {
    await turning(page);
    await page.setViewportSize({ width: 390, height: 844 });
    await reader(page);
    const asked: number[] = [];
    let answer = () => {};
    const answered = new Promise<void>((resolve) => {
      answer = resolve;
    });
    await page.route(/\/api\/mushaf\/page\/\d+$/, async (route) => {
      const n = Number(route.request().url().split("/").at(-1));
      asked.push(n);
      if (n > 52) await answered;
      await route.fallback();
    });
    await page.goto("/page/50");
    await expect.poll(() => asked.includes(52)).toBe(true);
    for (let i = 0; i < 10; i++) await page.keyboard.press("ArrowLeft");
    await expect.poll(() => middle(page)).toBe(60);
    await expect(number(page, "٦٠")).toBeInViewport();
    await expect.poll(() => asked.includes(60)).toBe(true);
    // A busy machine may wait so long between two keys that the reader takes it for a stop.
    expect(asked.filter((n) => n > 53 && n < 60).length).toBeLessThan(3);
    answer();
    await expect(page.locator(".pager [data-page='60'] .word")).toBeInViewport();
    await expect(page).toHaveURL(/\/page\/60(\?|$)/);
  });

  test("do not go back to a page asked for that comes late", async ({ page }) => {
    await turning(page);
    await page.setViewportSize({ width: 390, height: 844 });
    await reader(page);
    const late = await hold(page, 51);
    await page.goto("/page/50");
    await expect.poll(() => late.asked()).toBe(1);
    await page.keyboard.press("ArrowLeft");
    await expect(number(page, "٥١")).toBeInViewport({ ratio: 0.9 });
    // A tap on it shows and hides the bars, as on any other page.
    const bars = page.locator(".reader-top");
    const hidden = await bars.evaluate((el: HTMLElement) => el.inert);
    await page.mouse.click(195, 400);
    await expect(bars).toHaveJSProperty("inert", !hidden);
    await page.mouse.wheel(0, 120);
    await expect(page.locator(".pager [data-page='52']")).toBeInViewport({ ratio: 0.9 });
    await expect(page).toHaveURL(/\/page\/52(\?|$)/);
    late.release();
    await expect(page.locator(".pager [data-page='51']")).toBeAttached();
    expect(await middle(page)).toBe(52);
    await expect(page).toHaveURL(/\/page\/52(\?|$)/);
  });

  test("by the mouse turn once for each flick, and keep the focus in the pages", async ({
    page,
  }) => {
    await turning(page);
    await page.setViewportSize({ width: 820, height: 1180 });
    await reader(page);
    await page.goto("/page/50");
    await page.locator(".pager [data-page='50'] .word").first().focus();
    // With times of its own: on a busy machine a flick takes as long as a drag.
    const mouse = await page.context().newCDPSession(page);
    const start = Date.now() / 1000;
    for (let i = 0; i < 4; i++) {
      for (const [at, type, x] of [
        [0, "mousePressed", 400],
        [1, "mouseMoved", 430],
        [2, "mouseMoved", 460],
        [3, "mouseReleased", 460],
      ] as const)
        await mouse.send("Input.dispatchMouseEvent", {
          type,
          x,
          y: 600,
          button: "left",
          buttons: 1,
          clickCount: 1,
          timestamp: start + i * 0.15 + at * 0.016,
        });
    }
    await expect.poll(() => middle(page)).toBe(54);
    await expect(page).toHaveURL(/\/page\/54(\?|$)/);
    await expect(page.locator(".pager-viewport")).toBeFocused();
  });

  test("by the wheel and then a key go on from where the wheel sent them", async ({ page }) => {
    await turning(page);
    await page.setViewportSize({ width: 820, height: 1180 });
    await reader(page);
    await page.goto("/page/50");
    await expect(page.locator(".pager [data-page='51'] .word").first()).toBeAttached();
    // Both before the slides have come to rest.
    await page.locator(".pager-viewport").evaluate((pages) => {
      pages.dispatchEvent(new WheelEvent("wheel", { deltaY: 120, bubbles: true }));
      pages.dispatchEvent(new KeyboardEvent("keydown", { key: "ArrowLeft", bubbles: true }));
    });
    await expect.poll(() => middle(page)).toBe(52);
    await expect(page).toHaveURL(/\/page\/52(\?|$)/);
  });

  test("by a key while the last turn is still moving come to rest on the page", async ({
    page,
  }) => {
    await turning(page);
    await page.setViewportSize({ width: 820, height: 1180 });
    await reader(page);
    await page.goto("/page/50");
    await expect(page.locator(".pager [data-page='51'] .word").first()).toBeAttached();
    // The second key at several places of the first one's way.
    for (const [part, n, text] of [
      [0.05, 52, "٥٢"],
      [0.3, 54, "٥٤"],
      [0.7, 56, "٥٦"],
    ] as const) {
      await page.keyboard.press("ArrowLeft");
      await page.waitForFunction(
        (from) => {
          const pages = document.querySelector(".pager-viewport") as HTMLElement;
          return 1 - pages.scrollLeft / pages.clientWidth > from;
        },
        n - 2 + part,
      );
      await page.keyboard.press("ArrowLeft");
      await expect(page.locator(".pager [aria-live]")).toHaveText(`الصفحة ${text}`);
      await expect.poll(() => middle(page)).toBeCloseTo(n, 2);
      await expect(page).toHaveURL(new RegExp(`/page/${n}(\\?|$)`));
    }
  });

  test("by the wheel and then the button go on from where the wheel sent them", async ({
    page,
  }) => {
    await turning(page);
    await page.setViewportSize({ width: 820, height: 1180 });
    await reader(page);
    await page.goto("/page/50");
    await expect(page.locator(".pager [data-page='51'] .word").first()).toBeAttached();
    const next = await button(page, "الصفحة التالية").elementHandle();
    await page.locator(".pager-viewport").evaluate((pages, next) => {
      pages.dispatchEvent(new WheelEvent("wheel", { deltaY: 120, bubbles: true }));
      (next as HTMLElement).click();
    }, next);
    await expect.poll(() => middle(page)).toBe(52);
    await expect(page).toHaveURL(/\/page\/52(\?|$)/);
  });

  test("keep the page a wheel turned to when the window changes before it is here", async ({
    page,
  }) => {
    await turning(page);
    await page.setViewportSize({ width: 820, height: 1180 });
    await reader(page);
    const late = await hold(page, 51);
    await page.goto("/page/50");
    await expect.poll(() => late.asked()).toBe(1);
    await page.mouse.move(400, 600);
    await page.mouse.wheel(0, 120);
    await expect(page.locator(".pager [aria-live]")).toHaveText("الصفحة ٥١");
    // Two facing pages: 51 is not beside 50.
    await page.setViewportSize({ width: 1280, height: 800 });
    await expect(number(page, "٥١")).toBeInViewport({ ratio: 0.9 });
    late.release();
    await expect(page.locator(".pager [data-page='51'] .word").first()).toBeInViewport();
    await expect(page).toHaveURL(/\/page\/51(\?|$)/);
  });

  test("keep the page when the window changes in the middle of the turn", async ({ page }) => {
    await turning(page);
    await page.setViewportSize({ width: 820, height: 1180 });
    await reader(page);
    const late = await hold(page, 51);
    await page.goto("/page/50");
    await expect.poll(() => late.asked()).toBe(1);
    await page.mouse.move(400, 600);
    await page.mouse.wheel(0, 120);
    await page.setViewportSize({ width: 1280, height: 800 });
    await expect(number(page, "٥١")).toBeInViewport({ ratio: 0.9 });
    late.release();
    await expect(page).toHaveURL(/\/page\/51(\?|$)/);
  });

  test("keep the left page of two that the window shows, whichever comes first", async ({
    page,
  }) => {
    await turning(page);
    await page.setViewportSize({ width: 820, height: 1180 });
    await reader(page);
    const late = await hold(page, 52);
    await page.goto("/page/53");
    await expect.poll(() => late.asked()).toBe(1);
    await page.mouse.move(400, 600);
    await page.mouse.wheel(0, -120);
    await expect(page.locator(".pager [aria-live]")).toHaveText("الصفحة ٥٢");
    await page.setViewportSize({ width: 1280, height: 800 });
    await expect(page.locator(".pager [data-page='51'] .word").first()).toBeInViewport();
    late.release();
    await expect(page.locator(".pager [data-page='52'] .word").first()).toBeInViewport();
    await expect(page).toHaveURL(/\/page\/52(\?|$)/);
  });

  test("to a page that does not come leave the controls on it", async ({ page }) => {
    await turning(page);
    await page.setViewportSize({ width: 820, height: 1180 });
    await reader(page);
    await page.route("**/api/mushaf/page/2", (route) => route.abort());
    await page.goto("/page/1");
    await expect(page.locator(".pager [data-page='1'] .word").first()).toBeInViewport();
    await page.mouse.move(400, 600);
    await page.mouse.wheel(0, 120);
    await expect(page.locator(".pager [aria-live]")).toHaveText("الصفحة ٢");
    await sliderAt(page, "٢");
    await button(page, "الصفحة السابقة").click();
    await sliderAt(page, "١");
    await expect.poll(() => middle(page)).toBe(1);
  });

  test("to a page that did not come are saved once it does, and leave the text on its own", async ({
    page,
  }) => {
    await turning(page);
    await page.setViewportSize({ width: 820, height: 1180 });
    await reader(page);
    let online = false;
    await page.route("**/api/mushaf/page/52", (route) =>
      online ? route.fallback() : route.abort(),
    );
    const fail = async () => {
      await page.goto("/page/51");
      await expect(page.locator(".pager [data-page='51'] .word").first()).toBeInViewport();
      await page.mouse.move(400, 600);
      await page.mouse.wheel(0, 120);
      await sliderAt(page, "٥٢");
      await expect(button(page, "إعادة المحاولة")).toBeInViewport();
    };
    await fail();
    // Beside the page the reader has.
    await page.setViewportSize({ width: 1280, height: 800 });
    await expect(button(page, "إعادة المحاولة")).toBeInViewport();
    online = true;
    await button(page, "إعادة المحاولة").click();
    await expect(page).toHaveURL(/\/page\/52(\?|$)/);

    online = false;
    await page.setViewportSize({ width: 820, height: 1180 });
    await fail();
    await button(page, "الوضع: المصحف").click();
    await page.getByRole("menuitem", { name: "المصحف النصي" }).click();
    await sliderAt(page, "٥١");
    online = true;
    await button(page, "الصفحة التالية").click();
    await expect(page).toHaveURL(/\/page\/52(\?|$)/);
  });

  test("by a key and then the wheel keep the last one when the window changes", async ({
    page,
  }) => {
    await turning(page);
    await page.setViewportSize({ width: 820, height: 1180 });
    await reader(page);
    const late = await hold(page, 51);
    await page.goto("/page/50");
    await expect.poll(() => late.asked()).toBe(1);
    await page.keyboard.press("ArrowLeft");
    await expect(page.locator(".pager [aria-live]")).toHaveText("الصفحة ٥١");
    await page.mouse.move(400, 600);
    await page.mouse.wheel(0, 120);
    // The two share the window then.
    await page.setViewportSize({ width: 1280, height: 800 });
    await expect(page.locator(".pager [data-page='52'] .word").first()).toBeInViewport();
    late.release();
    await expect(page.locator(".pager [data-page='51'] .word").first()).toBeInViewport();
    await expect(page).toHaveURL(/\/page\/52(\?|$)/);
  });

  test("by a key and back by the wheel stay on the page when the window changes", async ({
    page,
  }) => {
    await turning(page);
    await page.setViewportSize({ width: 820, height: 1180 });
    await reader(page);
    const late = await hold(page, 51);
    await page.goto("/page/50");
    await expect.poll(() => late.asked()).toBe(1);
    await page.keyboard.press("ArrowLeft");
    await expect(page.locator(".pager [aria-live]")).toHaveText("الصفحة ٥١");
    await page.mouse.move(400, 600);
    await page.mouse.wheel(0, -120);
    await page.setViewportSize({ width: 1280, height: 800 });
    await expect(page.locator(".pager [data-page='50'] .word").first()).toBeInViewport();
    await sliderAt(page, "٥٠");
    const came = page.waitForResponse("**/api/mushaf/page/51");
    late.release();
    await came;
    await expect(page.locator(".pager [data-page='51'] .word").first()).toBeAttached();
    await expect(page).toHaveURL(/\/page\/50(\?|$)/);
    await sliderAt(page, "٥٠");
  });

  test("go on past a page that fails while they move", async ({ page }) => {
    await turning(page);
    await page.setViewportSize({ width: 820, height: 1180 });
    await reader(page);
    let fail = () => {};
    const failed = new Promise<void>((resolve) => {
      fail = resolve;
    });
    let asked = false;
    await page.route("**/api/mushaf/page/51", async (route) => {
      asked = true;
      await failed;
      await route.abort();
    });
    await page.goto("/page/50");
    await expect.poll(() => asked).toBe(true);
    await page.keyboard.press("ArrowLeft");
    await expect(page.locator(".pager [aria-live]")).toHaveText("الصفحة ٥١");
    await page.mouse.move(400, 600);
    await page.mouse.wheel(0, 120);
    await page.waitForFunction(() => {
      const pages = document.querySelector(".pager-viewport") as HTMLElement;
      return 1 - pages.scrollLeft / pages.clientWidth > 51.1;
    });
    fail();
    await expect(page.locator(".pager [data-page='52'] .word").first()).toBeInViewport();
    await expect(page).toHaveURL(/\/page\/52(\?|$)/);
  });

  test("go on from the page a wheel turned to, before it is here", async ({ page }) => {
    await turning(page);
    await page.setViewportSize({ width: 820, height: 1180 });
    await reader(page);
    const late = await hold(page, 51);
    await page.goto("/page/50");
    await expect.poll(() => late.asked()).toBe(1);
    await page.mouse.move(400, 600);
    await page.mouse.wheel(0, 120);
    await sliderAt(page, "٥١");
    await expect(page.locator(".pager [aria-live]")).toHaveText("الصفحة ٥١");
    await button(page, "الصفحة التالية").click();
    await expect.poll(() => middle(page)).toBe(52);
    late.release();
    await expect(page).toHaveURL(/\/page\/52(\?|$)/);
  });

  test("by the finger show a page or its number all the way", async ({ browser, baseURL }) => {
    const context = await browser.newContext({
      baseURL,
      viewport: { width: 390, height: 844 },
      hasTouch: true,
      isMobile: true,
      serviceWorkers: "block",
    });
    const page = await context.newPage();
    await page.addInitScript(() => localStorage.setItem("reader-news", "1"));
    await turning(page);
    await reader(page);
    await page.goto("/page/50");
    await expect(page.locator(".pager [data-page='51']")).toBeAttached();
    // What stands in the middle, at every frame.
    const seen = page.evaluate(
      () =>
        new Promise<string[]>((resolve) => {
          const seen: string[] = [];
          const look = () => {
            const pages = document.querySelector(".pager-viewport") as HTMLElement;
            const at = Math.round(-pages.scrollLeft / pages.clientWidth);
            const slide = pages.children[at] as HTMLElement;
            const drawn = slide.querySelector("[data-page],.page-placeholder");
            seen.push(drawn ? "drawn" : getComputedStyle(slide, "::before").content);
            if (at < 57) requestAnimationFrame(look);
            else resolve(seen);
          };
          look();
        }),
    );
    const touch = await context.newCDPSession(page);
    const send = (type: "touchStart" | "touchMove" | "touchEnd", x?: number) =>
      touch.send("Input.dispatchTouchEvent", {
        type,
        touchPoints: x === undefined ? [] : [{ x, y: 420 }],
      });
    // Until the eighth page on, however many of the swipes the browser takes.
    // The next one begins before the slides rest. The browser may take none of a swipe over slides that still move.
    await expect(async () => {
      await send("touchStart", 90);
      for (let x = 120; x <= 300; x += 30) await send("touchMove", x);
      await send("touchEnd");
      expect(await middle(page)).toBeGreaterThanOrEqual(58);
    }).toPass({ intervals: [100] });
    expect((await seen).filter((what) => what === "none" || what === '""')).toEqual([]);
    // They come to rest on a page, and the reader is on it.
    await expect(async () => {
      const at = await middle(page);
      expect(Math.abs(at - Math.round(at))).toBeLessThan(0.005);
      expect(new URL(page.url()).pathname).toBe(`/page/${Math.round(at)}`);
    }).toPass();
    await context.close();
  });
});

for (const [name, mode, vertical] of [
  ["the vertical pages", "", "1"],
  ["the text mushaf", "?mode=text", "0"],
  ["the memorization", "?mode=practice", "0"],
] as const)
  test(`${name} say which page a key held down has come to, and load the last one alone`, async ({
    page,
  }) => {
    await page.addInitScript((value) => localStorage.setItem("reader-vertical", value), vertical);
    await page.setViewportSize({ width: 820, height: 1180 });
    await reader(page);
    const asked = new Set<number>();
    let answer = () => {};
    const answered = new Promise<void>((resolve) => {
      answer = resolve;
    });
    await page.route(/\/api\/mushaf\/page\/\d+$/, async (route) => {
      const n = Number(route.request().url().split("/").at(-1));
      asked.add(n);
      if (n > 52) await answered;
      await route.fallback();
    });
    await page.goto(`/page/50${mode}`);
    await expect(page.locator("[data-page='50']").first()).toBeInViewport();
    for (let i = 0; i < 40; i++) await page.keyboard.press("ArrowLeft");
    await expect(page.locator(".page-away")).toHaveText("الصفحة ٩٠");
    await expect.poll(() => asked.has(90)).toBe(true);
    // The pages around the last one that came are loaded, as at any time. A busy machine may wait so long between two
    // keys that the reader takes it for a stop.
    expect([...asked].filter((n) => n > 54 && n < 90).length).toBeLessThan(5);
    answer();
    await expect(page).toHaveURL(/\/page\/90(\?|$)/);
    await expect(page.locator(".page-away")).toHaveCount(0);
    await expect(page.locator("[data-page='90']").first()).toBeInViewport();
  });

test("the buttons of the memorization go on from the page on its way", async ({ page }) => {
  await page.setViewportSize({ width: 820, height: 1180 });
  await reader(page);
  const late = await hold(page, 2);
  await page.goto("/page/1?mode=practice");
  await expect(page.locator("[data-page='1']").first()).toBeInViewport();
  await expect(button(page, "الصفحة السابقة")).toBeDisabled();
  await button(page, "الصفحة التالية").click();
  await expect(page.locator(".page-away")).toHaveText("الصفحة ٢");
  await expect(button(page, "الصفحة السابقة")).toBeEnabled();
  await button(page, "الصفحة التالية").click();
  await expect(page).toHaveURL(/\/page\/3(\?|$)/);
  late.release();
  await expect(page.locator("[data-page='3']").first()).toBeInViewport();
});

async function trainingPage(page: Page) {
  await reader(page);
  await page.route("**/api/mushaf/texts/ayahs", (route) =>
    route.fulfill({
      json: [{ key: 1001, surah: 1, ayah: 1, page: 1, text: "نص تجريبي", section: 1 }],
    }),
  );
  await enterPractice(page);
}

/** Upright, with the controls in rows under and over the page; the panel beside it has a test of its own. */
async function enterPractice(page: Page) {
  await page.setViewportSize({ width: 820, height: 1180 });
  await page.goto("/surah/1");
  await button(page, "الوضع: المصحف").click();
  await page.getByRole("menuitem", { name: "وضع الحفظ" }).click();
}

// The controls that float over a memorization page: ✕, the eye and the index at the top, the tools and the arrows at
// the foot. Out of sight they are inert, which a query by role does not see.
async function controlsShown(page: Page, shown: boolean) {
  for (const controls of [".reader-top", ".practice-row"])
    await expect(page.locator(controls)).toHaveJSProperty("inert", !shown);
}

async function openTool(page: Page, name: string) {
  // The tools are among the controls that leave the page while the reader goes on with it.
  const more = button(page, "بقية أزرار الحفظ");
  if ((await more.getAttribute("aria-expanded")) === "false") await more.click();
  await button(page, "أدوات الحفظ").click();
  // A row may say more after its name: «حفظي» how much of today's portion is done.
  await page
    .getByRole("dialog")
    .getByRole("button", { name: new RegExp(`^${name}`) })
    .click();
}

test("memorization steps, shows the whole page with the eye and keeps the rest in the tools", async ({
  page,
}) => {
  await reader(page);
  await enterPractice(page);
  // The surah's name is printed on the page, and nowhere else.
  await expect(page.getByText("نموذج", { exact: true })).toHaveCount(1);
  await expect(page.locator(".ink")).toHaveCount(0);
  await button(page, "أظهر الصفحة كاملة").click();
  await expect(page.locator(".ink")).toHaveCount(1);
  await expect(button(page, "أظهر الصفحة كاملة")).toHaveAttribute("aria-pressed", "true");
  await button(page, "أظهر الصفحة كاملة").click();
  await expect(page.locator(".ink")).toHaveCount(0);
  // Going on with the page sends the controls over it away, and leaves the page its size.
  const sheet = page.locator(".practice-stage > .mushaf");
  const size = await sheet.boundingBox();
  await button(page, "إظهار الآية التالية").click();
  await expect(page.locator(".ink")).toHaveCount(1);
  await controlsShown(page, false);
  expect(await sheet.boundingBox()).toEqual(size);
  // «⋯» brings them back. The page is whole again: the eye is on, and a tap would cover it.
  await button(page, "بقية أزرار الحفظ").click();
  await controlsShown(page, true);
  await expect(button(page, "أظهر الصفحة كاملة")).toHaveAttribute("aria-pressed", "true");
  await button(page, "إخفاء آخر آية").click();
  await expect(page.locator(".ink")).toHaveCount(0);
  await controlsShown(page, false);
  // So does a tap off the text, here the surah's name above the page; one beside a word is a missed hint.
  const word = await page.locator(".practice-stage [data-word]").boundingBox();
  const number = await page.locator(".practice-stage [data-ayah]").boundingBox();
  if (!word || !number) throw new Error("The line has a word and a number");
  await page.mouse.click((word.x + number.x + number.width) / 2, word.y + word.height / 2);
  await controlsShown(page, false);
  await page.getByText("نموذج", { exact: true }).click();
  await controlsShown(page, true);
  await expect(button(page, "أظهر الصفحة كاملة")).toHaveAttribute("aria-pressed", "false");
  await button(page, "الفهرس").click();
  await expect(button(page, "الملاحظات")).toBeVisible();
  await page.keyboard.press("Escape");
  // The step of ＋ and − is chosen in the tools, and ＋ says it.
  await button(page, "أدوات الحفظ").click();
  const tools = page.getByRole("dialog");
  await tools.getByRole("radio", { name: "كلمة", exact: true }).click();
  await button(page, "إغلاق").click();
  await expect(button(page, "إظهار الكلمة التالية")).toBeVisible();
  // What the menu of «⋯» held is in the tools now.
  await button(page, "أدوات الحفظ").click();
  await tools.getByRole("button", { name: "الكلمات المعلَّمة" }).click();
  await expect(page.getByText(/لم تعلّم أي كلمة بعد/)).toBeVisible();
  await page.keyboard.press("Escape");
  await button(page, "أدوات الحفظ").click();
  await tools.getByRole("button", { name: "إعدادات الحفظ" }).click();
  await expect(page.getByText("اللون الأساسي للعلامات")).toBeVisible();
  await page.keyboard.press("Escape");
  await button(page, "أدوات الحفظ").click();
  await tools.getByRole("button", { name: "إنهاء وضع الحفظ" }).click();
  await expect(button(page, "الوضع: المصحف")).toBeVisible();
});

test("a phone turned while memorizing keeps the words shown, and scrolls a wider page beside its controls", async ({
  page,
}) => {
  await reader(page);
  await enterPractice(page);
  await page.setViewportSize({ width: 390, height: 844 });
  await button(page, "إظهار الآية التالية").click();
  await expect(page.locator(".ink")).toHaveCount(1);
  const sheet = page.locator(".practice-stage > .mushaf");
  const upright = await sheet.boundingBox();
  await page.setViewportSize({ width: 844, height: 390 });
  await expect(page.locator(".ink")).toHaveCount(1);
  await expect
    .poll(async () => (await sheet.boundingBox())?.width)
    .toBeGreaterThan(upright?.width ?? 0);
  // Nothing hides beside the page, whose foot the keys reach.
  await controlsShown(page, true);
  await expect(button(page, "أدوات الحفظ")).toBeInViewport({ ratio: 1 });
  const stage = page.locator(".practice-stage");
  await page.keyboard.press("PageDown");
  await expect.poll(() => stage.evaluate((it) => it.scrollTop)).toBeGreaterThan(100);
  await page.setViewportSize({ width: 390, height: 844 });
  await expect(page.locator(".ink")).toHaveCount(1);
});

test("＋ leads to the next page once the whole page shows, not on the tap that shows it", async ({
  page,
}) => {
  await page.clock.install();
  await reader(page);
  await enterPractice(page);
  // The words of the page just read leave first. Then only runFor() moves the time, however slow the machine is.
  await expect(button(page, "إظهار الآية التالية")).toBeVisible();
  await expect(page.locator(".ink")).toHaveCount(0);
  await page.clock.pauseAt(Date.now() + 60_000);
  await button(page, "إظهار الآية التالية").click();
  await expect(page.locator(".ink")).toHaveCount(1);
  // A quick second tap finds ＋ still there and stays on the page.
  await button(page, "إظهار الآية التالية").click();
  await expect(page.locator(".practice-stage [data-page='1']")).toBeVisible();
  await page.clock.runFor(1000);
  // The controls over the page have left, and their own arrow with them.
  await controlsShown(page, false);
  // The same button became the way on, so a keyboard keeps its place.
  await expect(button(page, "الصفحة التالية").last()).toBeFocused();
  await page.keyboard.press("Enter");
  await expect(page.locator(".practice-stage [data-page='2']")).toBeVisible();
  await expect(page.locator(".ink")).toHaveCount(0);
});

test("memorization has the next page there without the font it never shows, which reading then gets", async ({
  page,
}) => {
  await reader(page);
  await page.route("**/api/tajweed/1", (route) => route.fulfill({ body: pageFontIndex }));
  const fonts: string[] = [];
  let send = () => {};
  const sent = new Promise<void>((resolve) => {
    send = resolve;
  });
  await page.route("https://verses.quran.foundation/**", async (route) => {
    fonts.push(new URL(route.request().url()).pathname.split("/").at(-1) ?? "");
    await sent;
    return route.fulfill({
      contentType: "font/ttf",
      headers: { "Access-Control-Allow-Origin": "*" },
      body: pageFont,
    });
  });
  const asked: string[] = [];
  page.on("request", (request) => {
    const { pathname } = new URL(request.url());
    if (/\/(page|lines)\/\d+(\/|$)/.test(pathname)) asked.push(pathname);
  });
  await page.setViewportSize({ width: 390, height: 844 });
  await page.goto("/page/2?mode=practice");
  await expect(page.locator(".practice-stage [data-page='2']")).toBeVisible();
  const next = ["/api/mushaf/page/3", "/api/mushaf/lines/3/8.png"];
  await expect.poll(() => asked.filter((path) => next.includes(path))).toEqual(next);
  await page.keyboard.press("ArrowLeft");
  await expect(page.locator(".practice-stage [data-page='3']")).toBeVisible();
  expect(asked.filter((path) => path === next[0])).toHaveLength(1);
  expect(fonts).not.toContain("p3.ttf");

  // In reading the page is there at once, and takes its font as soon as that has come.
  const read = page.locator(".reader-stage [data-page='3']");
  await leaveSession(page, () => expect(read.locator(".ink")).toBeVisible({ timeout: 1000 }));
  await expect.poll(() => fonts).toContain("p3.ttf");
  send();
  await expect(read.locator(".qcf-run")).toBeVisible();
});

test("a page from memorization stays drawn when the reader scrolls on before its font is here", async ({
  page,
}) => {
  await reader(page);
  await page.route("**/api/tajweed/1", (route) => route.fulfill({ body: pageFontIndex }));
  // The font of the page left never comes, that of the next one does.
  await page.route("https://verses.quran.foundation/**", (route) =>
    route.request().url().includes("p2.ttf")
      ? undefined
      : route.fulfill({
          contentType: "font/ttf",
          headers: { "Access-Control-Allow-Origin": "*" },
          body: pageFont,
        }),
  );
  await page.setViewportSize({ width: 390, height: 844 });
  await page.goto("/page/2?mode=practice");
  await expect(page.locator(".practice-stage [data-page='2']")).toBeVisible();
  // The page gives its font up after 2.5 s, and is drawn from the same images again: the clock stops before that.
  await page.clock.install();
  await page.clock.pauseAt(Date.now() + 1000);
  const left = page.locator(".reader-stage [data-page='2']");
  await leaveSession(page, () => expect(left).toBeVisible({ timeout: 1000 }));
  await page.keyboard.press("ArrowLeft");
  await expect(page.locator(".reader-stage [data-page='3']")).toBeInViewport({ ratio: 0.5 });
  await expect(page).toHaveURL(/\/page\/3(\?|$)/);
  await expect(left).toBeAttached();
});

test("memorization says that the images of a page stalled, asks for them again, and shows them when they come late", async ({
  page,
}) => {
  await page.clock.install();
  await savesData(page);
  await reader(page);
  const waiting: Route[] = [];
  await page.route(/\/lines\/[23]\/8\.png/, (route) => {
    waiting.push(route);
  });
  await page.goto("/page/1?mode=practice");
  const shown = (n: number) => page.locator(`.practice-stage [data-page="${n}"]`);
  await expect(shown(1)).toBeVisible();
  const stall = async (n: number, asked: number) => {
    await expect.poll(() => waiting.length).toBe(asked);
    // The page opens without them. Moved on in one go, the clock would be past the 30 s before it does, and the page
    // would ask anew.
    await page.clock.runFor(3000);
    await expect(page).toHaveURL(new RegExp(`/page/${n}(\\?|$)`));
    await page.clock.runFor(31_000);
    await expect(page.getByText("تعذّر تحميل الصفحة")).toBeVisible();
    expect(waiting).toHaveLength(asked);
  };
  await page.keyboard.press("ArrowLeft");
  await stall(2, 1);
  await button(page, "إعادة المحاولة").click();
  await expect.poll(() => waiting.length).toBe(2);
  await waiting[1]?.fallback();
  await expect(shown(2)).toBeVisible();
  await page.keyboard.press("ArrowLeft");
  await stall(3, 3);
  await waiting[2]?.fallback();
  await expect(shown(3)).toBeVisible();
});

test("a page of memorization whose images stalled takes those that «استمع وردّد» then got", async ({
  page,
}) => {
  await page.clock.install();
  await savesData(page);
  await reader(page);
  const waiting: Route[] = [];
  await page.route(/\/lines\/1\/8\.png/, (route) => {
    waiting.push(route);
  });
  await page.setViewportSize({ width: 820, height: 1180 });
  // An image that the page's own script asks for and that does not come holds back `load`.
  await page.goto("/page/1?mode=practice", { waitUntil: "commit" });
  await expect(button(page, "أدوات الحفظ")).toBeVisible();
  await page.clock.runFor(31_000);
  const error = page.getByText("تعذّر تحميل الصفحة");
  await expect(error).toBeVisible();
  waiting.length = 0;
  await openTool(page, "استمع وردّد");
  const screen = page.getByRole("dialog", { name: "استمع وردّد" });
  await expect.poll(() => waiting.length).toBe(1);
  // Closed before they are there.
  await page.keyboard.press("Escape");
  await expect(screen).toHaveCount(0);
  await expect(error).toBeVisible();
  await waiting[0]?.fallback();
  await expect(page.locator('.practice-stage [data-page="1"]')).toBeVisible();
  await expect(error).toHaveCount(0);
});

test("the lines and the numbers that tell an ayah's length can be hidden", async ({ page }) => {
  await reader(page);
  await enterPractice(page);
  const number = page.locator(".practice-stage [data-ayah]");
  const line = page.locator(".practice-stage [data-word] > span");
  const clear = "rgba(0, 0, 0, 0)";
  await expect(number).toHaveCSS("opacity", "1");
  await expect(line).not.toHaveCSS("border-bottom-color", clear);
  await openTool(page, "إعدادات الحفظ");
  await page.getByRole("switch", { name: /إخفاء الخطوط/ }).click();
  await page.getByRole("switch", { name: /إخفاء أرقام الآيات/ }).click();
  await page.keyboard.press("Escape");
  await expect(number).toHaveCSS("opacity", "0");
  await expect(line).toHaveCSS("border-bottom-color", clear);
  // A tap where the hidden number is must not show its ayah.
  const box = await number.boundingBox();
  if (!box) throw new Error("The number keeps its place");
  await page.mouse.click(box.x + box.width / 2, box.y + box.height / 2);
  await button(page, "إظهار الآية التالية").click();
  await expect(number).toHaveCSS("opacity", "1");
  // Now that it shows, the number hides its ayah and leaves with it. Had the tap above shown the ayah, there would
  // have been none left to show, and this one would still find it whole.
  await number.click();
  await expect(page.locator(".ink")).toHaveCount(0);
  await expect(number).toHaveCSS("opacity", "0");
  await page.reload();
  await enterPractice(page);
  await expect(number).toHaveCSS("opacity", "0");
  await expect(line).toHaveCSS("border-bottom-color", clear);
});

test("repeated hints create a review prompt and mastery persists", async ({ page }) => {
  await trainingPage(page);
  const word = page.locator(".practice-stage [data-word]");
  await word.click();
  await expect(page.locator(".ink")).toHaveCount(1);
  await expect(page.locator(".ink")).toHaveCount(0);
  await word.click();
  await openTool(page, "راجع مواضع ضعفي");
  await button(page, "أظهر الإجابة").click();
  await expect(page.getByText("نص تجريبي")).toBeVisible();
  await button(page, "أتقنته").click();
  await expect(page.getByText("انتهت الجلسة")).toBeVisible();
  await page.reload();
  await enterPractice(page);
  await openTool(page, "راجع مواضع ضعفي");
  await expect(page.getByText(/لا توجد مواضع للمراجعة/)).toBeVisible();
});

test("listen repeats the selected recording then offers recitation without opening the mic", async ({
  page,
}) => {
  const clip = silentClip(800);
  const requests: string[] = [];
  await page.route("https://everyayah.com/**", (route) => {
    requests.push(route.request().url());
    return route.fulfill({ contentType: "audio/wav", body: clip });
  });
  // Where the ayahs stand is counted from the catalog, not looked up in the text of the whole Quran.
  let texts = 0;
  page.on("request", (request) => {
    if (request.url().endsWith("/texts/ayahs")) texts++;
  });
  await trainingPage(page);
  await openTool(page, "استمع وردّد");
  const reciters = page.getByRole("combobox", { name: "القارئ" });
  await expect(reciters.locator("option")).toHaveCount(195);
  await reciters.selectOption("minshawi");
  await button(page, "كل آية: أقل").click();
  await button(page, "مهلة الترديد: أقل").click({ clickCount: 2 });
  await button(page, "ابدأ الاستماع").click();
  await expect(button(page, "ابدأ التسميع")).toBeVisible();
  // Heard twice, loaded once.
  expect(requests).toEqual(["https://everyayah.com/data/Minshawy_Murattal_128kbps/001001.mp3"]);
  await button(page, "ابدأ التسميع").click();
  await expect(button(page, "بدء التسميع")).toBeVisible();
  expect(texts).toBe(0);
});

test("a passage that goes on over the page has the next page's images wait for the ayah to sound", async ({
  page,
}) => {
  const events: string[] = [];
  await page.route("https://everyayah.com/**", async (route) => {
    events.push("ayah asked for");
    // Whatever was asked for with it has gone out before this.
    await page.evaluate(() => fetch("/api/mushaf/catalog").then((answer) => answer.text()));
    events.push("ayah sent");
    return route.fulfill({ contentType: "audio/wav", body: silentClip(8000) });
  });
  await savesData(page);
  await reader(page);
  await page.route("**/api/tajweed/1", (route) => route.fulfill({ body: pageFontIndex }));
  const fonts: string[] = [];
  await page.route("https://verses.quran.foundation/**", (route) => {
    fonts.push(new URL(route.request().url()).pathname.split("/").at(-1) ?? "");
    return route.abort();
  });
  // An ayah a page, for two pages.
  await mushaf(page, {
    ...texts,
    catalog: () => ({ ...catalog(2), pages: [1, 1] }),
    page: (id) => {
      const { ayahs, words, markers, ...rest } = pageOf(id);
      const key = 1000 + Number(id);
      return {
        ...rest,
        ayahs: ayahs.map((ayah) => ({ ...ayah, ayah: Number(id), key })),
        words: words.map((word) => ({ ...word, ayah: Number(id), key: key * 1000 + 1 })),
        rects: [{ key, line: 8, left: 0.3, right: 0.6 }],
        markers: markers.map((marker) => ({ ...marker, key })),
      };
    },
  });
  // They do not come, so that they are asked for each time.
  await page.route("**/api/mushaf/lines/2/8.png", (route) => {
    events.push("images");
    return route.abort();
  });
  // Not from reading, which asks for the fonts of the pages around.
  await page.setViewportSize({ width: 820, height: 1180 });
  await page.goto("/page/1?mode=practice");
  await openTool(page, "استمع وردّد");
  const screen = page.getByRole("dialog", { name: "استمع وردّد" });
  await screen.getByRole("slider", { name: "نهاية المقطع" }).press("ArrowLeft");
  await expect(screen.getByRole("alert")).toBeVisible();
  events.length = 0;
  await button(page, "ابدأ الاستماع").click();
  await expect.poll(() => events).toContain("images");
  expect(events).toEqual(["ayah asked for", "ayah sent", "images"]);
  // The pages are drawn from their images alone.
  expect(fonts).not.toContain("p2.ttf");
});

/** Al-Minshawi's download, of which these tests need one ayah. */
async function downloadMinshawi(page: Page) {
  await page.evaluate(
    async (bytes) => {
      const cache = await caches.open("aywabayan-audio-v1-minshawi");
      await cache.put(
        "https://everyayah.com/data/Minshawy_Murattal_128kbps/001001.mp3",
        new Response(new Uint8Array(bytes), { headers: { "Content-Type": "audio/wav" } }),
      );
    },
    [...silentClip(800)],
  );
}

test("listen and repeat waits for the device to answer, then plays the downloaded voice from it", async ({
  page,
}) => {
  const requests: string[] = [];
  await page.route("https://everyayah.com/**", (route) => {
    requests.push(route.request().url());
    return route.abort();
  });
  // The device takes its time to say which voices it keeps.
  await page.addInitScript(() => {
    const has = CacheStorage.prototype.has;
    CacheStorage.prototype.has = function (this: CacheStorage, name: string) {
      return new Promise((resolve) => setTimeout(resolve, 3000)).then(() => has.call(this, name));
    };
  });
  await trainingPage(page);
  await downloadMinshawi(page);
  await openTool(page, "استمع وردّد");
  await page.getByRole("combobox", { name: "القارئ" }).selectOption("minshawi");
  await expect(button(page, "ابدأ الاستماع")).toBeDisabled();
  await expect(button(page, "ابدأ الاستماع")).toBeEnabled();
  await expect(page.getByText("يحتاج الاستماع إلى اتصال بالإنترنت.")).toHaveCount(0);
  await button(page, "مهلة الترديد: أقل").click({ clickCount: 2 });
  await button(page, "ابدأ الاستماع").click();
  await expect(button(page, "ابدأ التسميع")).toBeVisible();
  expect(requests).toEqual([]);
});

test("listen and repeat still says it needs the network for an interrupted download", async ({
  page,
}) => {
  await trainingPage(page);
  // A download stopped before its first ayah leaves an empty cache behind.
  await page.evaluate(() => caches.open("aywabayan-audio-v1-minshawi"));
  await openTool(page, "استمع وردّد");
  await page.getByRole("combobox", { name: "القارئ" }).selectOption("minshawi");
  // The device is asked before the note may go: «ابدأ الاستماع» waits for its answer.
  await expect(button(page, "ابدأ الاستماع")).toBeEnabled();
  await expect(page.getByText("يحتاج الاستماع إلى اتصال بالإنترنت.")).toBeVisible();
});

test("listen and repeat takes its passage from the page, hides its words and steps back out", async ({
  page,
}) => {
  const requests: string[] = [];
  await page.route("https://everyayah.com/**", (route) => {
    requests.push(route.request().url().slice(-10));
    return route.fulfill({ contentType: "audio/wav", body: silentClip(32000) });
  });
  // Three ayahs of two words, on a line each.
  const ayahs = [1, 2, 3];
  await reader(page);
  await mushaf(page, {
    ...texts,
    catalog: () => catalog(3),
    page: (id) =>
      pageOf(id, {
        ayahs: ayahs.map((ayah) => ({
          surah: 1,
          ayah,
          key: 1000 + ayah,
          page: Number(id),
          text: "نص تجريبي",
          section: 1,
        })),
        lines: lines(1, 2, 3),
        words: ayahs.flatMap((ayah) =>
          [1, 2].map((word) => ({
            key: (1000 + ayah) * 1000 + word,
            surah: 1,
            ayah,
            word,
            line: ayah,
            text: `كلمة${ayah}${word}`,
            left: word === 1 ? 0.5 : 0.2,
            right: word === 1 ? 0.8 : 0.5,
          })),
        ),
        rects: ayahs.map((ayah) => ({ key: 1000 + ayah, line: ayah, left: 0, right: 1 })),
        markers: ayahs.map((ayah) => ({ key: 1000 + ayah, line: ayah, x: 0.1, y: 0.5 })),
      }),
  });
  await page.route("**/api/mushaf/page/3", (route) => route.abort());
  await enterPractice(page);
  await openTool(page, "استمع وردّد");
  const screen = page.getByRole("dialog", { name: "استمع وردّد" });
  // A page that did not load says so, and leaves the ones around it to be turned to.
  await screen.getByRole("button", { name: "الصفحة التالية", exact: true }).click();
  await screen.getByRole("button", { name: "الصفحة التالية", exact: true }).click();
  await expect(screen.getByRole("alert")).toBeVisible();
  await screen.getByRole("button", { name: "الصفحة السابقة", exact: true }).click();
  await expect(screen.getByRole("alert")).toHaveCount(0);
  await screen.getByRole("button", { name: "الصفحة السابقة", exact: true }).click();
  const from = screen.getByRole("slider", { name: "بداية المقطع" });
  const to = screen.getByRole("slider", { name: "نهاية المقطع" });
  await expect(to).toHaveAttribute("aria-valuetext", "الآية ٣");
  // The page glides back to the passage first: a trial waits until the handle stands still.
  await from.click({ trial: true });
  // Dragged from the first line to the second, and by the key that goes on in the text, as far as the other end.
  const start = await from.boundingBox();
  const line = await screen.locator(".mushaf-row").nth(1).boundingBox();
  if (!start || !line) throw new Error("The handle stands on the page");
  await page.mouse.move(start.x + start.width / 2, start.y + start.height / 2);
  await page.mouse.down();
  await page.mouse.move(line.x + line.width / 2, line.y + line.height / 2, { steps: 4 });
  await page.mouse.up();
  await expect(from).toHaveAttribute("aria-valuetext", "الآية ٢");
  await from.focus();
  await page.keyboard.press("ArrowLeft");
  await page.keyboard.press("ArrowLeft");
  await expect(from).toHaveAttribute("aria-valuetext", "الآية ٣");
  await page.keyboard.press("ArrowRight");
  await button(page, "كل آية: أقل").click();
  await button(page, "مهلة الترديد: أقل").click({ clickCount: 2 });
  await button(page, "ابدأ الاستماع").click();
  const state = screen.getByRole("status");
  // The recording that a skip interrupts is no failure.
  await button(page, "الآية التالية").click();
  await expect(state).toHaveText("استمع · نموذج: ٣ · المرة ١ من ٢");
  await expect(screen.getByText("كلمة31 كلمة32")).toBeAttached();
  await button(page, "الآية السابقة").click();
  // Its second time, the ayah has left the page and what a screen reader finds on it. The others are not heard.
  await expect(state).toHaveText("استمع · نموذج: ٢ · المرة ٢ من ٢");
  await button(page, "إيقاف مؤقت").click();
  await expect(state).toHaveText("متوقّف · نموذج: ٢ · المرة ٢ من ٢");
  await expect(screen.locator(".word-ink")).toHaveCount(4);
  await expect(screen.getByText(/كلمة/)).toHaveCount(0);
  // It goes on with what was loaded before the pause.
  const before = requests.length;
  await button(page, "تابع من بداية الآية").click();
  await expect(state).toHaveText("استمع · نموذج: ٢ · المرة ٢ من ٢");
  await button(page, "إيقاف مؤقت").click();
  expect(requests).toHaveLength(before);
  await page.keyboard.press("Escape");
  await expect(button(page, "ابدأ الاستماع")).toBeVisible();
  await expect(from).toHaveAttribute("aria-valuetext", "الآية ٢");
  await page.keyboard.press("Escape");
  await expect(screen).toHaveCount(0);
  await expect(button(page, "أدوات الحفظ")).toBeFocused();
  expect(requests[0]).toBe("001002.mp3");
  expect(requests).not.toContain("001001.mp3");
});

/** The first pages, a surah on each: what some of its ayahs say, by their numbers. */
const writtenPages = (page: Page, ...surahs: Record<number, string>[]) =>
  page.route("**/api/mushaf/page/*", (route) => {
    const id = new URL(route.request().url()).pathname.split("/").at(-1) ?? "";
    const surah = Number(id);
    const ayahs = Object.entries(surahs[surah - 1] ?? {}).map(([ayah, text]) => ({
      surah,
      ayah: Number(ayah),
      key: surah * 1000 + Number(ayah),
      page: surah,
      text,
      section: 1,
    }));
    return route.fulfill({ json: pageOf(id, { ayahs, lines: lines(), words: [], markers: [] }) });
  });

async function enterListening(page: Page) {
  await page.goto("/surah/1");
  await button(page, "الوضع: المصحف").click();
  await page.getByRole("menuitem", { name: "وضع الاستماع" }).click();
  await expect(button(page, "تشغيل التلاوة")).toBeVisible();
}

test("listening follows the selected reciter and resumes each station at its own ayah", async ({
  page,
}) => {
  await reader(page);
  await page.route("**/api/mushaf/catalog", (route) =>
    route.fulfill({
      json: {
        surahs: [
          { surah: 1, name: "الأولى", page: 1, end: 1, count: 7 },
          { surah: 2, name: "الثانية", page: 2, end: 2, count: 286 },
        ],
        juz: [],
        quarters: [],
        books: [],
      },
    }),
  );
  await writtenPages(page, { 1: "أولى", 7: "الأخيرة" }, { 1: "افتتاح", 2: "محفوظة" });
  const urls: string[] = [];
  await page.route("https://everyayah.com/**", (route) => {
    const url = route.request().url();
    urls.push(url);
    return route.fulfill(silence(url.endsWith("/001007.mp3") ? 1200 : 80000));
  });
  await enterListening(page);
  const slider = page.getByRole("slider", { name: "انتقل إلى آية" });
  await slider.press("End");
  await expect(page.locator(".listen-text[aria-current]").getByText("الأخيرة")).toBeVisible();
  await button(page, "مؤقّت النوم").click();
  await button(page, "نهاية السورة").click();
  await button(page, "تشغيل التلاوة").click();
  await expect(slider).toHaveValue("1");
  await expect(button(page, "تشغيل التلاوة")).toBeVisible();
  expect(urls).toHaveLength(1);
  await page
    .getByRole("radiogroup", { name: "مرّر واضغط على سورة للاستماع" })
    .getByText("الثانية")
    .click();
  await button(page, "الآية التالية").click();
  await expect(page.locator(".listen-text[aria-current]").getByText("محفوظة")).toBeVisible();
  await page.getByRole("button", { name: /^القارئ / }).click();
  // His California recording shows the same name, with a tag after it.
  const alafasy = page.getByRole("radio", { name: /^مشاري راشد العفاسي تُبثّ/ });
  await page.locator("label").filter({ has: alafasy }).click();
  await expect(alafasy).toHaveCount(0);
  await expect.poll(() => urls).toContain("https://everyayah.com/data/Alafasy_128kbps/002002.mp3");
  await expect(slider).toHaveValue("2");
  await page
    .getByRole("radiogroup", { name: "مرّر واضغط على سورة للاستماع" })
    .getByText("الأولى")
    .click();
  await slider.press("End");
  await expect(page.getByRole("heading", { name: "سورة الثانية" })).toBeVisible();
  await expect(slider).toHaveValue("2");
  await expect(page.locator('[data-playing="true"]')).toBeVisible();
  await button(page, "إيقاف مؤقّت").click();
  await enterListening(page);
  await expect(slider).toHaveValue("2");
  await expect(
    page.getByRole("button", { name: "القارئ مشاري راشد العفاسي", exact: true }),
  ).toBeVisible();
  await page.keyboard.press("Escape");
  await expect(button(page, "الوضع: المصحف")).toBeVisible();
});

test("an offline download in a tab older than the site keeps all the code of the new one", async ({
  page,
}) => {
  await page.addInitScript(() => localStorage.setItem("reader-tour", "1"));
  await reader(page);
  await page.route(/\/api\/mushaf\/(lookup|texts\/.+|fonts\/.+)$/, (route) =>
    route.fulfill({ body: "" }),
  );
  // The code comes before the pages, whose 150 MB this test does without: the download stops at the first ones.
  let pages = 0;
  await page.route("**/api/mushaf/print/*", (route) => {
    pages++;
    return route.fulfill({ status: 404 });
  });
  await page.goto("/");
  await button(page, "الإعدادات").click();
  await button(page, "القراءة والصفحات").click();
  // The site changes under the open tab: its page names other files, and so do those files. The tab goes on with its
  // own, of which the server has nothing left to give.
  await page.route(/\/$|\/_next\/static\/chunks\//, async (route) => {
    const url = route.request().url();
    if (url.includes("/chunks/") && !url.includes("/new-"))
      return route.request().resourceType() === "fetch"
        ? route.fulfill({ status: 404 })
        : route.fallback();
    // The server closes a connection that was idle for a moment, now and then just as this uses it again.
    const response = await route.fetch({ url: url.replace("/new-", "/"), maxRetries: 3 });
    const code = await response.text();
    await route.fulfill({
      response,
      body: code.replaceAll("static/chunks/", "static/chunks/new-"),
    });
  });
  await page.getByRole("button", { name: "تنزيل المصحف للقراءة دون اتصال" }).click();
  await expect(page.getByText("تعذّر التنزيل")).toBeVisible();
  expect(pages).toBeGreaterThan(0);
  const missing = await page.evaluate(
    async (texts) => {
      const cache = await caches.open("aywabayan-reader-v1");
      const files = (await cache.keys()).filter(({ url }) => url.includes("/chunks/new-"));
      const code = await Promise.all(files.map(async (file) => (await cache.match(file))?.text()));
      return texts.filter((text) => !code.some((file) => file?.includes(text)));
    },
    // The messages, by one that no first screen shows, and the worker that searches the downloaded tafsirs, whose files
    // only another feature's name.
    ["تعذّر التنزيل", "/tafsir-search/dictionary"],
  );
  expect(missing).toEqual([]);
});

/** Simulates an already installed reader. */
async function installReader(page: Page) {
  await page.evaluate(async () => {
    const cache = await caches.open("aywabayan-reader-v1");
    await cache.put("/", new Response("installed", { headers: { "X-Aywabayan-Shell": "16" } }));
  });
}

test("a saved recording plays offline and can be removed", async ({ page }) => {
  await reader(page);
  await page.route("https://everyayah.com/**", (route) => route.fulfill(silence(32000)));
  await enterListening(page);
  await installReader(page);
  // This catalog deliberately has just one recording.
  await button(page, "التنزيلات").click();
  await button(page, "تنزيل تلاوة محمود خليل الحصري").click();
  await expect(page.getByText("متاحة دون اتصال")).toBeVisible();
  await button(page, "إغلاق").click();
  await page.unroute("https://everyayah.com/**");
  await page.context().setOffline(true);
  await button(page, "تشغيل التلاوة").click();
  await expect(page.locator('[data-playing="true"]')).toBeVisible();
  await button(page, "إيقاف مؤقّت").click();
  await button(page, "التنزيلات").click();
  await button(page, "حذف تلاوة محمود خليل الحصري").click();
  await button(page, "حذف التنزيل").click();
  await expect(button(page, "تنزيل تلاوة محمود خليل الحصري")).toBeVisible();
});

test("one surah downloads from the list, plays offline and is deleted", async ({ page }) => {
  await reader(page);
  await page.route("**/api/mushaf/catalog", (route) =>
    route.fulfill({
      json: {
        surahs: [
          { surah: 1, page: 1, name: "الأولى", count: 2 },
          { surah: 2, page: 2, name: "الثانية", count: 2 },
        ],
        juz: [],
        quarters: [],
        books: [],
      },
    }),
  );
  const fetched: string[] = [];
  await page.route("https://everyayah.com/**", (route) => {
    fetched.push(new URL(route.request().url()).pathname.slice(-10));
    return route.fulfill(silence(32000));
  });
  await enterListening(page);
  await installReader(page);
  await button(page, "قائمة السور").click();
  await button(page, "تنزيل سورة الثانية").click();
  await expect(button(page, "حذف سورة الثانية من جهازك")).toBeVisible();
  await expect(button(page, "تنزيل سورة الأولى")).toBeVisible();
  expect(fetched.sort()).toEqual(["002001.mp3", "002002.mp3"]);
  await page.unroute("https://everyayah.com/**");
  await page.context().setOffline(true);
  // The row plays it, the button beside it does not.
  await page.getByRole("button", { name: /^الثانية / }).click();
  await expect(page.locator('[data-playing="true"]')).toBeVisible();
  await button(page, "إيقاف مؤقّت").click();

  // The same surah in «اختيار سور», where the row is the button and asks before it deletes.
  await button(page, "التنزيلات").click();
  await expect(page.getByText("سورة واحدة على جهازك")).toBeVisible();
  await button(page, "اختيار سور بصوت محمود خليل الحصري").click();
  await page.getByRole("button", { name: /حذف سورة الثانية من جهازك$/ }).click();
  await button(page, "حذف التنزيل").click();
  await expect(page.getByRole("button", { name: /تنزيل سورة الثانية$/ })).toBeVisible();
  await page.keyboard.press("Escape");
  await expect(button(page, "تنزيل تلاوة محمود خليل الحصري")).toBeVisible();
});

test("a deadline waits for the end of the ayah and recent clips survive losing the network", async ({
  page,
}) => {
  await reader(page);
  const start = new Date("2026-03-12T08:00:00Z");
  await page.clock.setFixedTime(start);
  await page.route("**/api/mushaf/catalog", (route) =>
    route.fulfill({
      json: {
        surahs: [{ surah: 1, page: 1, end: 1, name: "نموذج", count: 7 }],
        juz: [],
        quarters: [],
        books: [],
      },
    }),
  );
  await writtenPages(page, { 1: "البداية", 2: "الثانية" });
  await page.route("https://everyayah.com/**", (route) => route.fulfill(silence(16000)));
  await enterListening(page);
  await button(page, "مؤقّت النوم").click();
  await button(page, "ربع ساعة").click();
  await button(page, "تشغيل التلاوة").click();
  const playing = page.locator('[data-playing="true"]');
  await expect(playing).toBeVisible();
  await page.clock.setFixedTime(new Date(start.getTime() + 16 * 60000));
  await expect(playing).toBeVisible();
  await expect(page.locator(".listen-text[aria-current]")).toContainText("الثانية");
  await expect(button(page, "تشغيل التلاوة")).toBeVisible();
  await button(page, "الآية السابقة").click();
  await page.unroute("https://everyayah.com/**");
  await page.context().setOffline(true);
  await button(page, "تشغيل التلاوة").click();
  await expect(playing).toBeVisible();
});

test("the chrome offers six modes, the display sheet and the automatic scroll", async ({
  page,
}) => {
  await reader(page);
  await page.goto("/#page-1");
  await button(page, "الوضع: المصحف").click();
  await expect(page.getByRole("menuitem")).toHaveCount(6);
  await page.getByRole("menuitem", { name: "المصحف النصي" }).click();
  await expect(page.getByText("نص تجريبي").first()).toBeVisible();
  await button(page, "الوضع: المصحف النصي").click();
  await page.getByRole("menuitem", { name: "المصحف المجوّد" }).click();
  await button(page, "العرض").click();
  await expect(page.getByRole("radio", { name: "عمودية" })).toBeChecked();
  await page.getByRole("radio", { name: "أفقية" }).click();
  await expect.poll(() => page.evaluate(() => localStorage.getItem("reader-vertical"))).toBe("0");
  await page.keyboard.press("Escape");
  await expect(page.getByRole("dialog")).toHaveCount(0);
  await button(page, "التمرير التلقائي").click();
  await expect(page.locator("[data-continuous] .mushaf")).toHaveCount(2);
  await button(page, "أسرع").click();
  await expect
    .poll(() => page.evaluate(() => localStorage.getItem("reader-autoSpeed")))
    .toBe("1.5");
  await button(page, "إنهاء التمرير التلقائي").click();
  await expect(button(page, "استماع")).toBeVisible();
});

test("without the code of the turning pages the page stays, alone, and still turns", async ({
  page,
}) => {
  await reader(page);
  await page.goto("/#page-1");
  await button(page, "العرض").click();
  await expect(page.getByRole("dialog", { name: "العرض" })).toBeVisible();
  // The connection is lost, or a deployment has taken the old files away, before they were ever needed.
  await page.route("**/_next/static/**", (route) => route.abort());
  await page.getByRole("radio", { name: "أفقية" }).click();
  await page.keyboard.press("Escape");
  await expect(page.locator("[data-continuous]")).toHaveCount(0);
  await expect(page.locator("[data-page='1'] .ink")).toBeVisible();
  await page.keyboard.press("ArrowLeft");
  await expect(page.locator("[data-page='2'] .ink")).toBeVisible();
});

test("the reader goes on while the code of a sheet is on its way, and the sheet opens with it", async ({
  page,
}) => {
  await reader(page);
  const chunks = await holdChunks(page);
  await page.goto("/#page-1");
  await expect(button(page, "الفهرس")).toBeVisible();
  chunks.start();
  await button(page, "الفهرس").click();
  await expect.poll(() => chunks.held.length).toBeGreaterThan(0);
  await expect(coming(page)).toHaveCount(1);
  // The page still answers: a tap on it hides the bars.
  await page
    .getByRole("button", { name: "إظهار الأدوات أو إخفاؤها" })
    .first()
    .click({ position: { x: 5, y: 60 } });
  for (const bar of await page.locator(".reader-side").all())
    await expect(bar).toHaveAttribute("inert");
  chunks.release();
  await expect(page.getByRole("dialog", { name: "الفهرس" })).toBeVisible();
  await expect(coming(page)).toHaveCount(0);
});

test("a sheet asked for before a note was opened never takes the place of what is written in it", async ({
  page,
}) => {
  await reader(page);
  const chunks = await holdChunks(page);
  // A phone, where the sheets are modal and say it by themselves.
  await page.setViewportSize({ width: 390, height: 844 });
  await page.goto("/#page-1");
  // The sheet of the ayah loads now, with the editor of its note: only the tafsirs wait below.
  await page.locator("[data-page='1'] [data-ayah]").click();
  await expect(button(page, "إضافة ملاحظة")).toBeVisible();
  chunks.start();
  await page.getByRole("button", { name: /^تفسير الآية/ }).click();
  await expect.poll(() => chunks.held.length).toBeGreaterThan(0);
  // Said in the sheet: it hides the rest of the page from a screen reader.
  await expect(coming(page.getByRole("dialog"))).toHaveCount(1);
  await button(page, "إضافة ملاحظة").click();
  await page.locator("textarea").fill("ملاحظة للاختبار");
  // Dropped while its code is still held.
  await expect(coming(page)).toHaveCount(0);
  chunks.release();
  await button(page, "حفظ").click();
  await expect(button(page, "تعديل الملاحظة")).toBeVisible();
});

test("a sheet says that what was asked for from it is on its way, beside something else or in its place", async ({
  page,
}) => {
  await reader(page);
  const chunks = await holdChunks(page);
  // A phone, where the sheets are modal and say it by themselves.
  await page.setViewportSize({ width: 390, height: 844 });
  await page.goto("/#page-1");
  const sheet = page.getByRole("dialog");
  // Settings and the sheet of the ayah are here before anything is held.
  await button(page, "الإعدادات").click();
  await sheet.getByRole("button", { name: "إغلاق", exact: true }).click();
  const ayah = page.locator("[data-page='1'] [data-ayah]");
  await ayah.click();
  chunks.start();
  await button(page, "استمع من هنا").click();
  await expect(coming(page)).toHaveCount(1);
  await ayah.click();
  await sheet.getByRole("button", { name: /^تفسير الآية/ }).click();
  await expect(coming(sheet)).toHaveCount(1);
  await sheet.getByRole("button", { name: "إغلاق", exact: true }).click();
  // The reciter to choose takes the place of the recitation that still waits for its player.
  await button(page, "الإعدادات").click();
  await sheet.getByRole("textbox").fill("القارئ");
  await sheet.getByRole("button", { name: /^القارئ/ }).click();
  await expect(coming(sheet)).toHaveCount(1);
});

test("the panel of a word opens while its page is in the window, not once the reader has scrolled it away", async ({
  page,
}) => {
  await reader(page);
  const chunks = await holdChunks(page);
  const far = await hold(page, 50);
  await page.goto("/#page-1");
  await expect(button(page, "الفهرس")).toBeVisible();
  chunks.start();
  await page.locator("[data-page='1'] [data-word]").click();
  const scroll = () =>
    page.locator("[data-continuous]").evaluate((el) => el.scrollBy(0, el.clientHeight * 0.6));
  // The next page is the one being read by now, with the end of this one above it.
  await scroll();
  await sliderAt(page, "٢");
  await expect(coming(page)).toHaveCount(1);
  await scroll();
  await expect(coming(page)).toHaveCount(0);
  // One asked for while another page is on its way goes along to that page, until the reader has left it too.
  await page.evaluate(() => {
    location.hash = "page-50";
  });
  // Pressed before the reader has heard of the page, the word would be dropped for it.
  await expect.poll(() => far.asked()).toBe(1);
  await page.locator("[data-page='2'] [data-word]").click();
  far.release();
  // Scrolled before the page is there, the reader would be half a page past it, not a whole one.
  await expect(page.locator("[data-continuous] [data-page='50']")).toBeInViewport();
  await expect(coming(page)).toHaveCount(1);
  await scroll();
  await scroll();
  await expect(coming(page)).toHaveCount(0);
  chunks.release();
  await page.locator("[data-page='51'] [data-word]").click();
  await expect(page.getByRole("dialog")).toHaveCount(1);
});

test.describe("on a phone", () => {
  test.use({ hasTouch: true, isMobile: true, viewport: { width: 390, height: 844 } });

  /**
   * Opens the reader on a clock that stands still but for the moments until [shown] is there. What the page does by
   * itself a second or three later then waits for the test, however slow the machine.
   */
  async function openStill(page: Page, shown: Locator) {
    const time = new Date("2026-03-12T08:00:00Z");
    await page.clock.install({ time });
    await page.clock.pauseAt(new Date(time.getTime() + 1000));
    await page.goto("/#page-1");
    await expect
      .poll(
        async () => {
          await page.clock.runFor(20);
          return shown.isVisible();
        },
        { intervals: [50] },
      )
      .toBe(true);
  }

  test("the bars, which leave by themselves, stay for the menu of the modes and for its code", async ({
    page,
  }) => {
    await reader(page);
    const chunks = await holdChunks(page);
    const mode = button(page, "المصحف");
    await openStill(page, mode);
    chunks.start();
    await mode.tap();
    await expect.poll(() => chunks.held.length).toBeGreaterThan(0);
    // Past the moment at which the bars leave a page that was only opened.
    await page.clock.runFor(5000);
    chunks.release();
    await expect(page.getByRole("menu")).toBeVisible();
    await page.clock.runFor(5000);
    await page.getByRole("menuitem", { name: "المصحف المجوّد" }).tap();
    await expect(button(page, "المصحف المجوّد")).toBeVisible();
  });

  test("the bars, which leave by themselves, stay for the tools opened in them", async ({
    page,
  }) => {
    await reader(page);
    const tools = toolsButton(page);
    await openStill(page, tools);
    await tools.tap();
    const scroll = button(page, "التمرير التلقائي");
    await expect(scroll).toBeVisible();
    await page.clock.runFor(5000);
    // Closed, they leave the bars to the reader too, who may be reaching for another button.
    await tools.tap();
    await expect(scroll).toHaveCount(0);
    await page.clock.runFor(5000);
    await tools.tap();
    await expect(scroll).toBeVisible();
  });

  test("the pages around the first one leave the connection to what is tapped", async ({
    page,
  }) => {
    await reader(page);
    const chunks = await holdChunks(page);
    const around: string[] = [];
    await page.route(/\/api\/mushaf\/page\/[23]$/, (route) => {
      around.push(route.request().url());
      return route.fallback();
    });
    // The font of the ayah numbers, for which they wait as well, but not for long.
    await page.route("**/api/mushaf/fonts/**", () => {});
    await openStill(page, button(page, "الفهرس"));
    chunks.start();
    await button(page, "الفهرس").tap();
    await expect.poll(() => chunks.held.length).toBeGreaterThan(0);
    await page.clock.runFor(5000);
    // Answered after whatever was asked for until now.
    await page.evaluate(() => fetch("/api/mushaf/page/9").then((answer) => answer.text()));
    expect(around).toEqual([]);
    chunks.release();
    await expect(page.getByRole("dialog", { name: "الفهرس" })).toBeVisible();
    await expect.poll(() => around.length).toBe(2);
  });
});

for (const [motion, vertical] of [
  ["scroll", "1"],
  ["turn", "0"],
])
  test(`the page to go on to has the connection before the others around, where the pages ${motion}`, async ({
    page,
  }) => {
    await page.addInitScript((value) => localStorage.setItem("reader-vertical", value), vertical);
    await page.setViewportSize({ width: 390, height: 844 });
    await reader(page);
    // Pages that have to do without their fonts do not wait for each other.
    await page.route("**/api/tajweed/1", (route) => route.fulfill({ body: pageFontIndex }));
    await page.route("https://verses.quran.foundation/**", (route) =>
      route.fulfill({
        contentType: "font/ttf",
        headers: { "Access-Control-Allow-Origin": "*" },
        body: pageFont,
      }),
    );
    const asked: number[] = [];
    page.on("request", (request) => {
      const number = /\/api\/mushaf\/page\/(\d+)$/.exec(request.url())?.[1];
      if (number) asked.push(Number(number));
    });
    const next = await hold(page, 6);
    const behind = await hold(page, 11);
    await page.goto("/page/5");
    await expect.poll(() => asked).toEqual([5, 6]);
    next.release();
    // The one behind, then the one after the next.
    await expect.poll(() => asked.slice(0, 4)).toEqual([5, 6, 4, 7]);

    // A reader who came back a page goes on that way. The last of this visit is asked for by then, or it would count as
    // one of the next.
    await expect.poll(() => asked).toEqual([5, 6, 4, 7, ...(motion === "turn" ? [3] : [])]);
    asked.length = 0;
    await page.goto("/page/13");
    await expect.poll(() => asked.slice(0, 4)).toEqual([13, 14, 12, 15]);
    if (motion === "turn") await page.keyboard.press("ArrowRight");
    else
      await page.locator("[data-continuous]").evaluate((pages) => {
        const slot = pages.querySelector<HTMLElement>(".continuous-slot")?.offsetHeight ?? 0;
        pages.scrollBy({ top: -slot, behavior: "instant" });
      });
    // The turning pages have asked for page 11 already: the one page they still need does not wait for it.
    const now = motion === "turn" ? [11, 10] : [11];
    await expect.poll(() => asked.slice(4)).toEqual(now);
    await expect(page.locator(".reader-stage [data-page='12']")).toBeInViewport();
    expect(asked.slice(4)).toEqual(now);
    behind.release();
    await expect.poll(() => asked.includes(10)).toBe(true);

    // One who turns before the next page is there has the one after it next, not the one they leave behind.
    const awaited = await hold(page, 9);
    await page.goto("/page/8");
    await expect.poll(() => awaited.asked()).toBe(1);
    asked.length = 0;
    await page.keyboard.press("ArrowLeft");
    awaited.release();
    await expect(page.locator(".reader-stage [data-page='9']")).toBeInViewport();
    await expect.poll(() => asked[0]).toBe(10);
  });

for (const [browser, popovers] of [
  ["", true],
  [" in Safari 16, which has no popovers", false],
] as const) {
  test(`a sheet whose code does not come leaves the reader as it was, and opens at a later tap${browser}`, async ({
    page,
  }) => {
    await reader(page);
    await savesData(page);
    if (!popovers)
      await page.addInitScript(() => {
        const { setAttribute } = Element.prototype;
        Element.prototype.setAttribute = function (name, value) {
          if (name !== "popover") setAttribute.call(this, name, value);
        };
        Reflect.deleteProperty(HTMLElement.prototype, "showPopover");
        Reflect.deleteProperty(HTMLElement.prototype, "hidePopover");
      });
    let online = true;
    await page.route("**/_next/static/chunks/**", (route) =>
      online ? route.continue() : route.abort("internetdisconnected"),
    );
    await page.goto("/#page-1");
    await expect(button(page, "العرض")).toBeVisible();
    online = false;
    await button(page, "العرض").click();
    await expect(page.getByText(/تعذّر الفتح/)).toBeVisible();
    await expect(page.locator("[data-page='1'] .ink")).toBeVisible();
    online = true;
    await button(page, "العرض").click();
    await expect(page.getByRole("dialog", { name: "العرض" })).toBeVisible();
  });
}

test("a recitation started before the bars have come has its dock, and the bars come later", async ({
  page,
}) => {
  await reader(page);
  await page.route("https://everyayah.com/**", (route) => route.fulfill(silence(80000)));
  await page.addInitScript(() => localStorage.setItem("reader-tour", "1"));
  const failures: string[] = [];
  page.on("pageerror", (error) => failures.push(error.message));
  // What the bars wait for with a mouse (chrome-parts.ts), known by a class only the tooltips draw.
  let lost = 0;
  let online = false;
  await page.route("**/_next/static/**/*.js", async (route) => {
    const response = await route.fetch({ maxRetries: 3 });
    if (online || !(await response.text()).includes("chrome-tooltip"))
      return route.fulfill({ response });
    lost++;
    return route.abort();
  });
  await page.goto("/#page-1");
  await page.locator("[data-page='1'] [data-ayah]").click();
  await button(page, "استمع من هنا").click();
  await expect(button(page, "إنهاء التلاوة")).toBeVisible();
  expect(lost).toBeGreaterThan(0);
  await expect(button(page, "الفهرس")).toHaveCount(0);
  // A tap on the page asks for the bars; it does not hide what has not come.
  await page
    .getByRole("button", { name: "إظهار الأدوات أو إخفاؤها" })
    .first()
    .click({ position: { x: 5, y: 60 } });
  await button(page, "التكرار والسرعة").click();
  await page.getByRole("button", { name: /^سرعة التلاوة/ }).click();
  online = true;
  // Asked for again by themselves (split.ts), a few seconds apart.
  const bars = page.locator(".reader-side");
  await expect(bars).toHaveCount(2);
  for (const bar of await bars.all()) await expect(bar).not.toHaveAttribute("inert");
  // The dock is still the one that was there, with the sheet opened from it.
  await expect(page.getByRole("dialog", { name: "سرعة التلاوة" })).toBeVisible();
  expect(failures).toEqual([]);
});

test("a word's own recording pauses the recitation instead of talking over it", async ({
  page,
}) => {
  await reader(page);
  for (const host of ["https://everyayah.com/**", "https://resources.surahpedia.com/**"])
    await page.route(host, (route) => route.fulfill(silence(80000)));
  await page.goto("/#page-1");
  await button(page, "استماع").click();
  await expect(button(page, "إيقاف التلاوة مؤقّتًا")).toBeVisible();
  await page.locator("[data-page='1'] [data-word]").click();
  await button(page, "استماع إلى الكلمة").click();
  await expect(button(page, "إيقاف")).toBeVisible();
  await page.keyboard.press("Escape");
  await expect(button(page, "متابعة التلاوة")).toBeVisible();
});

test("a word's recording played while the player loads keeps the recitation from starting", async ({
  page,
}) => {
  await reader(page);
  const recitation = await watchRecitation(page);
  const recitations: string[] = [];
  await page.route("https://everyayah.com/**", (route) => {
    recitations.push(route.request().url());
    return route.fulfill(silence(80000));
  });
  await page.route("https://resources.surahpedia.com/**", (route) => route.fulfill(silence(80000)));
  // From «استماع» on, the code of every feature waits, the player's included, until it is released.
  const chunks = await holdChunks(page);
  await page.goto("/#page-1");
  // The word's sheet loads now, so only the player waits below.
  await page.locator("[data-page='1'] [data-word]").click();
  await expect(button(page, "استماع إلى الكلمة")).toBeVisible();
  await page.keyboard.press("Escape");
  chunks.start();
  await button(page, "استماع").click();
  await expect.poll(() => chunks.held.length).toBeGreaterThan(0);
  await page.locator("[data-page='1'] [data-word]").click();
  await button(page, "استماع إلى الكلمة").click();
  await expect(button(page, "إيقاف")).toBeVisible();
  chunks.release();
  // The player arrived, and the «استماع» that waited for it has been dropped.
  await expect.poll(recitation.made).toBe(true);
  expect(await recitation.started()).toBe(false);
  expect(recitations).toEqual([]);
  await expect(button(page, "إنهاء التلاوة")).toHaveCount(0);
});

/** The filter and the order reach the list, and a filter goes with its last note instead of leaving an empty list. */
test("the notes are filtered and ordered, and a filter goes with its last note", async ({
  page,
}) => {
  await reader(page);
  await page.addInitScript(() => {
    if (localStorage.getItem("aywabayan.saved")) return;
    const saved = [
      { page: 2, key: 1002, at: 3, note: "على الآية الثانية" },
      { page: 1, key: 1001, at: 2, book: 1, note: "على التفسير" },
      { page: 1, key: 1001, at: 1, note: "على الآية الأولى" },
    ];
    localStorage.setItem("aywabayan.saved", JSON.stringify(saved));
  });
  await page.goto("/#page-1");
  await button(page, "الفهرس").click();
  await button(page, "الملاحظات").click();
  const notes = page.locator(".note-text");
  await expect(notes).toHaveText(["على الآية الثانية", "على التفسير", "على الآية الأولى"]);
  await button(page, "ترتيب الملاحظات: الأحدث أولًا").click();
  await page.getByRole("menuitemradio", { name: "ترتيب المصحف" }).click();
  await expect(notes).toHaveText(["على التفسير", "على الآية الأولى", "على الآية الثانية"]);
  // The other list and back: the order is still the chosen one.
  await button(page, "التظليلات").click();
  await expect(notes.first()).toBeHidden();
  await button(page, "الملاحظات").click();
  await expect(button(page, "ترتيب الملاحظات: ترتيب المصحف")).toBeVisible();
  await button(page, "التفاسير").click();
  await expect(notes).toHaveText(["على التفسير"]);
  await button(page, "تعديل الملاحظة").click();
  await button(page, "حذف الملاحظة").click();
  await button(page, "حذف الملاحظة").click();
  await expect(notes).toHaveText(["على الآية الأولى", "على الآية الثانية"]);
  await expect(button(page, "التفاسير")).toHaveCount(0);
});
