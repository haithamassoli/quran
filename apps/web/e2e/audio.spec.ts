import { expect, type Page, test } from "@playwright/test";
import { hold, lines, mushaf as stub } from "./reader";
import { silence, silentMp3 } from "./silent-clip";
import { holdChunks, watchRecitation } from "./watch-recitation";

// The recitation in the mushaf with a reciter that has one file per surah, without a data pack or the network: a
// synthetic surah of three ayahs on two pages, one silent surah file and its timings.

const pageOf: Record<number, number> = { 1001: 1, 1002: 1, 1003: 2 };

/** [long] ayahs fill a phone's window each, in the text mushaf. */
const mushaf = (page: Page, long = false) =>
  stub(page, {
    catalog: () => ({
      surahs: [{ surah: 1, page: 1, end: 2, name: "نموذج", count: 3, title: 0, place: 0 }],
      juz: [{ juz: 1, page: 1, name: "جزء", surah: 1, ayah: 1 }],
      quarters: [],
      books: [],
      // The recitation finds the page of an ayah by these alone: nothing here answers for the index of the search.
      pages: [2, 1],
    }),
    page: (id) => {
      const number = Number(id);
      const ayahs = Object.entries(pageOf)
        .filter(([, at]) => at === number)
        .map(([key]) => ({
          surah: 1,
          ayah: Number(key) % 1000,
          key: Number(key),
          page: number,
          text: `آية ${key}${long ? " كلمة".repeat(80) : ""}`,
          section: 1,
        }));
      return {
        page: number,
        surahs: [1],
        juz: 1,
        ayahs,
        lines: lines(),
        words: [],
        rects: [],
        // Each ayah's medallion opens its sheet.
        markers: ayahs.map(({ key }, i) => ({ key, line: i + 1, x: 0.5, y: 0.5 })),
        headers: [],
      };
    },
  });

const button = (page: Page, name: string | RegExp) =>
  page.getByRole("button", { name, exact: true });

/** Maher Al-Muaiqly's surah file, silent, with its ayahs starting at [starts] milliseconds. */
async function surahFile(page: Page, starts: number[], long = false) {
  await page.addInitScript(() => {
    localStorage.setItem("reader-tour", "1");
    // The study tip, under the top bar, covers the first ayah's medallion that some of these tests tap.
    localStorage.setItem("reader-tip-study", "1");
    localStorage.setItem("listening-reader", "maher-muaiqly");
  });
  await mushaf(page, long);
  const timings: string[] = [];
  await page.route("**/api/recitation/timing/**", (route) => {
    timings.push(route.request().url());
    return route.fulfill({
      json: { ayas: starts.map((start, i) => [i + 1, start]), start: null, end: null },
    });
  });
  await page.route("https://mirrors.quranicaudio.com/**", (route) =>
    route.fulfill(silence(8000 * 30)),
  );
  return timings;
}

test("a recitation goes back to its page from one that did not come", async ({ page }) => {
  await page.addInitScript(() => localStorage.setItem("reader-vertical", "0"));
  await page.setViewportSize({ width: 820, height: 1180 });
  await surahFile(page, [0, 10_000, 20_000]);
  await page.route("**/api/mushaf/page/2", (route) => route.abort());
  await page.goto("/page/1");
  await expect(page.locator(".pager [data-page='1']")).toBeInViewport();
  await page.mouse.move(400, 600);
  await page.mouse.wheel(0, 120);
  await expect(page.locator(".pager [aria-live]")).toHaveText("الصفحة ٢");
  await expect(page.getByRole("slider").first()).toHaveAttribute("aria-valuetext", "الصفحة ٢");
  await button(page, "استماع").click();
  await expect(page.locator(".pager [data-page='1']")).toBeInViewport({ ratio: 0.9 });
});

test("a surah-file reciter recites ayah by ayah from one file, turns the page and changes speed and voice", async ({
  page,
}) => {
  await page.addInitScript(() => {
    localStorage.setItem("reader-tour", "1");
    localStorage.setItem("listening-reader", "maher-muaiqly");
  });
  await mushaf(page);
  const timings: string[] = [];
  await page.route("**/api/recitation/timing/**", (route) => {
    timings.push(new URL(route.request().url()).pathname);
    return route.fulfill({
      json: {
        ayas: [
          [1, 0],
          [2, 800],
          [3, 1600],
        ],
        start: null,
        end: null,
      },
    });
  });
  const files: string[] = [];
  await page.route("https://mirrors.quranicaudio.com/**", (route) => {
    files.push(route.request().url());
    return route.fulfill(silence(8000 * 30));
  });
  await page.route("https://everyayah.com/**", (route) => route.fulfill(silence(80000)));
  await page.setViewportSize({ width: 390, height: 844 });
  await page.goto("/#page-1");
  await button(page, "استماع").click();
  await expect(button(page, "نموذج: ١، وضع الاستماع")).toBeVisible();
  // The voice crosses into the next ayahs of the same file, and the third one is on the next page.
  await expect(button(page, "نموذج: ٢، وضع الاستماع")).toBeVisible();
  await expect(button(page, "نموذج: ٣، وضع الاستماع")).toBeVisible();
  await expect(page).toHaveURL(/\/page\/2(\?|$)/);
  expect(timings).toEqual(["/api/recitation/timing/maher-muaiqly/1"]);
  expect(new Set(files)).toEqual(
    new Set(["https://mirrors.quranicaudio.com/tvquran/maher_al_mu3aiqly/001.mp3"]),
  );

  // A step back turns the page even while paused; turning away then leaves the voice and offers the way back.
  await button(page, "إيقاف التلاوة مؤقّتًا").click();
  await button(page, "الآية السابقة").click();
  await expect(button(page, "نموذج: ٢، وضع الاستماع")).toBeVisible();
  await expect(page).toHaveURL(/\/page\/1(\?|$)/);
  await page.keyboard.press("ArrowLeft");
  await expect(page).toHaveURL(/\/page\/2(\?|$)/);
  await expect(button(page, "نموذج: ٢، عُد إلى موضع التلاوة")).toBeVisible();
  await button(page, "نموذج: ٢، عُد إلى موضع التلاوة").click();
  await expect(page).toHaveURL(/\/page\/1(\?|$)/);

  await button(page, "التكرار والسرعة").click();
  await button(page, "سرعة التلاوة، ١×").click();
  const sheet = page.getByRole("dialog", { name: "سرعة التلاوة" });
  await sheet.getByRole("button", { name: "١٫٥×" }).click();
  await expect(sheet.getByRole("button", { name: "١٫٥×" })).toHaveAttribute("aria-pressed", "true");
  await expect.poll(() => page.evaluate(() => localStorage.getItem("listening-speed"))).toBe("1.5");
  // A speed of the reader's own, between the buttons: none of them stays pressed, and 1.35 is kept as it is.
  for (let i = 0; i < 3; i++) await sheet.getByRole("button", { name: "أبطأ" }).click();
  await expect(sheet.getByRole("slider", { name: "سرعة التلاوة" })).toHaveAttribute(
    "aria-valuetext",
    "١٫٣٥×",
  );
  await expect(sheet.locator('[aria-pressed="true"]')).toHaveCount(0);
  await expect
    .poll(() => page.evaluate(() => localStorage.getItem("listening-speed")))
    .toBe("1.35");
  await sheet.getByRole("button", { name: "إغلاق" }).click();
  await expect(sheet).toHaveCount(0);
  await expect(button(page, "سرعة التلاوة، ١٫٣٥×")).toBeVisible();
  await button(page, "إنهاء التلاوة").click();
  await expect(button(page, "استماع")).toBeVisible();
  // An ended recitation leaves the system's media controls, which could otherwise start it again unseen.
  await expect.poll(() => page.evaluate(() => navigator.mediaSession.playbackState)).toBe("none");
});

test("an ayah is heard while it arrives, waits where its connection was cut, and goes on from there", async ({
  page,
}) => {
  await page.addInitScript((clip) => {
    localStorage.setItem("reader-tour", "1");
    localStorage.setItem("listening-reader", "husary");
    localStorage.setItem("listening-speed", "3");
    // page.route answers with a whole body at once: this host sends the first ayah as the test says, some seconds of
    // it before the connection is cut, and the rest when it is there again.
    const bytes = Uint8Array.from(atob(clip), (char) => char.charCodeAt(0));
    const asked: (string | null)[] = [];
    let back = () => {};
    const again = new Promise<void>((resolve) => {
      back = resolve;
    });
    Object.assign(window, { asked, back: () => back() });
    const { fetch } = window;
    window.fetch = async (input, init) => {
      // The app's own requests have no host.
      const { hostname } = new URL(String(input), location.href);
      if (hostname !== "everyayah.com") return fetch(input, init);
      const headers = { "Content-Type": "audio/mpeg", "Last-Modified": "Fri, 20 Jan 2023" };
      const answer = (body: BodyInit, status: number, length: number) =>
        new Response(body, { status, headers: { ...headers, "Content-Length": String(length) } });
      if (!String(input).endsWith("001001.mp3")) return answer(bytes, 200, bytes.length);
      const range = new Headers(init?.headers).get("range");
      asked.push(range);
      const cut = 120_000;
      if (range) {
        await again;
        return answer(bytes.slice(cut), 206, bytes.length - cut);
      }
      const first = new ReadableStream<Uint8Array>({
        start: (body) => body.enqueue(bytes.slice(0, cut)),
        pull: async (body) => {
          await new Promise((resolve) => setTimeout(resolve, 500));
          body.error(new TypeError("network error"));
        },
      });
      return answer(first, 200, bytes.length);
    };
  }, silentMp3(1250).toString("base64"));
  await mushaf(page);
  await page.setViewportSize({ width: 390, height: 844 });
  await page.goto("/#page-1");
  await button(page, "استماع").click();
  // Heard, though most of it is missing, and then without anything more to hear.
  await expect(button(page, "إيقاف التلاوة مؤقّتًا")).toBeVisible();
  const loading = page.getByLabel("جارٍ تحميل التلاوة…");
  await expect(loading).toHaveCount(0);
  await expect(loading).toBeVisible();
  await expect(button(page, "نموذج: ١، وضع الاستماع")).toBeVisible();
  await page.evaluate(() => (window as unknown as { back: () => void }).back());
  await expect(loading).toHaveCount(0);
  await expect(button(page, "نموذج: ٢، وضع الاستماع")).toBeVisible({ timeout: 20_000 });
  // Only what was missing was asked for again.
  expect(await page.evaluate(() => (window as unknown as { asked: string[] }).asked)).toEqual([
    null,
    "bytes=120000-",
  ]);
});

test("a repeated ayah stops the voice after its last time, and a passage picked in the listening screen keeps to it", async ({
  page,
}) => {
  await surahFile(page, [0, 800, 1600]);
  await page.setViewportSize({ width: 390, height: 844 });
  await page.goto("/#page-1");
  // The real media element: the voice goes back in the same file at the end of the ayah, twice, and then stops.
  await button(page, "استماع").click();
  await button(page, "التكرار والسرعة").click();
  await button(page, "الآية").click();
  await button(page, "مرتان").click();
  await page.keyboard.press("Escape");
  await expect(button(page, "التكرار والسرعة")).toBeFocused();
  const again = button(page, "كرّر مجددًا");
  await expect(again).toBeVisible();
  await expect(button(page, "متابعة التلاوة")).toBeVisible();
  await again.click();
  await expect(button(page, "إيقاف التلاوة مؤقّتًا")).toBeVisible();
  await expect(again).toBeVisible();
  // Another repeat, chosen while the voice waits, takes the place of the one that is offered.
  await button(page, "التكرار والسرعة").click();
  await button(page, "الآية").click();
  await expect(again).toHaveCount(0, { timeout: 1000 });
  await button(page, "إيقاف التكرار").click();
  await page.keyboard.press("Escape");

  await page.getByRole("button", { name: /، وضع الاستماع$/ }).click();
  await button(page, "تكرار").click();
  const start = page.getByRole("slider", { name: "بداية المقطع" });
  const end = page.getByRole("slider", { name: "نهاية المقطع" });
  await expect(start).toBeFocused();
  // The browser says a frame later that it moved the ayahs as the picker took the place of the controls. That is no
  // scroll of the reader's, for which the controls would stay away and the focus have nowhere to go.
  await page.evaluate(
    () => new Promise((done) => requestAnimationFrame(() => requestAnimationFrame(done))),
  );
  // Escape gives the picker up, and not the screen.
  await page.keyboard.press("Escape");
  await expect(start).toHaveCount(0);
  await expect(button(page, "تكرار")).toBeFocused();
  await button(page, "تكرار").click();
  await start.press("Home");
  await end.press("End");
  await end.press("ArrowRight");
  await button(page, "تم").click();
  // Of the three ayahs of the surah the slider holds the two that are repeated.
  const slider = page.getByRole("slider");
  await expect(slider).toHaveAttribute("min", "1");
  await expect(slider).toHaveAttribute("max", "2");
});

test("the page the recitation turns to keeps an open note and its draft", async ({ page }) => {
  // Time enough on the first page to write a note; the third ayah is on the second page.
  await surahFile(page, [0, 3000, 6000]);
  await page.setViewportSize({ width: 390, height: 844 });
  await page.goto("/#page-1");
  await button(page, "استماع").click();
  await expect(button(page, "إنهاء التلاوة")).toBeVisible();
  await page.locator('[data-ayah="1001"]').click();
  await button(page, "إضافة ملاحظة").click();
  const draft = page.getByRole("dialog", { name: "إضافة ملاحظة" }).getByRole("textbox");
  await draft.fill("ملاحظة لم تُحفظ بعد");
  await expect(page).toHaveURL(/\/page\/2(\?|$)/);
  await expect(draft).toHaveValue("ملاحظة لم تُحفظ بعد");
});

test("the dock's pause works at once, while «استماع» is still moving into it", async ({ page }) => {
  await surahFile(page, [0, 3000, 6000]);
  await page.setViewportSize({ width: 390, height: 844 });
  await page.goto("/#page-1");
  await button(page, "استماع").click();
  const pause = button(page, "إيقاف التلاوة مؤقّتًا");
  await expect(pause).toBeAttached();
  // Pressed where it is as soon as it is there, without waiting for the page to take taps again: a tap that
  // something over the page swallows while «استماع» moves would leave the recitation playing.
  await pause.click({ force: true });
  await expect(button(page, "متابعة التلاوة")).toBeVisible();
});

test("a recitation ended as soon as it started takes «استماع» back in one flight, and leaves nothing behind", async ({
  page,
}) => {
  await surahFile(page, [0, 3000, 6000]);
  // The most copies of «استماع» in flight at once, counted from the first.
  await page.addInitScript(() => {
    const counted = window as unknown as { flights: number };
    counted.flights = 0;
    new MutationObserver(() => {
      const now = document.querySelectorAll(".listen-ghost").length;
      counted.flights = Math.max(counted.flights, now);
    }).observe(document, { childList: true, subtree: true });
  });
  await page.setViewportSize({ width: 390, height: 844 });
  await page.goto("/#page-1");
  const listen = button(page, "استماع");
  await listen.click();
  const end = button(page, "إنهاء التلاوة");
  await expect(end).toBeAttached();
  // While «استماع» is still on its way into the dock.
  await end.click({ force: true });
  await expect(page.locator(".recitation-dock")).toHaveCount(0);
  await expect(page.locator(".listen-ghost")).toHaveCount(0);
  await expect(listen).toBeVisible();
  await expect(listen).toHaveCSS("opacity", "1");
  expect(await page.evaluate(() => (window as unknown as { flights: number }).flights)).toBe(1);
  // Neither button is left hidden under a flight that was stopped: the dock's comes up again too.
  await listen.click();
  await expect(button(page, "إيقاف التلاوة مؤقّتًا")).toHaveCSS("opacity", "1");
  await expect(page.locator(".listen-ghost")).toHaveCount(0);
});

test("the focus goes with «استماع» into the dock and back out of it", async ({ page }) => {
  await surahFile(page, [0, 3000, 6000]);
  await page.setViewportSize({ width: 390, height: 844 });
  await page.goto("/#page-1");
  const listen = button(page, "استماع");
  await listen.focus();
  await page.keyboard.press("Enter");
  // To the same control in its new place, not to the start of the page.
  await expect(button(page, "إيقاف التلاوة مؤقّتًا")).toBeFocused();
  await button(page, "إنهاء التلاوة").focus();
  await page.keyboard.press("Enter");
  await expect(listen).toBeFocused();
});

test("a recitation asked for just before the memorization never starts behind it", async ({
  page,
}) => {
  const timings = await surahFile(page, [0, 800, 1600]);
  const recitation = await watchRecitation(page);
  // From «استماع» on, the code of every feature waits, the player's included, until it is released.
  const chunks = await holdChunks(page);
  await page.setViewportSize({ width: 390, height: 844 });
  await page.goto("/#page-1");
  await expect(button(page, "استماع")).toBeVisible();
  chunks.start();
  await button(page, "استماع").click();
  await expect.poll(() => chunks.held.length).toBeGreaterThan(0);
  await button(page, "المصحف").click();
  await page.getByRole("menuitem", { name: "وضع الحفظ" }).click();
  chunks.release();
  await expect(button(page, "أدوات الحفظ")).toBeVisible();
  // The player arrived, and the «استماع» that waited for it has been dropped.
  await expect.poll(recitation.made).toBe(true);
  expect(await recitation.started()).toBe(false);
  expect(timings).toEqual([]);
  await expect(button(page, "إنهاء التلاوة")).toHaveCount(0);
});

test("listening from an ayah ends the automatic scroll", async ({ page }) => {
  await surahFile(page, [0, 3000, 6000]);
  await page.goto("/#page-1");
  await button(page, "التمرير التلقائي").click();
  await expect(button(page, "إنهاء التمرير التلقائي")).toBeVisible();
  await page.locator('[data-ayah="1001"]').first().click();
  await button(page, "استمع من هنا").click();
  await expect(button(page, "إنهاء التلاوة")).toBeVisible();
  await expect(button(page, "إنهاء التمرير التلقائي")).toHaveCount(0);
});

for (const vertical of ["1", "0"])
  test(`the text mushaf goes along with the voice until the reader scrolls away, vertical ${vertical}`, async ({
    page,
  }) => {
    await surahFile(page, [0, 1500, 3000], true);
    await page.addInitScript((value) => {
      localStorage.setItem("reader-mode", "text");
      localStorage.setItem("reader-tip-text", "1");
      localStorage.setItem("reader-vertical", value);
    }, vertical);
    await page.setViewportSize({ width: 390, height: 844 });
    await page.goto("/page/1");
    const ayah = (key: number) => page.locator(`.text-ayah[data-row="${key}"]`);
    // Each fills the window: only one of them can be in it.
    await expect(ayah(1001)).toBeInViewport({ ratio: 0.6 });
    await button(page, "استماع").click();
    await expect(button(page, "نموذج: ٢، وضع الاستماع")).toBeVisible();
    await expect(ayah(1002)).toBeInViewport({ ratio: 0.6 });
    // On the next page.
    await expect(button(page, "نموذج: ٣، وضع الاستماع")).toBeVisible();
    await expect(page).toHaveURL(/\/page\/2(\?|$)/);
    await expect(ayah(1003)).toBeInViewport({ ratio: 0.6 });

    // Away from the ayah the text stays where the reader took it, whatever the voice does.
    if (vertical === "1") await ayah(1001).evaluate((el) => el.scrollIntoView());
    else await page.keyboard.press("ArrowRight");
    await expect(button(page, "نموذج: ٣، عُد إلى موضع التلاوة")).toBeVisible();
    await button(page, "إيقاف التلاوة مؤقّتًا").click();
    await button(page, "الآية السابقة").click();
    await expect(button(page, "نموذج: ٢، عُد إلى موضع التلاوة")).toBeVisible();
    await expect(ayah(1001)).toBeInViewport({ ratio: 0.6 });

    await button(page, "نموذج: ٢، عُد إلى موضع التلاوة").click();
    await expect(ayah(1002)).toBeInViewport({ ratio: 0.6 });
    await expect(button(page, "نموذج: ٢، وضع الاستماع")).toBeVisible();
  });

const ayahOf = (page: Page, key: number) => page.locator(`.text-ayah[data-row="${key}"]`);

/** The text mushaf, whose three ayahs fill the window each; the second is on its first page. */
async function openText(page: Page, starts: number[], vertical: string, long = true) {
  await surahFile(page, starts, long);
  await page.addInitScript((value) => {
    localStorage.setItem("reader-mode", "text");
    localStorage.setItem("reader-tip-text", "1");
    localStorage.setItem("reader-vertical", value);
  }, vertical);
  await page.goto("/page/1");
}

/** Once the text has stood still for some frames: a glide to another ayah would have begun. */
const atRest = (page: Page, what = ".text-mushaf") =>
  page
    .locator(what)
    .first()
    .evaluate(async (row) => {
      let still = 0;
      for (let at = Number.NaN; still < 30; ) {
        await new Promise(requestAnimationFrame);
        const now = row.getBoundingClientRect().top;
        still = now === at ? still + 1 : 0;
        at = now;
      }
    });

for (const [vertical, width, height] of [
  ["1", 390, 844],
  ["0", 390, 844],
  // Beside the drawn page.
  ["1", 1280, 620],
  ["0", 1280, 620],
] as const)
  test(`a place the reader goes to is not left for the voice on the same page, vertical ${vertical}, ${width} px`, async ({
    page,
  }) => {
    await page.setViewportSize({ width, height });
    await openText(page, [0, 1500, 28_000], vertical);
    await page.route("**/api/mushaf/search?*", (route) =>
      route.fulfill({
        json: {
          total: 2,
          ayahs: [1, 2].map((ayah) => ({
            surah: 1,
            ayah,
            key: 1000 + ayah,
            page: 1,
            text: `نتيجة ${ayah}`,
            section: 1,
          })),
        },
      }),
    );
    const goTo = async (ayah: number) => {
      await button(page, "البحث").click();
      await page.getByRole("textbox").fill("نتيجة");
      await page.getByText(`نتيجة ${ayah}`).click();
      await expect(page.getByRole("textbox")).toHaveCount(0);
    };
    await button(page, "استماع").click();
    await expect(ayahOf(page, 1002)).toBeInViewport({ ratio: 0.6 });

    await goTo(1);
    await expect(button(page, "نموذج: ٢، عُد إلى موضع التلاوة")).toBeVisible();
    await atRest(page);
    await expect(ayahOf(page, 1001)).toBeInViewport({ ratio: 0.6 });

    // The ayah being recited itself: the reader goes along with it again. The jump has put the bars away.
    await page.keyboard.press("Escape");
    await goTo(2);
    await expect(button(page, "نموذج: ٢، وضع الاستماع")).toBeVisible();
    await expect(ayahOf(page, 1002)).toBeInViewport({ ratio: 0.6 });
  });

for (const vertical of ["1", "0"])
  test(`the end of the automatic scroll does not go back to an ayah left behind, vertical ${vertical}`, async ({
    page,
  }) => {
    await page.setViewportSize({ width: 390, height: 844 });
    await openText(page, [0, 1500, 28_000], vertical);
    await button(page, "استماع").click();
    await expect(ayahOf(page, 1002)).toBeInViewport({ ratio: 0.6 });
    await button(page, "إيقاف التلاوة مؤقّتًا").click();
    await button(page, "الأدوات").click();
    await button(page, "التمرير التلقائي").click();
    await expect(button(page, "إنهاء التمرير التلقائي")).toBeVisible();
    await ayahOf(page, 1001).evaluate((el) => el.scrollIntoView());
    await button(page, "إنهاء التمرير التلقائي").click();
    await expect(button(page, "نموذج: ٢، عُد إلى موضع التلاوة")).toBeVisible();
    await atRest(page);
    await expect(ayahOf(page, 1001)).toBeInViewport({ ratio: 0.6 });
  });

for (const vertical of ["1", "0"])
  test(`a page still on its way to the voice does not come once the reader has scrolled away, vertical ${vertical}`, async ({
    page,
  }) => {
    await page.setViewportSize({ width: 390, height: 844 });
    await openText(page, [0, 1500, 3000], vertical);
    const second = await hold(page, 2);
    await page.reload();
    await button(page, "استماع").click();
    await expect(button(page, /^نموذج: ٣/)).toBeVisible();
    await ayahOf(page, 1001).evaluate((el) => el.scrollIntoView());
    await expect(button(page, "نموذج: ٣، عُد إلى موضع التلاوة")).toBeVisible();
    const arrived = page.waitForResponse("**/api/mushaf/page/2");
    second.release();
    await (await arrived).finished();
    await atRest(page);
    await expect(page).toHaveURL(/\/page\/1(\?|$)/);
    await expect(ayahOf(page, 1001)).toBeInViewport({ ratio: 0.6 });

    await button(page, "نموذج: ٣، عُد إلى موضع التلاوة").click();
    await expect(ayahOf(page, 1003)).toBeInViewport({ ratio: 0.6 });
    await expect(page).toHaveURL(/\/page\/2(\?|$)/);
  });

/** Holds the reader's voice, made by `new Audio()`, for [recite]; after [surahFile]. */
async function holdVoice(page: Page) {
  // In parts, as the host answers: an element goes to a place in nothing else.
  const { body, headers, contentType } = silence(8000 * 30);
  await page.route("https://mirrors.quranicaudio.com/**", (route) => {
    const [, from = "0"] = /bytes=(\d+)/.exec(route.request().headers().range ?? "") ?? [];
    const start = Number(from);
    return route.fulfill({
      status: 206,
      contentType,
      headers: {
        ...headers,
        "Accept-Ranges": "bytes",
        "Content-Range": `bytes ${start}-${body.length - 1}/${body.length}`,
      },
      body: body.subarray(start),
    });
  });
  await page.addInitScript(() => {
    const voices: HTMLAudioElement[] = [];
    const Voice = window.Audio;
    Object.assign(window, {
      voices,
      Audio: class extends Voice {
        constructor(src?: string) {
          super(src);
          voices.push(this);
        }
      },
    });
  });
}

/** The voice is heard: before that, it starts from the beginning of its ayah whatever [recite] says. */
const heard = (page: Page) =>
  page.waitForFunction(() =>
    (window as unknown as { voices: HTMLAudioElement[] }).voices.some(
      (voice) => !voice.paused && voice.currentTime > 0.1,
    ),
  );

/** The voice goes on to [seconds] of its file at once. */
const recite = (page: Page, seconds: number) =>
  page.evaluate((at) => {
    for (const voice of (window as unknown as { voices: HTMLAudioElement[] }).voices)
      if (voice.src) voice.currentTime = at;
  }, seconds);

// The ayahs of [openText] begin when a test says so ([recite]): 1001 at 0, 1002 at 10 and 1003 at 20 seconds.
const slowly = [0, 10_000, 20_000];

/** The text mushaf with the voice at its first ayah, and [held] pages that do not answer until they are released. */
async function reciteText(page: Page, vertical: string, held: number[] = [], long = true) {
  await page.setViewportSize({ width: 390, height: 844 });
  await openText(page, slowly, vertical, long);
  await holdVoice(page);
  const holds = await Promise.all(held.map((n) => hold(page, n)));
  await page.reload();
  await button(page, "استماع").click();
  await expect(button(page, "نموذج: ١، وضع الاستماع")).toBeVisible();
  await heard(page);
  return holds.map(({ release }, i) => async () => {
    const arrived = page.waitForResponse(`**/api/mushaf/page/${held[i]}`);
    release();
    await (await arrived).finished();
    await atRest(page);
  });
}

/**
 * Goes to page [n] as a link in the address does. The address names it from then on, before it has come: it is here once
 * it is in the window.
 */
async function askFor(page: Page, n: number) {
  await page.evaluate((to) => {
    history.pushState({}, "", `/page/${to}`);
    dispatchEvent(new PopStateEvent("popstate", { state: null }));
  }, n);
}

for (const vertical of ["1", "0"]) {
  test(`a page the reader asked for comes though the voice reaches another one first, vertical ${vertical}`, async ({
    page,
  }) => {
    const [release] = await reciteText(page, vertical, [40]);
    await askFor(page, 40);
    await recite(page, 20);
    await expect(button(page, /^نموذج: ٣/)).toBeVisible();
    await release?.();
    await expect(page.locator(".text-mushaf[data-page='40']")).toBeAttached();
    await expect(page).toHaveURL(/\/page\/40(\?|$)/);
    await expect(button(page, "نموذج: ٣، عُد إلى موضع التلاوة")).toBeVisible();
  });

  test(`the ayah is shown once its late page has come, vertical ${vertical}`, async ({ page }) => {
    const [release] = await reciteText(page, vertical, [2]);
    await recite(page, 10);
    await expect(ayahOf(page, 1002)).toBeInViewport({ ratio: 0.6 });
    await recite(page, 20);
    await expect(button(page, "نموذج: ٣، وضع الاستماع")).toBeVisible();
    await release?.();
    await expect(ayahOf(page, 1003)).toBeInViewport({ ratio: 0.6 });
    await expect(page).toHaveURL(/\/page\/2(\?|$)/);
  });

  test(`a text being scrolled is not taken to the next ayah, vertical ${vertical}`, async ({
    page,
  }) => {
    await reciteText(page, vertical);
    await recite(page, 10);
    await expect(ayahOf(page, 1002)).toBeInViewport({ ratio: 0.6 });
    await atRest(page);
    // A hand that goes back to the first ayah, and lifts as the voice reaches the third.
    await ayahOf(page, 1001).evaluate(async (row) => {
      const scroller = row.closest(".reader-text");
      if (!scroller) throw new Error("The text does not scroll");
      for (let frame = 0; !document.querySelector('[aria-label^="نموذج: ٣"]'); frame++) {
        scroller.scrollTop += row.getBoundingClientRect().top - 80 + (frame % 2 ? 1 : -1);
        await new Promise(requestAnimationFrame);
        if (frame !== 5) continue;
        for (const voice of (window as unknown as { voices: HTMLAudioElement[] }).voices)
          if (voice.src) voice.currentTime = 20;
      }
    });
    await expect(button(page, "نموذج: ٣، عُد إلى موضع التلاوة")).toBeVisible();
    await atRest(page);
    await expect(ayahOf(page, 1001)).toBeInViewport({ ratio: 0.6 });
  });
}

for (const how of ["steps back", "ends the recitation"])
  test(`a page on its way to the voice does not come once the reader ${how}`, async ({ page }) => {
    const [release] = await reciteText(page, "0", [2]);
    await recite(page, 10);
    await expect(ayahOf(page, 1002)).toBeInViewport({ ratio: 0.6 });
    await recite(page, 20);
    await expect(button(page, "نموذج: ٣، وضع الاستماع")).toBeVisible();
    if (how === "steps back") {
      await button(page, "الآية السابقة").click();
      await expect(button(page, "نموذج: ٢، وضع الاستماع")).toBeVisible();
    } else {
      await button(page, "إنهاء التلاوة").click();
      await expect(button(page, "استماع")).toBeVisible();
    }
    await release?.();
    await expect(page).toHaveURL(/\/page\/1(\?|$)/);
    await expect(ayahOf(page, 1002)).toBeInViewport({ ratio: 0.6 });
  });

test("the ayah a sleep timer stops before is not scrolled to", async ({ page }) => {
  await reciteText(page, "1");
  await button(page, "نموذج: ١، وضع الاستماع").click();
  await button(page, "مؤقّت النوم").click();
  await button(page, "ربع ساعة").click();
  // Out of the listening screen, back to the text it covered.
  await page.keyboard.press("Escape");
  await expect(ayahOf(page, 1001)).toBeInViewport({ ratio: 0.6 });
  await page.clock.setFixedTime(Date.now() + 3_600_000);
  await recite(page, 9.9);
  await expect(button(page, "نموذج: ٢، عُد إلى موضع التلاوة")).toBeVisible();
  await atRest(page);
  await expect(ayahOf(page, 1001)).toBeInViewport({ ratio: 0.6 });
});

/** The drawn mushaf with the voice at its first ayah; page [held] does not answer until it is released. */
async function reciteDrawn(
  page: Page,
  vertical: string,
  held = 0,
  size = { width: 390, height: 844 },
) {
  await page.setViewportSize(size);
  await surahFile(page, slowly);
  await holdVoice(page);
  await page.addInitScript((value) => localStorage.setItem("reader-vertical", value), vertical);
  const { release } = await hold(page, held);
  await page.goto("/page/1");
  await button(page, "استماع").click();
  await heard(page);
  return release;
}

test("the way back to the voice is not lost to a scroll that comes to rest before its page is here", async ({
  page,
}) => {
  const release = await reciteDrawn(page, "1", 2);
  await askFor(page, 40);
  await expect(page).toHaveURL(/\/page\/40(\?|$)/);
  await expect(button(page, "نموذج: ١، عُد إلى موضع التلاوة")).toBeVisible();
  await recite(page, 20);
  await button(page, "نموذج: ٣، عُد إلى موضع التلاوة").click();
  await page
    .locator("[data-continuous]")
    .evaluate((el) => el.scrollBy({ top: el.clientHeight, behavior: "instant" }));
  await expect(page.locator("[data-page='41']")).toBeInViewport({ ratio: 0.6 });
  await atRest(page, "[data-page='41']");
  release();
  await expect(page).toHaveURL(/\/page\/2(\?|$)/);
  await expect(page.locator("[data-page='2']")).toBeInViewport({ ratio: 0.6 });
});

test("a page the reader asked for that did not come leaves them with the voice where it is", async ({
  page,
}) => {
  await reciteDrawn(page, "0");
  await page.route("**/api/mushaf/page/40", (route) => route.abort());
  await askFor(page, 40);
  await expect(button(page, "إعادة المحاولة")).toBeVisible();
  await askFor(page, 1);
  await expect(page.locator("[data-page='1']")).toBeInViewport();
  await recite(page, 20);
  await expect(page).toHaveURL(/\/page\/2(\?|$)/);
  await expect(button(page, "نموذج: ٣، وضع الاستماع")).toBeVisible();
});

test("a page asked for is not left for the voice that went on in sight of the reader meanwhile", async ({
  page,
}) => {
  // Short ayahs: the first page shows both of its own.
  const [release] = await reciteText(page, "0", [40], false);
  await askFor(page, 40);
  await recite(page, 10);
  await expect(button(page, /^نموذج: ٢/)).toBeVisible();
  await release?.();
  await expect(page).toHaveURL(/\/page\/40(\?|$)/);
  await expect(button(page, "نموذج: ٢، عُد إلى موضع التلاوة")).toBeVisible();
  await recite(page, 20);
  await expect(button(page, "نموذج: ٣، عُد إلى موضع التلاوة")).toBeVisible();
  await expect(page).toHaveURL(/\/page\/40(\?|$)/);
});

test("the end of the recitation leaves the reader and the address at the page they scrolled to", async ({
  page,
}) => {
  await reciteDrawn(page, "1", 2);
  await askFor(page, 40);
  await expect(button(page, "نموذج: ١، عُد إلى موضع التلاوة")).toBeVisible();
  await recite(page, 20);
  await button(page, "نموذج: ٣، عُد إلى موضع التلاوة").click();
  await page
    .locator("[data-continuous]")
    .evaluate((el) => el.scrollBy({ top: el.clientHeight, behavior: "instant" }));
  await expect(page.locator("[data-page='41']")).toBeInViewport({ ratio: 0.6 });
  await atRest(page, "[data-page='41']");
  await button(page, "إنهاء التلاوة").click();
  await expect(page).toHaveURL(/\/page\/41(\?|$)/);
});

test("the automatic scroll keeps the page from a voice still on its way back", async ({ page }) => {
  const [release] = await reciteText(page, "0", [2]);
  await askFor(page, 40);
  await expect(button(page, "نموذج: ١، عُد إلى موضع التلاوة")).toBeVisible();
  await recite(page, 20);
  await button(page, "نموذج: ٣، عُد إلى موضع التلاوة").click();
  await button(page, "الأدوات").click();
  await button(page, "التمرير التلقائي").click();
  await button(page, "إيقاف التمرير التلقائي").click();
  await release?.();
  await expect(page).toHaveURL(/\/page\/40(\?|$)/);
});

test("the automatic scroll keeps two facing pages from a voice still on its way back", async ({
  page,
}) => {
  // It scrolls one page at a time: the layout changes with it.
  const release = await reciteDrawn(page, "0", 2, { width: 1280, height: 720 });
  await askFor(page, 40);
  await expect(button(page, "نموذج: ١، عُد إلى موضع التلاوة")).toBeVisible();
  await recite(page, 20);
  await button(page, "نموذج: ٣، عُد إلى موضع التلاوة").click();
  await button(page, "التمرير التلقائي").click();
  await button(page, "إيقاف التمرير التلقائي").click();
  const arrived = page.waitForResponse("**/api/mushaf/page/2");
  release();
  await (await arrived).finished();
  await atRest(page, "[data-page]");
  await expect(page).toHaveURL(/\/page\/40(\?|$)/);
});

for (const by of ["the way back", "a link"])
  test(`the text opens at the page of ${by} that was asked for on the drawn page`, async ({
    page,
  }) => {
    const release = await reciteDrawn(page, "1", 2);
    await askFor(page, 40);
    await expect(page.locator("[data-page='40']")).toBeInViewport({ ratio: 0.6 });
    await recite(page, 20);
    const back = button(page, "نموذج: ٣، عُد إلى موضع التلاوة");
    await expect(back).toBeVisible();
    if (by === "a link") await askFor(page, 2);
    else await back.click();
    await button(page, "المصحف").click();
    await page.getByRole("menuitem", { name: "المصحف النصي" }).click();
    await expect(page.locator(".text-column [data-page='40']")).toBeInViewport();
    release();
    await expect(ayahOf(page, 1003)).toBeInViewport();
    await expect(page).toHaveURL(/\/page\/2\?mode=text$/);
    await expect(button(page, "نموذج: ٣، وضع الاستماع")).toBeVisible();
  });

test("another mode while the way back is on its way keeps the address of the page on screen", async ({
  page,
}) => {
  await reciteDrawn(page, "0", 2);
  await askFor(page, 40);
  await expect(page.locator("[data-page='40']")).toBeInViewport({ ratio: 0.6 });
  await recite(page, 20);
  await button(page, "نموذج: ٣، عُد إلى موضع التلاوة").click();
  await button(page, "المصحف").click();
  // The tafsir, which the voice never turns: its page does not come any more.
  await page.getByRole("menuitem", { name: "التفسير" }).click();
  await expect(page).toHaveURL(/\/page\/40\?mode=tafsir$/);
  await expect(button(page, "نموذج: ٣، عُد إلى موضع التلاوة")).toBeVisible();
});

test("a place scrolled to before a page asked for came is not gone back to later", async ({
  page,
}) => {
  const release = await reciteDrawn(page, "1", 2);
  const asked = await hold(page, 40);
  await askFor(page, 40);
  await page
    .locator("[data-continuous]")
    .evaluate((el) => el.scrollBy({ top: el.clientHeight, behavior: "instant" }));
  await atRest(page, "[data-continuous] > *");
  asked.release();
  await expect(page.locator("[data-page='40']")).toBeInViewport({ ratio: 0.6 });
  await recite(page, 20);
  await button(page, "نموذج: ٣، عُد إلى موضع التلاوة").click();
  await button(page, "إنهاء التلاوة").click();
  await expect(button(page, "استماع")).toBeVisible();
  const arrived = page.waitForResponse("**/api/mushaf/page/2");
  release();
  await (await arrived).finished();
  await atRest(page, "[data-page]");
  await expect(page).toHaveURL(/\/page\/40(\?|$)/);
});

for (const vertical of ["1", "0"])
  test(`an ayah chosen beside the text on its way to the voice keeps the reader there, vertical ${vertical}`, async ({
    page,
  }) => {
    await page.setViewportSize({ width: 1280, height: 620 });
    await openText(page, slowly, vertical);
    await holdVoice(page);
    await page.reload();
    await button(page, "استماع").click();
    await heard(page);
    await expect(ayahOf(page, 1001)).toBeInViewport();
    await atRest(page);
    // Chosen as soon as the text moves, on the page beside it.
    await page.evaluate(async () => {
      const text = document.querySelector(".text-pane");
      const number = document.querySelector<HTMLElement>(".page-pane [data-ayah='1001']");
      if (!text || !number) throw new Error("No page beside the text");
      const from = text.scrollTop;
      for (const voice of (window as unknown as { voices: HTMLAudioElement[] }).voices)
        if (voice.src) voice.currentTime = 10;
      while (Math.abs(text.scrollTop - from) < 20) await new Promise(requestAnimationFrame);
      number.click();
    });
    await page.keyboard.press("Escape");
    await atRest(page);
    await expect(ayahOf(page, 1001)).toBeInViewport({ ratio: 0.6 });
    await expect(button(page, "نموذج: ٢، عُد إلى موضع التلاوة")).toBeVisible();
    await recite(page, 20);
    await expect(button(page, "نموذج: ٣، عُد إلى موضع التلاوة")).toBeVisible();
    await expect(page).toHaveURL(/\/page\/1(\?|$)/);
  });

test("another direction of the pages does not take back a reader who left the voice", async ({
  page,
}) => {
  await reciteText(page, "1");
  await recite(page, 10);
  await expect(ayahOf(page, 1002)).toBeInViewport({ ratio: 0.6 });
  await atRest(page);
  await ayahOf(page, 1001).evaluate((el) => el.scrollIntoView());
  await expect(button(page, "نموذج: ٢، عُد إلى موضع التلاوة")).toBeVisible();
  await button(page, "الإعدادات").click();
  await button(page, "القراءة والصفحات").click();
  await page.getByRole("radio", { name: "أفقية" }).click();
  await expect(page.getByRole("radio", { name: "أفقية" })).toBeChecked();
  await atRest(page);
  await expect(page.locator(".text-column")).toHaveCount(0);
  await expect(ayahOf(page, 1001)).toBeInViewport({ ratio: 0.6 });
  await page.keyboard.press("Escape");
  await expect(button(page, "نموذج: ٢، عُد إلى موضع التلاوة")).toBeVisible();
});

test("a wheel that turns has the text before it scrolls, and lets go of it when nothing does", async ({
  page,
}) => {
  await reciteText(page, "1");
  const moved = await page.locator(".reader-text").evaluate(async (scroller) => {
    const from = scroller.scrollTop;
    const reached = () => document.querySelector('[aria-label^="نموذج: ٢"]') !== null;
    for (const voice of (window as unknown as { voices: HTMLAudioElement[] }).voices)
      if (voice.src) voice.currentTime = 10;
    // Without a scroll, as at the end of a text.
    for (let after = 0; after < 10; ) {
      scroller.dispatchEvent(new WheelEvent("wheel", { deltaY: 1, bubbles: true }));
      await new Promise(requestAnimationFrame);
      if (reached()) after++;
    }
    return scroller.scrollTop - from;
  });
  expect(moved).toBe(0);
  await expect(ayahOf(page, 1002)).toBeInViewport({ ratio: 0.6 });
});

test.describe("on a touch screen", () => {
  test.use({ hasTouch: true });

  test("a finger lifted from the text lets go of it, though another rests beside it", async ({
    page,
  }) => {
    await reciteText(page, "1");
    const touch = await page.context().newCDPSession(page);
    // The points of an event are the ones that come or lift.
    const send = (type: "touchStart" | "touchEnd", ...touchPoints: { x: number; y: number }[]) =>
      touch.send("Input.dispatchTouchEvent", {
        type,
        touchPoints: touchPoints.map((point) => ({ ...point, id: point.y })),
      });
    // Beside the words, and on the top bar.
    const [text, bar] = [
      { x: 3, y: 400 },
      { x: 195, y: 4 },
    ];
    expect(
      await page.evaluate(
        ([a, b]) =>
          [a, b].map((at) =>
            Boolean(at && document.elementFromPoint(at.x, at.y)?.closest(".reader-text")),
          ),
        [text, bar],
      ),
    ).toEqual([true, false]);
    await send("touchStart", text);
    await send("touchStart", bar);
    await send("touchEnd", text);
    await recite(page, 10);
    await expect(button(page, /^نموذج: ٢/)).toBeVisible();
    await expect(ayahOf(page, 1002)).toBeInViewport({ ratio: 0.6 });
    await send("touchEnd", bar);
  });
});

test("the next key goes on from the reader's page after the voice's own did not load", async ({
  page,
}) => {
  await page.setViewportSize({ width: 390, height: 844 });
  await surahFile(page, slowly);
  await holdVoice(page);
  await page.route("**/api/mushaf/page/2", (route) => route.abort());
  await page.goto("/page/1");
  await button(page, "استماع").click();
  await heard(page);
  await recite(page, 20);
  await expect(button(page, "نموذج: ٣، عُد إلى موضع التلاوة")).toBeVisible();
  await page.unroute("**/api/mushaf/page/2");
  await page.keyboard.press("ArrowLeft");
  await expect(page).toHaveURL(/\/page\/2(\?|$)/);
});

test("the tafsir mode stays on its page while the voice goes on, and the dock offers the way back", async ({
  page,
}) => {
  await surahFile(page, [0, 800, 1600]);
  await page.addInitScript(() => localStorage.setItem("reader-mode", "tafsir"));
  await page.setViewportSize({ width: 390, height: 844 });
  await page.goto("/page/1");
  await button(page, "استماع").click();
  await expect(button(page, "نموذج: ٣، عُد إلى موضع التلاوة")).toBeVisible();
  await expect(page).toHaveURL(/\/page\/1(\?|$)/);
  await button(page, "نموذج: ٣، عُد إلى موضع التلاوة").click();
  await expect(page).toHaveURL(/\/page\/2(\?|$)/);
  await expect(button(page, "نموذج: ٣، وضع الاستماع")).toBeVisible();
});

test("a page the recitation could not turn to leaves the way back, which tries it again", async ({
  page,
}) => {
  await surahFile(page, [0, 800, 1600]);
  await page.setViewportSize({ width: 390, height: 844 });
  // The second page cannot be loaded until the connection comes back.
  let offline = true;
  let attempts = 0;
  await page.route("**/api/mushaf/page/2", (route) => {
    attempts++;
    return offline ? route.abort("internetdisconnected") : route.fallback();
  });
  await page.goto("/#page-1");
  await button(page, "استماع").click();
  const back = button(page, "نموذج: ٣، عُد إلى موضع التلاوة");
  await expect(back).toBeVisible();
  await expect(page).toHaveURL(/\/page\/1(\?|$)/);
  // A way back that fails again stays offered.
  const before = attempts;
  await back.click();
  await expect.poll(() => attempts).toBeGreaterThan(before);
  await expect(back).toBeVisible();
  await expect(page).toHaveURL(/\/page\/1(\?|$)/);
  offline = false;
  await back.click();
  await expect(page).toHaveURL(/\/page\/2(\?|$)/);
  await expect(button(page, "نموذج: ٣، وضع الاستماع")).toBeVisible();
});

test("the automatic scroll started while the player loads keeps the recitation from starting", async ({
  page,
}) => {
  const timings = await surahFile(page, [0, 800, 1600]);
  const recitation = await watchRecitation(page);
  const chunks = await holdChunks(page);
  await page.goto("/#page-1");
  // The scroll's own bar loads now, so only the player waits below.
  await button(page, "التمرير التلقائي").click();
  await button(page, "إنهاء التمرير التلقائي").click();
  await expect(button(page, "استماع")).toBeVisible();
  chunks.start();
  await button(page, "استماع").click();
  await expect.poll(() => chunks.held.length).toBeGreaterThan(0);
  await button(page, "التمرير التلقائي").click();
  await expect(button(page, "إنهاء التمرير التلقائي")).toBeVisible();
  chunks.release();
  // The player arrived, and the «استماع» that waited for it has been dropped.
  await expect.poll(recitation.made).toBe(true);
  expect(await recitation.started()).toBe(false);
  expect(timings).toEqual([]);
  await expect(button(page, "إنهاء التلاوة")).toHaveCount(0);
  await expect(button(page, "إنهاء التمرير التلقائي")).toBeVisible();
});
