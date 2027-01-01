import { expect, type Locator, type Page, test } from "@playwright/test";
import { catalog, mushaf, pageOf } from "./reader";

// The automatic scroll, Settings' directory and search, the index rail and the saved marks, on synthetic pages so that
// they run in CI without a data pack.
async function reader(page: Page) {
  await page.addInitScript(() => localStorage.setItem("reader-tour", "1"));
  await mushaf(page, { page: (id) => pageOf(id, { words: [] }) });
}
const button = (page: Page, name: string) => page.getByRole("button", { name, exact: true });
// The scroller of the vertical pages: 604 slots, each as high as the window.
const scrolled = (page: Page) =>
  page.evaluate(() => {
    const scroller = [...document.querySelectorAll<HTMLElement>(".reader div")].find(
      (el) => el.scrollHeight > el.clientHeight * 100,
    );
    return scroller?.scrollTop ?? -1;
  });

test("the automatic scroll moves by itself until the reader takes the page back", async ({
  page,
}) => {
  await page.setViewportSize({ width: 1024, height: 768 });
  await page.addInitScript(() => localStorage.setItem("reader-autoSpeed", "3"));
  // The scroll moves on animation frames: a fake clock lets the test run the frames that follow the pause.
  await page.clock.install();
  await reader(page);
  await page.goto("/#page-10");
  await button(page, "التمرير التلقائي").click();
  await expect(button(page, "إيقاف التمرير التلقائي")).toBeVisible();
  await expect(button(page, "أسرع")).toBeDisabled();
  const start = await scrolled(page);
  // Three pages a minute: about 38 px a second on a 768 px page.
  await expect.poll(() => scrolled(page)).toBeGreaterThan(start + 10);
  await page.mouse.move(512, 300);
  await page.mouse.wheel(0, 40);
  await expect(button(page, "متابعة التمرير التلقائي")).toBeVisible();
  const paused = await scrolled(page);
  // Every frame of the next 600 ms runs, about 23 px of scroll had it gone on.
  await page.clock.runFor(600);
  expect(await scrolled(page)).toBe(paused);
  await button(page, "إنهاء التمرير التلقائي").click();
  await expect(button(page, "التمرير التلقائي")).toBeVisible();
});

test("settings on a wide window list the sections and show the chosen one's rows", async ({
  page,
}) => {
  await page.setViewportSize({ width: 1280, height: 800 });
  await reader(page);
  await page.goto("/#page-1");
  await button(page, "الإعدادات").click();
  const sections = page.getByRole("navigation", { name: "أقسام الإعدادات" });
  await expect(sections.getByRole("button", { name: "المظهر والألوان" })).toHaveAttribute(
    "aria-pressed",
    "true",
  );
  await expect(page.getByRole("switch", { name: "خلفية بيضاء للمظهر الفاتح" })).toBeVisible();
  await sections.getByRole("button", { name: "القراءة والصفحات" }).click();
  await expect(page.getByRole("heading", { name: "القراءة والصفحات" })).toBeVisible();
  await expect(page.getByRole("radio", { name: "عمودية" })).toBeVisible();
  await expect(page.getByRole("switch", { name: "خلفية بيضاء للمظهر الفاتح" })).toHaveCount(0);

  // A phone shows one of the two: the chosen section as a page, with a way back to the directory.
  await page.setViewportSize({ width: 390, height: 844 });
  await expect(sections).toHaveCount(0);
  await expect(page.getByRole("radio", { name: "عمودية" })).toBeVisible();
  await button(page, "العودة إلى الإعدادات").click();
  await expect(sections.getByRole("button", { name: "المظهر والألوان" })).toBeVisible();
});

test("a search of the settings leads to the row, changes nothing, and is there on the way back", async ({
  page,
}) => {
  await page.setViewportSize({ width: 390, height: 844 });
  await reader(page);
  await page.goto("/#page-1");
  await button(page, "الإعدادات").click();
  const search = page.getByRole("textbox", { name: "البحث في الإعدادات" });
  const results = page.getByRole("group", { name: "نتائج البحث" });
  // A choice the row offers, written without its marks: the row is far down its page.
  await search.fill("غنه");
  await results.getByRole("button", { name: "مستوى التحقّق" }).click();
  await expect(page.getByRole("heading", { name: "الحفظ والورد" })).toBeVisible();
  const choice = page.getByRole("button", { name: "الغنّة" });
  await expect(choice).toBeInViewport();
  await expect(choice).toHaveAttribute("aria-pressed", "false");

  // Escape goes back to the results, empties the search, then closes Settings.
  await page.keyboard.press("Escape");
  await expect(search).toHaveValue("غنه");
  await expect(results.getByRole("button", { name: "مستوى التحقّق" })).toBeFocused();
  await search.fill("كلام لا إعداد له");
  await expect(page.getByText("لم نجد إعدادًا بهذا الاسم")).toBeVisible();
  await search.press("Escape");
  await expect(search).toHaveValue("");
  await expect(button(page, "المظهر والألوان")).toBeVisible();
  await search.press("Escape");
  await expect(page.getByRole("dialog")).toHaveCount(0);
});

test("the index tabs stand as a rail beside a wide page and at the top on a phone", async ({
  page,
}) => {
  await page.setViewportSize({ width: 1440, height: 900 });
  await reader(page);
  await page.goto("/#page-1");
  await button(page, "الفهرس").click();
  const tabs = page.getByRole("group", { name: "أقسام الفهرس" });
  // Measure the drawer where it settles, not while it still slides in. Its own animations only: its close button
  // passes under the pointer on the way, and the hover transition that cancels would reject the wait.
  await page
    .getByRole("dialog", { name: "الفهرس" })
    .evaluate((sheet) => Promise.all(sheet.getAnimations().map((slide) => slide.finished)));
  const rail = await tabs.boundingBox();
  const drawer = await page.getByRole("dialog", { name: "الفهرس" }).boundingBox();
  const mushaf = await page.locator("[data-page='1']").boundingBox();
  // The rail is at the drawer's right edge, and the drawer leaves the page clear.
  expect(rail && drawer && Math.abs(rail.x + rail.width - (drawer.x + drawer.width))).toBeLessThan(
    2,
  );
  expect(mushaf && drawer && drawer.x - (mushaf.x + mushaf.width)).toBeGreaterThan(0);
  await tabs.getByRole("button", { name: "المفضلة" }).click();
  await expect(tabs.getByRole("button", { name: "المفضلة" })).toHaveAttribute(
    "aria-pressed",
    "true",
  );
  await expect(page.getByText("اضغط على رقم آية لإضافتها إلى المفضلة.")).toBeVisible();
  // A click on the page beside the drawer closes it.
  await page.mouse.click(100, 400);
  await expect(page.getByRole("dialog")).toHaveCount(0);

  await page.setViewportSize({ width: 390, height: 844 });
  await button(page, "الفهرس").click();
  const top = await tabs.boundingBox();
  const surahs = await page.getByRole("button", { name: "الأرباع" }).boundingBox();
  expect(top && surahs && top.y + top.height).toBeLessThanOrEqual(surahs?.y ?? 0);
  await expect(tabs.getByRole("button", { name: "المفضلة" })).toHaveAttribute(
    "aria-pressed",
    "false",
  );
});

/**
 * The rows of a long list are laid out only near the window (index.css), and the reader must not notice: the list
 * becomes as narrow as the drawer of a phone turned on its side, keeps its place while another tab is looked at, and
 * a row, which cuts what leaves it, shows the whole ring of the keyboard. A shorter list, that of nearly every reader,
 * is laid out whole: a screen reader is told of all its rows.
 */
test("a long list of notes lays out what is in sight, and keeps its width and its place", async ({
  page,
}) => {
  await page.setViewportSize({ width: 390, height: 844 });
  await reader(page);
  await page.addInitScript(() => {
    const notes = Array.from({ length: 301 }, (_, i) => ({
      page: 1,
      key: 1001,
      at: 301 - i,
      book: i + 1,
      // From one line to more than the four a card shows.
      note: `ملاحظة ${i} ${"تأملت في هذه الآية وما فيها من المعاني ".repeat(i % 7)}`,
    }));
    localStorage.setItem("aywabayan.saved", JSON.stringify(notes));
  });
  await page.goto("/#page-1");
  await button(page, "الفهرس").click();
  await button(page, "الملاحظات").click();
  const cards = page.locator(".note-card");
  await expect(cards).toHaveCount(301);
  const laidOut = (card: Locator) =>
    card
      .locator(".note-text")
      .evaluate((text) => text.checkVisibility({ contentVisibilityAuto: true }));
  await expect.poll(() => laidOut(cards.first())).toBe(true);
  expect(await laidOut(cards.last())).toBe(false);

  await cards.nth(100).scrollIntoViewIfNeeded();
  await expect.poll(() => laidOut(cards.nth(100))).toBe(true);
  // Out of sight again, it keeps the width it had upright, where the list is wider than beside the rail.
  await cards.first().scrollIntoViewIfNeeded();
  await expect.poll(() => laidOut(cards.nth(100))).toBe(false);
  await page.setViewportSize({ width: 844, height: 390 });
  await expect(page.locator(".index-rail")).toBeVisible();
  const list = page.locator(".index-lists .overflow-y-auto:visible");
  expect(await list.evaluate((box) => box.scrollWidth - box.clientWidth)).toBe(0);

  await cards.nth(100).scrollIntoViewIfNeeded();
  await expect(cards.nth(100)).toBeInViewport();
  await button(page, "المفضلة").click();
  await expect(cards.nth(100)).toBeHidden();
  await button(page, "الملاحظات").click();
  await expect(cards.nth(100)).toBeInViewport();

  await cards.nth(100).getByRole("button").first().focus();
  await page.keyboard.press("Tab");
  const ring = cards.nth(100).getByRole("button", { name: "تعديل الملاحظة" });
  await expect(ring).toBeFocused();
  await expect(ring).toHaveCSS("outline-offset", "-2px");

  // One note fewer: the reader stays where they are, and the list is whole the next time it is drawn.
  const next = await cards.nth(101).locator(".note-text").textContent();
  await page.keyboard.press("Enter");
  await button(page, "حذف الملاحظة").click();
  await button(page, "حذف الملاحظة").click();
  await expect(cards).toHaveCount(300);
  await expect(cards.nth(100).locator(".note-text")).toHaveText(next ?? "");
  await expect(cards.nth(100)).toBeInViewport();
  await button(page, "ترتيب الملاحظات: الأحدث أولًا").click();
  await page.getByRole("menuitemradio", { name: "ترتيب المصحف" }).click();
  await expect.poll(() => laidOut(cards.last())).toBe(true);
});

test("the index and the search show what a quarter begins with, or its name without that", async ({
  page,
}) => {
  await reader(page);
  const quarters = [
    { quarter: 1, name: "الحزب ١", page: 1, surah: 1, ayah: 1, juz: 1 },
    { quarter: 2, name: "١/٤ الحزب ١", page: 2, surah: 1, ayah: 2, juz: 1 },
  ];
  let texts: string[] | undefined = ["بداية أولى", "بداية ثانية"];
  let own = {};
  await mushaf(page, {
    catalog: () => ({
      ...catalog(2),
      quarters: quarters.map((quarter) => ({ ...quarter, ...own })),
    }),
    texts: () => texts,
  });
  async function opened() {
    await page.goto("/");
    await button(page, "الفهرس").click();
    await button(page, "الأرباع").click();
    return page.getByRole("button", { name: "١/٤ الحزب ١" });
  }
  await expect(await opened()).toHaveAccessibleName(/^بداية ثانية /);
  await page.keyboard.press("Escape");
  await button(page, "البحث").click();
  await page.getByRole("textbox").fill("١");
  await expect(page.getByRole("button", { name: /^جزء/ })).toHaveAccessibleName("جزء بداية أولى");

  texts = undefined;
  // In place of the text, and before the details as always.
  await expect(await opened()).toHaveAccessibleName(/^(?:١\/٤ الحزب ١ ){2}· /);
  // The catalog of a mushaf downloaded before the texts had an address of their own.
  own = { text: "بداية قديمة" };
  await expect(await opened()).toHaveAccessibleName(/^بداية قديمة /);
});

test("a favorite shows a star in its medallion and a note wins over it", async ({ page }) => {
  await page.addInitScript(() => {
    if (sessionStorage.getItem("seeded")) return;
    sessionStorage.setItem("seeded", "1");
    localStorage.setItem("aywabayan.saved", JSON.stringify([{ page: 1, key: 1001, at: 1 }]));
  });
  await reader(page);
  await page.goto("/#page-1");
  const medallion = page.locator("[data-page='1'] [data-ayah='1001']");
  await expect(medallion.locator("svg.lucide-star")).toHaveCount(1);
  await medallion.click();
  await button(page, "إضافة ملاحظة").click();
  await page.locator("textarea").fill("ملاحظة");
  await button(page, "حفظ").click();
  await page.keyboard.press("Escape");
  await expect(medallion.locator("svg.lucide-star")).toHaveCount(0);
  await expect(medallion.locator("svg")).toHaveCount(1);
});

for (const width of [390, 1280]) {
  test(`text auto-scroll follows the text height and stops on the final page at ${width}px`, async ({
    page,
  }) => {
    await page.setViewportSize({ width, height: 844 });
    await page.addInitScript(() => {
      localStorage.setItem("reader-mode", "text");
      localStorage.setItem("reader-vertical", "0");
      localStorage.setItem("reader-tip-text", "1");
      localStorage.setItem("reader-autoSpeed", "3");
    });
    await page.clock.install();
    await reader(page);
    await page.goto("/#page-602");
    const article = page.locator(".text-mushaf");
    await expect(article).toHaveAttribute("data-page", "602");
    const scroller = page.locator(width === 390 ? ".reader-text" : ".text-pane");
    const top = () => scroller.evaluate((el) => el.scrollTop);
    // A phone keeps it in the toolbar's «الأدوات»; the rail shows it.
    const tools = width === 390 ? "الأدوات" : "التمرير التلقائي";
    await button(page, tools).click();
    if (width === 390) await button(page, "التمرير التلقائي").click();
    await expect(button(page, "أسرع")).toBeDisabled();
    if (width === 1280) {
      const pane = await scroller.boundingBox();
      const bar = await page.locator(".reader-session").boundingBox();
      expect(pane && bar && pane.y + pane.height <= bar.y).toBe(true);
    }
    // This short page fits in a window. Its last line still gets time to be read.
    const start = await top();
    const height = await article.evaluate((el) => el.scrollHeight);
    await page.clock.runFor(5000);
    expect(Math.abs((await top()) - start - height / 4)).toBeLessThan(3);
    await page.keyboard.press("PageDown");
    await expect(button(page, "متابعة التمرير التلقائي")).toBeVisible();
    await page.clock.runFor(21000);
    await expect(article).toHaveAttribute("data-page", "602");
    await button(page, "متابعة التمرير التلقائي").click();
    await page.clock.runFor(16000);
    await expect(article).toHaveAttribute("data-page", "603");
    await expect(button(page, "إيقاف التمرير التلقائي")).toBeVisible();
    await page.clock.runFor(21000);
    await expect(article).toHaveAttribute("data-page", "604");
    await expect(button(page, "متابعة التمرير التلقائي")).toBeVisible();
    await page.keyboard.press("Escape");
    await expect(button(page, tools)).toBeVisible();
  });
}

test("voice follow requests the mic only on start, retries and ends when hidden", async ({
  page,
}) => {
  await reader(page);
  await page.addInitScript(() => {
    let requests = 0;
    navigator.mediaDevices.getUserMedia = () => {
      sessionStorage.setItem("requests", String(++requests));
      return requests === 1
        ? Promise.reject(new DOMException("Denied", "NotAllowedError"))
        : new Promise(() => {});
    };
  });
  await page.goto("/#page-1");
  const requests = () => page.evaluate(() => sessionStorage.getItem("requests"));
  const entry = button(page, "تتبّع قراءتي");
  const end = button(page, "إنهاء تتبّع قراءتي");
  await entry.click();
  await expect(page.getByRole("dialog", { name: "تتبّع قراءتي" })).toBeVisible();
  expect(await requests()).toBeNull();
  await button(page, "بدء التتبّع").click();
  await expect(page.getByText(/اسمح للموقع باستخدام الميكروفون/)).toBeVisible();
  await button(page, "إعادة المحاولة").click();
  await expect.poll(requests).toBe("2");
  await end.click();
  await entry.click();
  await expect.poll(requests).toBe("3");
  await page.evaluate(() => {
    Object.defineProperty(document, "hidden", { value: true, configurable: true });
    document.dispatchEvent(new Event("visibilitychange"));
    Reflect.deleteProperty(document, "hidden");
    document.dispatchEvent(new Event("visibilitychange"));
  });
  await expect(end).toHaveCount(0);
  await expect(entry).toBeVisible();
});

test("voice follow loads its engine off the page's thread, and leaves nothing behind", async ({
  page,
}) => {
  await reader(page);
  await page.addInitScript(() => {
    navigator.mediaDevices.getUserMedia = async () => {
      const { stream } = new AudioContext().createMediaStreamDestination();
      const [track] = stream.getTracks();
      Object.assign(window, { voice: track });
      return stream;
    };
  });
  // The model never comes: the take stays in its load until it is ended.
  let asked = 0;
  await page.route("https://models.assoli.site/**", () => void asked++);
  let ended = 0;
  page.on("requestfailed", (request) => {
    if (request.url().startsWith("https://models.assoli.site/")) ended++;
  });
  await page.goto("/#page-1");
  const voice = () =>
    page.evaluate(() => (window as unknown as { voice?: MediaStreamTrack }).voice?.readyState);
  await button(page, "تتبّع قراءتي").click();
  await button(page, "بدء التتبّع").click();
  await expect.poll(() => asked).toBeGreaterThan(0);
  expect(page.workers()).toHaveLength(1);
  expect(await voice()).toBe("live");
  await button(page, "إنهاء تتبّع قراءتي").click();
  await expect.poll(() => ended).toBe(asked);
  expect(await voice()).toBe("ended");
});

// The download before the first take lasts for minutes on a slow connection, and nobody touches the phone meanwhile.
for (const [what, address, open, begin, end] of [
  ["voice follow", "/#page-1", "تتبّع قراءتي", "بدء التتبّع", "إنهاء تتبّع قراءتي"],
  ["a recitation", "/page/1?mode=practice", "سمّع", "بدء التسميع", "إلغاء"],
] as const) {
  test(`${what} keeps the screen on from the tap on, until it ends`, async ({ page }) => {
    // A page without words has nothing to recite.
    await mushaf(page);
    await page.addInitScript(() => {
      const held = { asked: 0, now: 0 };
      Object.assign(window, { held });
      const request = async () => {
        held.asked++;
        held.now++;
        return { release: async () => void held.now-- };
      };
      Object.defineProperty(navigator, "wakeLock", { value: { request }, configurable: true });
      // Neither ready nor refused, as while the files arrive.
      navigator.mediaDevices.getUserMedia = () => new Promise(() => {});
    });
    await page.goto(address);
    const held = () =>
      page.evaluate(() => (window as unknown as { held: { asked: number; now: number } }).held);
    await button(page, open).click();
    await expect(button(page, begin)).toBeEnabled();
    expect(await held()).toEqual({ asked: 0, now: 0 });
    await button(page, begin).click();
    await expect.poll(held).toEqual({ asked: 1, now: 1 });
    await button(page, end).click();
    await expect.poll(held).toEqual({ asked: 1, now: 0 });
  });
}
