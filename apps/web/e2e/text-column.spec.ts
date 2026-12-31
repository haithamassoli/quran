import { expect, type Page, test } from "@playwright/test";
import { catalog, hold, lines, mushaf, pageOf } from "./reader";

// The text mushaf's vertical direction, one column of all the pages, and its presses, on synthetic pages: CI has no
// data pack. Every page has two ayahs of its own, about a phone's window of text.
const words = (page: number, ayah: number) =>
  Array.from({ length: 60 }, (_, i) => (i ? "كلمة" : `نص${page}-${ayah}`));
async function reader(page: Page, stored: Record<string, string> = {}) {
  await page.addInitScript((extra) => {
    const values = {
      "reader-tour": "1",
      "reader-mode": "text",
      "reader-tip-text": "1",
      "reader-tip-study": "1",
      ...extra,
    };
    for (const [key, value] of Object.entries(values)) localStorage.setItem(key, value);
  }, stored);
  await mushaf(page, {
    catalog: () => catalog(2),
    page: (id) => {
      const number = Number(id);
      const surah = 1 + Math.floor((number - 1) / 400);
      const first = ((number - 1) % 400) * 2 + 1;
      const ayahs = [first, first + 1].map((ayah) => ({
        surah,
        ayah,
        key: surah * 1000 + ayah,
        page: number,
        text: words(number, ayah - first + 1).join(" "),
        section: 1,
      }));
      return pageOf(id, {
        surahs: [surah],
        ayahs,
        lines: lines(),
        words: ayahs.flatMap(({ key, ayah, text }) =>
          text.split(" ").map((word, i) => ({
            key: key * 1000 + i + 1,
            surah,
            ayah,
            word: i + 1,
            line: 1,
            text: word,
            left: 0,
            right: 0.1,
          })),
        ),
        markers: [],
      });
    },
    tafsir: (_, id) => {
      const first = ((Number(id) - 1) % 400) * 2 + 1;
      return { [1000 + first]: `تفسير الآية ${first}`, [1001 + first]: `تفسير الآية ${first + 1}` };
    },
  });
}
const button = (page: Page, name: string) => page.getByRole("button", { name, exact: true });
const pageText = (page: Page, number: number) =>
  page.locator(`.text-column [data-page="${number}"]`);
/** How far below the top of the window page [number] starts. */
const start = (page: Page, number: number) =>
  pageText(page, number).evaluate((el) => Math.round(el.getBoundingClientRect().top));
/** How far ayah [key] starts below the top of the text, clear of the bar. */
const below = (page: Page, key: number) =>
  page.evaluate((ayah) => {
    const scroller = document.querySelector(".text-pane") ?? document.querySelector(".reader-text");
    const row = document.querySelector(`.text-column [data-row="${ayah}"]`);
    if (!scroller || !row) throw new Error("No text");
    const top =
      scroller.getBoundingClientRect().top +
      Number.parseFloat(getComputedStyle(scroller).paddingTop);
    return Math.abs(row.getBoundingClientRect().top - top);
  }, key);
const pagesDrawn = (page: Page) =>
  page
    .locator(".text-column [data-page]")
    .evaluateAll((pages) => pages.map((el) => Number((el as HTMLElement).dataset.page)));

for (const [mode, name] of [
  ["text", "المصحف النصي"],
  ["tafsir", "وضع التفسير"],
] as const)
  test(`${mode} on a phone asks for nothing that draws the page, until the mushaf is chosen`, async ({
    page,
  }) => {
    await page.setViewportSize({ width: 390, height: 844 });
    await page.route("https://verses.quran.foundation/**", (route) => route.abort());
    const asked: string[] = [];
    page.on("request", (request) => asked.push(request.url()));
    const drawing = () => asked.filter((url) => /\/p3\.ttf|\/lines\/3\//.test(url)).length;
    await reader(page, { "reader-mode": mode });
    await page.goto("/page/3");
    await expect(page.getByText("نص3-1").first()).toBeVisible();
    // The tafsir the first script asked for is the one that shows (boot.tsx).
    if (mode === "tafsir") {
      await expect(page.getByText("تفسير الآية ٥")).toBeVisible();
      expect(asked.filter((url) => url.endsWith("/tafsir/1/3"))).toHaveLength(1);
    }
    expect(drawing()).toBe(0);

    await button(page, name).click();
    await page.getByRole("menuitem", { name: "المصحف", exact: true }).click();
    await expect(
      page.getByRole("article", { name: "الصفحة ٣" }).locator("[data-word]").first(),
    ).toBeVisible();
    expect(drawing()).toBeGreaterThan(0);
  });

for (const { mode, stored, next, shown } of [
  {
    mode: "the tafsir mode",
    stored: { "reader-mode": "tafsir" },
    next: ["/api/mushaf/page/4", "/api/mushaf/tafsir/1/4"],
    shown: ["تفسير الآية ٥", "تفسير الآية ٧"],
  },
  {
    mode: "a page of text",
    stored: { "reader-vertical": "0" },
    next: ["/api/mushaf/page/4"],
    shown: ["نص3-1", "نص4-1"],
  },
])
  test(`${mode} asks for the next page ahead, and at the turn again for what did not come`, async ({
    page,
  }) => {
    await page.setViewportSize({ width: 390, height: 844 });
    await reader(page, stored);
    let offline = true;
    const asked: string[] = [];
    await page.route(/\/api\/mushaf\/(page|tafsir\/1)\/4$/, (route) => {
      asked.push(new URL(route.request().url()).pathname);
      return offline ? route.abort("internetdisconnected") : route.fallback();
    });
    await page.goto("/page/3");
    await expect.poll(() => asked).toEqual(next);
    await expect(page.getByText(shown[0] ?? "")).toBeVisible();
    await expect(button(page, "إعادة المحاولة")).toHaveCount(0);

    offline = false;
    await page.keyboard.press("ArrowLeft");
    await expect(page.getByText(shown[1] ?? "")).toBeVisible();
    expect(asked).toEqual([...next, ...next]);
  });

test("the column goes on from page to page both ways, and a page asked for opens at its top", async ({
  page,
}) => {
  await page.setViewportSize({ width: 390, height: 844 });
  await reader(page);
  await page.goto("/#page-50");
  // The pages above have joined, and the page asked for is still at the top, under the bar.
  await expect.poll(() => pagesDrawn(page)).toEqual([48, 49, 50, 51, 52, 53]);
  expect(await start(page, 50)).toBe(56);
  await expect(pageText(page, 50).getByText("الصفحة ٥٠")).toBeVisible();

  await page.mouse.move(200, 400);
  // By default each try after the third waits a second, and these two dozen would take most of the test's thirty.
  const wheel = { intervals: [250] };
  // On past the pages that were drawn at first, then back above them.
  await expect(async () => {
    await page.mouse.wheel(0, 600);
    await expect(pageText(page, 56)).toBeInViewport({ timeout: 50 });
  }).toPass(wheel);
  await expect(page).toHaveURL(/\/page\/5[56](\?|$)/);
  await expect(async () => {
    await page.mouse.wheel(0, -600);
    await expect(pageText(page, 45)).toBeInViewport({ timeout: 50 });
  }).toPass(wheel);
  await expect(page).toHaveURL(/\/page\/4[56](\?|$)/);
  // Only the pages around the one being read are kept, and leaving takes no line from under the reader's eyes.
  await expect.poll(async () => (await pagesDrawn(page)).length).toBeLessThanOrEqual(6);
  await expect(pageText(page, 45)).toBeInViewport();

  await page.keyboard.press("Home");
  await expect(page).toHaveURL(/\/page\/1(\?|$)/);
  await expect.poll(() => pagesDrawn(page)).toEqual([1, 2, 3, 4]);
  await page.keyboard.press("ArrowLeft");
  await expect(page).toHaveURL(/\/page\/2(\?|$)/);
  await expect.poll(() => pagesDrawn(page)).toEqual([1, 2, 3, 4, 5]);
  expect(await start(page, 2)).toBe(56);
});

test("a page that does not come leaves the text above it and a way to ask again", async ({
  page,
}) => {
  await page.setViewportSize({ width: 390, height: 844 });
  await reader(page);
  let offline = true;
  await page.route("**/api/mushaf/page/52", (route) =>
    offline ? route.abort("internetdisconnected") : route.fallback(),
  );
  await page.goto("/#page-50");
  await expect.poll(() => pagesDrawn(page)).toEqual([50, 51]);
  await expect(button(page, "إعادة المحاولة")).toBeAttached();
  offline = false;
  const bars = page.locator(".reader-top");
  const hidden = await bars.evaluate((el: HTMLElement) => el.inert);
  // Not a click, which scrolls to the button first: the column asks again by itself on the way.
  await button(page, "إعادة المحاولة").dispatchEvent("click");
  // The button is not the text around it, whose taps are the bars'.
  await expect(bars).toHaveJSProperty("inert", hidden);
  await expect(pageText(page, 52)).toBeAttached();
  await expect(button(page, "إعادة المحاولة")).toHaveCount(0);
});

const drawnFrame = (page: Page) =>
  page.evaluate(() => new Promise((done) => requestAnimationFrame(() => setTimeout(done))));

test("a page that comes late does not take the address from the one gone back to", async ({
  page,
}) => {
  // Wide enough to draw the page beside the text: a phone reads it as the column has it.
  await page.setViewportSize({ width: 1000, height: 700 });
  await reader(page);
  // Its text is here, for the column; the reader's own request for it is the one kept waiting.
  const late = await hold(page, 52, 1);
  await page.goto("/#page-50");
  await expect.poll(() => pagesDrawn(page)).toEqual([48, 49, 50, 51, 52, 53]);
  const go = (number: number) => pageText(page, number).evaluate((el) => el.scrollIntoView());
  await go(52);
  await expect.poll(late.asked).toBe(2);
  await expect.poll(() => pagesDrawn(page)).toEqual([50, 51, 52, 53, 54, 55]);
  await go(50);
  // The pages around it again: the scroll has settled there.
  await expect.poll(() => pagesDrawn(page)).toEqual([48, 49, 50, 51, 52, 53]);
  const answer = page.waitForResponse("**/api/mushaf/page/52");
  late.release();
  await (await answer).finished();
  await drawnFrame(page);
  await expect(page).toHaveURL(/\/page\/50(\?|$)/);
});

test("pages that come in above do not stop a key's glide", async ({ page }) => {
  await page.setViewportSize({ width: 390, height: 844 });
  await reader(page);
  const above = [await hold(page, 48), await hold(page, 49)];
  await page.goto("/#page-50");
  await expect.poll(() => pagesDrawn(page)).toEqual([50, 51, 52, 53]);
  const under = page.waitForFunction(
    () => (document.querySelector(".reader-text")?.scrollTop ?? 0) > 20,
  );
  await page.keyboard.press("PageDown");
  await under;
  for (const { release } of above) release();
  await expect.poll(() => pagesDrawn(page)).toContain(49);
  // A whole window on, from under the bar.
  await expect
    .poll(async () => Math.abs((await start(page, 50)) - (56 - 844)))
    .toBeLessThanOrEqual(1);
});

test("beside the drawn page the text goes to the ayah pointed at, and a rotation keeps the line", async ({
  page,
}) => {
  await page.setViewportSize({ width: 1280, height: 800 });
  await reader(page);
  await page.goto("/#page-50");
  await expect.poll(() => pagesDrawn(page)).toEqual([48, 49, 50, 51, 52, 53]);
  const glided = page
    .locator(".text-pane")
    .evaluate((el) => new Promise<void>((done) => el.addEventListener("scrollend", () => done())));
  await page.locator(".page-pane [data-word='1100001']").dispatchEvent("click");
  const row = page.locator(".text-column [data-row='1100']");
  await expect(row).toHaveAttribute("aria-current");
  await expect(row).toBeInViewport({ ratio: 1 });

  // A scroll that interrupts the glide would end somewhere else.
  await glided;

  // The second ayah of a page further on, which a column opened anew at that page would not start with. The point
  // held is the one at the very top of the text, just above it: within a line of there.
  await page
    .locator(".text-column [data-row='1104']")
    .evaluate((el) => el.scrollIntoView({ block: "start" }));
  await expect(page).toHaveURL(/\/page\/5[23](\?|$)/);
  await expect.poll(() => below(page, 1104)).toBeLessThan(40);
  await page.setViewportSize({ width: 768, height: 1024 });
  await expect(page.locator(".page-pane")).toHaveCount(0);
  await expect.poll(() => below(page, 1104)).toBeLessThan(40);
  await page.setViewportSize({ width: 1280, height: 800 });
  await expect(page.locator(".page-pane")).toBeVisible();
  await expect.poll(() => below(page, 1104)).toBeLessThan(40);
});

test("a text size chosen in the display sheet leaves the line being read in place", async ({
  page,
}) => {
  await page.setViewportSize({ width: 768, height: 1024 });
  await reader(page);
  await page.goto("/#page-50");
  await expect.poll(() => pagesDrawn(page)).toEqual([48, 49, 50, 51, 52, 53]);
  const row = page.locator(".text-column [data-row='1102']");
  const top = () => row.evaluate((el) => el.getBoundingClientRect().top);
  await row.evaluate((el) => el.scrollIntoView({ block: "start" }));
  await expect.poll(() => pagesDrawn(page)).toEqual([50, 51, 52, 53, 54, 55]);
  const line = await top();
  const before = await pageText(page, 51).evaluate((el: HTMLElement) => el.offsetHeight);
  await button(page, "العرض").click();
  const sheet = page.getByRole("dialog");
  for (let i = 0; i < 3; i++) await sheet.getByRole("button", { name: "تكبير النص" }).click();
  await expect
    .poll(() => pageText(page, 51).evaluate((el: HTMLElement) => el.offsetHeight))
    .toBeGreaterThan(before * 1.2);
  // Within a line: the point held is the one at the very top of the window, just above this ayah.
  await expect.poll(async () => Math.abs((await top()) - line)).toBeLessThan(40);
});

test("the automatic scroll goes on through the pages of the column", async ({ page }) => {
  await page.setViewportSize({ width: 390, height: 844 });
  await page.clock.install();
  await reader(page, { "reader-autoSpeed": "3" });
  await page.goto("/#page-602");
  await expect(pageText(page, 604)).toBeAttached();
  await button(page, "الأدوات").click();
  await button(page, "التمرير التلقائي").click();
  const height = await pageText(page, 602).evaluate((el) => el.getBoundingClientRect().height);
  // Under way, then on a clock that stands still between the two measures: it would go on by itself otherwise.
  const still = await start(page, 602);
  await expect.poll(() => start(page, 602)).toBeLessThan(still);
  await page.clock.pauseAt((await page.evaluate(() => Date.now())) + 1000);
  const before = await start(page, 602);
  // A page a minute at 1×, three at 3×.
  await page.clock.runFor(5000);
  expect(Math.abs(before - (await start(page, 602)) - height / 4)).toBeLessThan(4);
  await page.clock.runFor(60_000);
  await page.clock.resume();
  await expect(button(page, "متابعة التمرير التلقائي")).toBeVisible();
  await expect(page).toHaveURL(/\/page\/604(\?|$)/);
});

for (const vertical of ["1", "0"]) {
  test(`a word opens its study and a click beside it hides the bars, vertical ${vertical}`, async ({
    page,
  }) => {
    await page.setViewportSize({ width: 768, height: 1024 });
    await reader(page, { "reader-vertical": vertical });
    await page.goto("/#page-50");
    const bars = page.locator(".reader-side").first();
    await expect(bars).toHaveJSProperty("inert", false);
    await button(page, "نص50-2").click();
    const study = page.getByRole("dialog");
    await expect(study.getByText("نص50-2").first()).toBeVisible();
    await page.keyboard.press("Escape");
    await expect(study).toHaveCount(0);
    // The page's empty room after the last word of a line, or beside its number.
    const number = page.locator("[data-page='50'] .ayah-end").first();
    const box = await number.boundingBox();
    if (!box) throw new Error("The number is not drawn");
    await page.mouse.click(box.x - 30, box.y + box.height / 2);
    await expect(bars).toHaveJSProperty("inert", true);
    await page.mouse.click(box.x - 30, box.y + box.height / 2);
    await expect(bars).toHaveJSProperty("inert", false);
    await number.click();
    await expect(button(page, "استمع من هنا")).toBeVisible();
  });
}

test.describe("on a touch screen", () => {
  test.use({ hasTouch: true, isMobile: true, viewport: { width: 390, height: 844 } });

  test("the bars leave the text by themselves, a tap on it brings them back, and a long press studies the word", async ({
    page,
  }) => {
    await reader(page);
    await page.goto("/#page-50");
    const bar = page.locator(".reader-top");
    await expect(bar).toHaveJSProperty("inert", true);
    const word = button(page, "نص50-1");
    await word.tap();
    await expect(bar).toHaveJSProperty("inert", false);
    await word.tap();
    await expect(bar).toHaveJSProperty("inert", true);
    await expect(page.getByRole("dialog")).toHaveCount(0);

    const box = await word.boundingBox();
    if (!box) throw new Error("The word is not drawn");
    const touch = await page.context().newCDPSession(page);
    await touch.send("Input.dispatchTouchEvent", {
      type: "touchStart",
      touchPoints: [{ x: box.x + box.width / 2, y: box.y + box.height / 2 }],
    });
    await expect(page.getByRole("dialog").getByText("نص50-1").first()).toBeVisible();
    await touch.send("Input.dispatchTouchEvent", { type: "touchEnd", touchPoints: [] });
    // The lifted finger's click is over with the press.
    await expect(page.getByRole("dialog")).toHaveCount(1);
  });
});

test("the ayahs of a link are tinted together, over two pages too", async ({ page }) => {
  await reader(page);
  // The server names the ayah's page in the mushaf (page-hint.ts), which is another one on these synthetic pages.
  await page.route("**/surah/1/6-7", async (route) => {
    const response = await route.fetch({ maxRetries: 3 });
    const html = await response.text();
    await route.fulfill({ response, body: html.replaceAll("/surah/1/6-7=1", "/surah/1/6-7=3") });
  });
  await page.goto("/surah/1/6-7");
  const tinted = page.locator(".text-ayah[aria-current]");
  await expect
    .poll(() => tinted.evaluateAll((rows) => rows.map((row) => (row as HTMLElement).dataset.row)))
    .toEqual(["1006", "1007"]);
  await expect(tinted.first()).toBeInViewport();
});
