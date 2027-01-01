import { expect, type Locator, type Page, test } from "@playwright/test";
import { leaveSession, lines, mushaf, pageOf } from "./reader";
import { silence } from "./silent-clip";

// The listening screen over a synthetic catalog and silent clips: no data pack and no network.
const catalog = {
  surahs: [
    { surah: 1, name: "الأولى", page: 1, end: 1, count: 7, title: 0, place: 0 },
    { surah: 2, name: "الثانية", page: 2, end: 2, count: 286, title: 0, place: 1 },
    { surah: 3, name: "الثالثة", page: 3, end: 604, count: 200, title: 0, place: 1 },
  ],
  juz: [
    { juz: 1, page: 1, name: "جزء", surah: 1, ayah: 1 },
    { juz: 2, page: 2, name: "جزء", surah: 2, ayah: 142 },
  ],
  quarters: [],
  books: [],
};

const texts: Record<number, string[]> = {
  1: ["أولى الأولى", "ثانية الأولى"],
  2: ["افتتاح الثانية", "ثانية الثانية"],
  3: ["نص"],
};

async function stub(page: Page) {
  await mushaf(page, {
    catalog: () => catalog,
    page: (id) => {
      const number = Number(id);
      const surah = Math.min(3, number);
      return pageOf(id, {
        surahs: [surah],
        ayahs: texts[surah]?.map((text, i) => ({
          surah,
          ayah: i + 1,
          key: surah * 1000 + i + 1,
          page: number,
          text,
          section: 1,
        })),
        lines: lines(),
        words: [],
        markers: [],
      });
    },
  });
  await page.route("https://everyayah.com/**", (route) => route.fulfill(silence(80000)));
}

const button = (page: Page, name: string) => page.getByRole("button", { name, exact: true });

/** Opens the listening screen from the mode's menu, in the rails or in the top bar of a phone held upright. */
async function enterListening(page: Page) {
  await page.goto("/surah/1");
  const rail = button(page, "الوضع: المصحف");
  const bar = button(page, "المصحف");
  await expect(rail.or(bar)).toBeVisible();
  await ((await rail.isVisible()) ? rail : bar).click();
  await page.getByRole("menuitem", { name: "وضع الاستماع" }).click();
  await expect(button(page, "تشغيل التلاوة")).toBeVisible();
}

test("the radio and the recitation take the sound and the system's controls from each other", async ({
  page,
}) => {
  await stub(page);
  const stations: string[] = [];
  await page.route("https://stream.radiojar.com/**", (route) => {
    stations.push(route.request().url());
    return route.fulfill(silence(80000));
  });
  const shown = () => page.evaluate(() => navigator.mediaSession.metadata?.title);
  await enterListening(page);
  await button(page, "الإذاعة").click();
  await expect(page.getByRole("heading", { name: "الإذاعة" })).toBeVisible();
  expect(stations).toEqual([]);
  await button(page, "تشغيل إذاعة القرآن الكريم").click();
  await expect(page.getByText("مباشر، من السعودية")).toBeVisible();
  await expect.poll(shown).toBe("إذاعة القرآن الكريم");

  // Escape goes back to the recitation, and the station goes on until that is heard.
  await page.keyboard.press("Escape");
  await button(page, "تشغيل التلاوة").click();
  await expect.poll(shown).toBe("سورة الأولى");
  await button(page, "الإذاعة").click();
  await expect(button(page, "تشغيل إذاعة القرآن الكريم")).toBeVisible();

  await button(page, "تشغيل إذاعة القرآن الكريم").click();
  await expect.poll(shown).toBe("إذاعة القرآن الكريم");
  await button(page, "رجوع").click();
  await expect(button(page, "تشغيل التلاوة")).toBeVisible();
});

test("the listening screen names the surah, lists the surahs, sets a timer and keeps its background", async ({
  page,
}) => {
  await stub(page);
  await enterListening(page);
  await expect(page.getByRole("heading", { name: "سورة الأولى" })).toBeVisible();
  await expect(page.getByText("الجزء ١ · مكية · ٧ آيات")).toBeVisible();
  await expect(button(page, "القارئ محمود خليل الحصري")).toBeVisible();
  await expect(page.getByRole("radio", { name: "الأولى ١" })).toHaveAttribute(
    "aria-checked",
    "true",
  );

  // «مؤقّت النوم»: the tile names the running timer in full words.
  await button(page, "مؤقّت النوم").click();
  await button(page, "نهاية السورة").click();
  await expect(button(page, "مؤقّت النوم، حتى نهاية السورة")).toBeVisible();
  await expect(page.getByText("مؤقّت · نهاية السورة")).toBeVisible();
  await button(page, "مؤقّت النوم، حتى نهاية السورة").click();
  await button(page, "بدون مؤقّت").click();
  await expect(button(page, "مؤقّت النوم")).toBeVisible();

  // «عشوائي»: another voice for the same surah, and back to the order. The voice is chosen again for what follows:
  // the drawn one may read whole surah files, which are not served here.
  await page.route("**/api/recitation/**", (route) => route.abort());
  await button(page, "عشوائي").click();
  await button(page, "قارئ عشوائي").click();
  await expect(button(page, "القارئ محمود خليل الحصري")).toHaveCount(0);
  await expect(page.getByRole("heading", { name: "سورة الأولى" })).toBeVisible();
  await button(page, "قارئ عشوائي").click();
  await button(page, "بالترتيب").click();
  await expect(button(page, "عشوائي")).toBeVisible();
  await page.getByRole("button", { name: /^القارئ / }).click();
  const voices = page.getByRole("dialog", { name: "القارئ" });
  // His other recordings show the same name, with a tag after it.
  const husary = page.getByRole("radio", { name: /^محمود خليل الحصري تُبثّ/ });
  await voices.locator("label").filter({ has: husary }).click();
  await expect(voices).toHaveCount(0);
  await expect(button(page, "القارئ محمود خليل الحصري")).toBeVisible();

  // «قائمة السور»: a number in either digits finds a surah, and choosing it plays it.
  await button(page, "قائمة السور").click();
  const list = page.getByRole("dialog", { name: "السور" });
  // Empty or holding a number, the field keeps the page's direction, which `dir="auto"` alone would turn.
  const field = list.getByRole("textbox", { name: "ابحث عن سورة" });
  await expect(field).toHaveCSS("direction", "rtl");
  await field.fill("٢");
  await expect(field).toHaveCSS("direction", "rtl");
  await expect(list.getByRole("button", { name: /^الثانية/ })).toBeVisible();
  await expect(list.getByRole("button", { name: /^الأولى/ })).toHaveCount(0);
  await field.fill("zzz");
  await expect(list.getByText("لا توجد سورة بهذا الاسم أو الرقم")).toBeVisible();
  await field.fill("2");
  await list.getByRole("button", { name: /^الثانية/ }).click();
  await expect(page.getByRole("heading", { name: "سورة الثانية" })).toBeVisible();
  await expect(page.locator('[data-playing="true"]')).toBeVisible();
  await expect(page.getByText("الجزء ١ · مدنية · ٢٨٦ آية")).toBeVisible();
  await expect
    .poll(() => page.evaluate(() => navigator.mediaSession?.metadata?.title))
    .toBe("سورة الثانية");

  // The list says where the voice is, and choosing the surah being heard only closes it.
  await button(page, "قائمة السور").click();
  await expect(list.getByText("تُتلى الآن · الآية ١")).toBeVisible();
  await list.getByRole("button", { name: /^الثانية/ }).click();
  await expect(list).toHaveCount(0);
  await expect(page.locator('[data-playing="true"]')).toBeVisible();
  await button(page, "إيقاف مؤقّت").click();

  // «الخلفية»: the choice is kept, and a former «الشفق القطبي» opens as «ألوان السورة».
  const backdrop = page.locator(".listen-screen-backdrop");
  await expect(backdrop).toHaveAttribute("data-scene", "surah");
  await button(page, "الخلفية").click();
  await button(page, "الزخرفة").click();
  await expect(backdrop).toHaveAttribute("data-scene", "pattern");
  await page.keyboard.press("Escape");
  await expect(button(page, "الوضع: المصحف")).toBeVisible();
  await button(page, "الوضع: المصحف").click();
  await page.getByRole("menuitem", { name: "وضع الاستماع" }).click();
  await expect(backdrop).toHaveAttribute("data-scene", "pattern");
  await page.evaluate(() => localStorage.setItem("listening-scene", "aurora"));
  await enterListening(page);
  await expect(backdrop).toHaveAttribute("data-scene", "surah");
  await expect(page.getByRole("heading", { name: "سورة الثانية" })).toBeVisible();
});

test.describe("a screen nobody touches", () => {
  test.use({ hasTouch: true });

  test("loses its controls and fills with the ayah while the voice is heard, and the press that brings them back does nothing else", async ({
    page,
  }) => {
    await stub(page);
    await page.clock.install();
    await enterListening(page);
    const screen = page.locator(".reader.listening");
    const controls = page.locator(".listen-controls");
    const light = page.locator(".listen-screen-backdrop .listen-light").first();
    // Paused, the controls stay however long it takes, and the scene is still.
    await page.clock.fastForward(60_000);
    await expect(controls).toHaveCSS("opacity", "1");
    await expect(light).toHaveCSS("animation-play-state", /paused/);
    const stage = page.locator(".listen-stage");
    const alone = page.locator(".listen-rest");
    await expect(alone).toHaveCSS("opacity", "0");
    // How far the ayah's middle is from the screen's, across and down, and its text size.
    const verse = alone.locator(".listen-verse");
    const size = (text: Locator) =>
      text.evaluate((node) => Number.parseFloat(getComputedStyle(node).fontSize));
    const offMiddle = () =>
      verse.evaluate((node) => {
        const { x, y, width, height } = node.getBoundingClientRect();
        return Math.round(
          Math.hypot(x + width / 2 - innerWidth / 2, y + height / 2 - innerHeight / 2),
        );
      });
    const play = await button(page, "تشغيل التلاوة").boundingBox();
    if (!play) throw new Error("The play button has no box");
    const [x, y] = [play.x + play.width / 2, play.y + play.height / 2];
    await page.mouse.move(x, y);
    // Without a move, which would wake the screen before the press.
    const click = async () => {
      await page.mouse.down();
      await page.mouse.up();
    };
    // Where the hidden pause button is, the first press only wakes the screen and the second one pauses.
    for (const press of [click, () => page.touchscreen.tap(x, y)]) {
      await press();
      await expect(screen).toHaveAttribute("data-playing", "true");
      await expect(light).toHaveCSS("animation-play-state", /running/);
      await page.clock.fastForward(10_000);
      await expect(controls).toHaveCSS("opacity", "0");
      await expect(stage).toHaveCSS("opacity", "0");
      await expect(alone).toHaveCSS("opacity", "1");
      await expect(alone.getByText("الأولى · الآية ١")).toBeVisible();
      await expect.poll(offMiddle).toBeLessThanOrEqual(1);
      expect(await size(verse)).toBeGreaterThan(
        await size(stage.locator(".listen-text[aria-current]")),
      );
      await press();
      await expect(controls).toHaveCSS("opacity", "1");
      await expect(stage).toHaveCSS("opacity", "1");
      await expect(alone).toHaveCSS("opacity", "0");
      await expect(screen).toHaveAttribute("data-playing", "true");
      await press();
      await expect(screen).toHaveAttribute("data-playing", "false");
      await expect(light).toHaveCSS("animation-play-state", /paused/);
    }
    // A window made larger while it rests has a larger ayah in its new middle.
    await click();
    await expect(screen).toHaveAttribute("data-playing", "true");
    await page.clock.fastForward(10_000);
    await expect.poll(offMiddle).toBeLessThanOrEqual(1);
    await page.setViewportSize({ width: 700, height: 600 });
    await expect.poll(offMiddle).toBeLessThanOrEqual(1);
    const before = await size(verse);
    await page.setViewportSize({ width: 1440, height: 900 });
    await expect.poll(() => size(verse)).toBeGreaterThan(before);
    await expect.poll(offMiddle).toBeLessThanOrEqual(1);
  });
});

test("the ayah on the next page is asked for before the voice gets there, and again after it failed", async ({
  page,
}) => {
  await stub(page);
  await page.route("**/api/mushaf/catalog", (route) =>
    route.fulfill({
      json: {
        ...catalog,
        surahs: [
          { surah: 1, name: "الأولى", page: 1, end: 2, count: 7, title: 0, place: 0 },
          { surah: 2, name: "الثانية", page: 50, end: 604, count: 286, title: 0, place: 1 },
        ],
        pages: Array.from({ length: 604 }, (_, i) => ({ 1: 2, 2: 5, 50: 286 })[i + 1] ?? 0),
      },
    }),
  );
  let offline = true;
  let asked = 0;
  await page.route("**/api/mushaf/page/2", (route) => {
    asked++;
    const ayahs = ["ثالثة الأولى", "رابعة", "خامسة", "سادسة", "خاتمة الأولى"].map((text, i) => ({
      surah: 1,
      ayah: i + 3,
      key: 1003 + i,
      page: 2,
      text,
      section: 1,
    }));
    return offline
      ? route.abort("internetdisconnected")
      : route.fulfill({ json: pageOf("2", { ayahs, lines: lines(), words: [], markers: [] }) });
  });
  // The pages say it all: nothing downloads the text of the whole Quran for this.
  const whole: string[] = [];
  page.on("request", (request) => {
    if (/\/(?:lookup|texts\/ayahs)$/.test(request.url())) whole.push(request.url());
  });
  await enterListening(page);
  const verse = page.locator(".listen-text[aria-current]");
  await expect(verse).toContainText("أولى الأولى");
  // The reader warmed the page beside its own before this.
  const before = asked;
  await button(page, "الآية التالية").click();
  await expect(verse).toContainText("ثانية الأولى");
  await expect.poll(() => asked).toBeGreaterThan(before);
  // The recitation is to end with the surah: for now nothing comes after its last ayah.
  await button(page, "مؤقّت النوم").click();
  await button(page, "نهاية السورة").click();
  await button(page, "الآية التالية").click();
  const retry = page.locator(".listen-stage").getByRole("button", { name: /إعادة المحاولة/ });
  await expect(retry).toBeVisible();
  offline = false;
  await retry.click();
  await expect(verse).toContainText("ثالثة الأولى");
  for (let ayah = 4; ayah <= 7; ayah++) await button(page, "الآية التالية").click();
  await expect(verse).toContainText("خاتمة الأولى");
  const nextSurah = page.waitForRequest("**/api/mushaf/page/50");
  await button(page, "مؤقّت النوم، حتى نهاية السورة").click();
  await button(page, "بدون مؤقّت").click();
  await nextSurah;
  expect(whole).toEqual([]);
});

test.describe("the list of the ayahs on a phone", () => {
  // With less motion the list is where it goes at once: what does not stay put shows in the next line of the test.
  test.use({
    hasTouch: true,
    viewport: { width: 390, height: 844 },
    contextOptions: { reducedMotion: "reduce" },
  });

  test("stays where the reader scrolled it while the voice goes on, and a press recites from there", async ({
    page,
  }) => {
    await stub(page);
    // The player's elements are in no document: kept here, so that the test can end what is heard.
    await page.addInitScript(() => {
      const made: HTMLAudioElement[] = [];
      Object.assign(window, { made });
      window.Audio = class extends Audio {
        constructor() {
          super();
          made.push(this);
        }
      };
    });
    const text = (ayah: number) => `${"كلمة ".repeat(12)}${ayah}`;
    await page.route("**/api/mushaf/page/1", (route) =>
      route.fulfill({
        json: pageOf("1", {
          surahs: [1],
          ayahs: Array.from({ length: 7 }, (_, i) => ({
            surah: 1,
            ayah: i + 1,
            key: 1001 + i,
            page: 1,
            text: text(i + 1),
            section: 1,
          })),
          lines: lines(),
          words: [],
          markers: [],
        }),
      }),
    );
    await enterListening(page);
    const list = page.locator(".listen-list");
    const recited = page.locator(".listen-text[aria-current]");
    const row = (ayah: number) => page.getByRole("button", { name: text(ayah) });
    const small = page.locator(".listen-browse");
    const slider = page.getByRole("slider", { name: "انتقل إلى آية" });
    await button(page, "تشغيل التلاوة").click();
    await expect(page.locator('[data-playing="true"]')).toBeVisible();
    await expect(small).toHaveCount(0);

    // Scrolled away from the voice, the controls make room, and the next ayah does not take the list along.
    await list.hover();
    await page.mouse.wheel(0, 5000);
    const back = small.getByRole("button", { name: /عُد إلى موضع التلاوة/ });
    await expect(back).toBeVisible();
    await expect(slider).toBeHidden();
    await expect(row(7)).toBeInViewport();
    const top = await list.evaluate((node) => node.scrollTop);
    await page.evaluate(() => {
      const { made } = window as unknown as { made: HTMLAudioElement[] };
      for (const audio of made) if (!audio.paused) audio.dispatchEvent(new Event("ended"));
    });
    await expect(back).toContainText("الآية ٢");
    expect(await list.evaluate((node) => node.scrollTop)).toBe(top);
    await back.click();
    await expect(recited).toBeInViewport();
    await expect(slider).toHaveValue("2");

    // A press recites from its ayah, also out of a pause.
    await button(page, "إيقاف مؤقّت").click();
    await list.hover();
    await page.mouse.wheel(0, 5000);
    await row(6).click();
    await expect(slider).toHaveValue("6");
    await expect(page.locator('[data-playing="true"]')).toBeVisible();
    await expect(small).toHaveCount(0);

    // Held, it offers more, and is not pressed.
    await row(5).click({ button: "right" });
    await expect(page.getByRole("dialog")).toBeVisible();
    await page.keyboard.press("Escape");
    await expect(page.getByRole("dialog")).toHaveCount(0);
    // The menu key asks for it without a press before.
    await row(5).dispatchEvent("contextmenu");
    await page.getByRole("dialog").getByRole("button", { name: "تكرار الآية" }).click();
    await expect(page.locator(".pick-range")).toContainText("الآية ٥");
    await expect(page.locator(".pick-range")).toContainText("آية واحدة");
    await expect(slider).toHaveCount(0);
  });
});

test("the listening screen puts the ayah beside the controls in a wide window without overflowing", async ({
  page,
}) => {
  await stub(page);
  for (const [width, height, dial] of [
    [390, 844, true],
    [844, 390, false],
    [1440, 900, true],
  ] as const) {
    await page.setViewportSize({ width, height });
    await enterListening(page);
    const stage = await page.locator(".listen-stage").boundingBox();
    const controls = await page.locator(".listen-controls").boundingBox();
    expect(stage && controls).toBeTruthy();
    if (!stage || !controls) return;
    if (dial && width > height) {
      // Two panes: the ayah on the left, the controls on the right.
      expect(stage.x + stage.width).toBeLessThanOrEqual(controls.x + 1);
    } else if (width > height) {
      // A phone on its side: the header and the ayah at the right, beside the controls.
      expect(controls.x + controls.width).toBeLessThanOrEqual(stage.x + 1);
    } else {
      expect(stage.y + stage.height).toBeLessThanOrEqual(controls.y + 1);
    }
    await expect(page.getByRole("radiogroup", { name: "مرّر واضغط على سورة للاستماع" })).toBeVisible(
      { visible: dial },
    );
    expect(
      await page.evaluate(() => document.documentElement.scrollWidth <= window.innerWidth),
    ).toBe(true);
  }
});

test("a visit opens the listening screen or the memorization the last one left open", async ({
  page,
}) => {
  const leave = () =>
    leaveSession(page, () => expect(button(page, "الوضع: المصحف")).toBeVisible({ timeout: 1000 }));
  await stub(page);
  await page.addInitScript(() => localStorage.setItem("reader-tour", "1"));
  await enterListening(page);
  await page.goto("/");
  await expect(page.getByRole("heading", { name: "سورة الأولى" })).toBeVisible();
  // Back returns to the reader, and the visit after that opens in it.
  await leave();
  await page.reload();
  await expect(button(page, "الوضع: المصحف")).toBeVisible();

  // A turned page puts its number in the address: reloading it is the same visit, not a link.
  await page.keyboard.press("ArrowLeft");
  await expect(page).toHaveURL(/\/page\/2(\?|$)/);
  await button(page, "الوضع: المصحف").click();
  await page.getByRole("menuitem", { name: "وضع الحفظ" }).click();
  await expect(button(page, "إظهار الآية التالية")).toBeVisible();
  await page.reload();
  await expect(button(page, "إظهار الآية التالية")).toBeVisible();
  await leave();
  await page.reload();
  await expect(button(page, "الوضع: المصحف")).toBeVisible();

  // A link to a surah opens that surah to read, not the memorization over it, and ends the memorization: reading on
  // from it and reloading stays in the reader.
  await button(page, "الوضع: المصحف").click();
  await page.getByRole("menuitem", { name: "وضع الحفظ" }).click();
  await expect(button(page, "إظهار الآية التالية")).toBeVisible();
  await page.goto("/surah/2");
  await expect(button(page, "الوضع: المصحف")).toBeVisible();
  await page.keyboard.press("ArrowLeft");
  await expect(page).toHaveURL(/\/page\/3(\?|$)/);
  await page.reload();
  await expect(button(page, "الوضع: المصحف")).toBeVisible();
});
