import { expect, type Page, test } from "@playwright/test";
import { watchRecitation } from "./watch-recitation";

// The recitation in the mushaf with a reciter that has one file per surah, without a data pack or the network: a
// synthetic surah of three ayahs on two pages, one silent surah file and its timings.

function silentClip(samples: number) {
  // An 8 kHz, 8-bit silent WAV: 8000 samples a second.
  const clip = Buffer.alloc(44 + samples);
  clip.write("RIFF");
  clip.writeUInt32LE(clip.length - 8, 4);
  clip.write("WAVEfmt ", 8);
  clip.writeUInt32LE(16, 16);
  clip.writeUInt16LE(1, 20);
  clip.writeUInt16LE(1, 22);
  clip.writeUInt32LE(8000, 24);
  clip.writeUInt32LE(8000, 28);
  clip.writeUInt16LE(1, 32);
  clip.writeUInt16LE(8, 34);
  clip.write("data", 36);
  clip.writeUInt32LE(samples, 40);
  clip.fill(128, 44);
  return clip;
}

const pageOf: Record<number, number> = { 1001: 1, 1002: 1, 1003: 2 };

async function mushaf(page: Page) {
  await page.route("**/api/mushaf/**", async (route) => {
    const url = new URL(route.request().url());
    const [, , , name, id] = url.pathname.split("/");
    if (name === "catalog")
      return route.fulfill({
        json: {
          surahs: [{ surah: 1, page: 1, end: 2, name: "نموذج", count: 3, title: 0, place: 0 }],
          juz: [{ juz: 1, page: 1, name: "جزء", surah: 1, ayah: 1 }],
          quarters: [],
          books: [],
        },
      });
    if (name === "lookup")
      return route.fulfill({
        json: Object.entries(pageOf).map(([key, number]) => ({
          key: Number(key),
          surah: 1,
          ayah: Number(key) % 1000,
          page: number,
          text: "نص",
          section: 1,
          normalized: "نص",
        })),
      });
    if (name === "page") {
      const number = Number(id);
      const ayahs = Object.entries(pageOf)
        .filter(([, at]) => at === number)
        .map(([key]) => ({
          surah: 1,
          ayah: Number(key) % 1000,
          key: Number(key),
          page: number,
          text: `آية ${key}`,
          section: 1,
        }));
      return route.fulfill({
        json: {
          page: number,
          surahs: [1],
          juz: 1,
          ayahs,
          lines: Array.from({ length: 15 }, (_, i) => ({ line: i + 1, type: 3, empty: 1 })),
          words: [],
          rects: [],
          // Each ayah's medallion opens its sheet.
          markers: ayahs.map(({ key }, i) => ({ key, line: i + 1, x: 0.5, y: 0.5 })),
          headers: [],
        },
      });
    }
    if (name === "ornaments")
      return route.fulfill({
        contentType: "image/svg+xml",
        body: '<svg xmlns="http://www.w3.org/2000/svg" width="20" height="20"/>',
      });
    return route.fulfill({ status: 404 });
  });
}

const button = (page: Page, name: string) => page.getByRole("button", { name, exact: true });

/** Maher Al-Muaiqly's surah file, silent, with its ayahs starting at [starts] milliseconds. */
async function surahFile(page: Page, starts: number[]) {
  await page.addInitScript(() => {
    localStorage.setItem("reader-tour", "1");
    // The study tip, under the top bar, covers the first ayah's medallion that some of these tests tap.
    localStorage.setItem("reader-tip-study", "1");
    localStorage.setItem("listening-reader", "maher-muaiqly");
  });
  await mushaf(page);
  const timings: string[] = [];
  await page.route("**/api/recitation/timing/**", (route) => {
    timings.push(route.request().url());
    return route.fulfill({
      json: { ayas: starts.map((start, i) => [i + 1, start]), start: null, end: null },
    });
  });
  await page.route("https://mirrors.quranicaudio.com/**", (route) =>
    route.fulfill({
      contentType: "audio/wav",
      headers: { "Access-Control-Allow-Origin": "*" },
      body: silentClip(8000 * 30),
    }),
  );
  return timings;
}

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
    return route.fulfill({
      contentType: "audio/wav",
      headers: { "Access-Control-Allow-Origin": "*" },
      body: silentClip(8000 * 30),
    });
  });
  await page.route("https://everyayah.com/**", (route) =>
    route.fulfill({
      contentType: "audio/wav",
      headers: { "Access-Control-Allow-Origin": "*" },
      body: silentClip(80000),
    }),
  );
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

  await button(page, "القارئ والسرعة، ١×").click();
  const sheet = page.getByRole("dialog", { name: "القارئ والسرعة" });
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
  await expect(sheet.getByRole("radio")).toHaveCount(57);
  await sheet.getByRole("textbox", { name: "ابحث عن قارئ" }).fill("العفاسي");
  await expect(sheet.getByRole("radio")).toHaveCount(2);
  await sheet.getByRole("textbox", { name: "ابحث عن قارئ" }).fill("لا أحد");
  await expect(sheet.getByText("لا يوجد قارئ بهذا الاسم.")).toBeVisible();
  await sheet.getByRole("button", { name: "مسح البحث" }).click();
  // The radio is drawn by its row, which is what a pointer clicks.
  const alafasy = page.getByRole("radio", { name: /^مشاري راشد العفاسي تُبثّ/ });
  await sheet.locator("label").filter({ has: alafasy }).click();
  await expect(alafasy).toBeChecked();
  await sheet.getByRole("button", { name: "إغلاق" }).click();
  await expect(sheet).toHaveCount(0);
  await expect(button(page, "القارئ والسرعة، ١٫٣٥×")).toBeVisible();
  await expect(page.getByText("مشاري راشد العفاسي")).toBeVisible();
  await button(page, "إنهاء التلاوة").click();
  await expect(button(page, "استماع")).toBeVisible();
  // An ended recitation leaves the system's media controls, which could otherwise start it again unseen.
  await expect.poll(() => page.evaluate(() => navigator.mediaSession.playbackState)).toBe("none");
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
  await expect(page).toHaveURL(/\/page\/2(\?|$)/, { timeout: 15_000 });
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
  await page.setViewportSize({ width: 390, height: 844 });
  await page.goto("/#page-1");
  await expect(button(page, "استماع")).toBeVisible();
  // From here on the code of every feature, the player's included, arrives late.
  await page.route("**/_next/static/chunks/**", async (route) => {
    await new Promise((resolve) => setTimeout(resolve, 1500));
    await route.continue();
  });
  await button(page, "استماع").click();
  await button(page, "المصحف").click();
  await page.getByRole("menuitem", { name: "وضع الحفظ" }).click();
  await expect(button(page, "أدوات الحفظ")).toBeVisible({ timeout: 15_000 });
  // The player arrived, and the «استماع» that waited for it has been dropped.
  await expect.poll(recitation.made, { timeout: 15_000 }).toBe(true);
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

test("the text mushaf stays on its page while the voice goes on, and the dock offers the way back", async ({
  page,
}) => {
  await surahFile(page, [0, 800, 1600]);
  await page.setViewportSize({ width: 390, height: 844 });
  await page.goto("/#page-1");
  await button(page, "المصحف").click();
  await page.getByRole("menuitem", { name: "المصحف النصي" }).click();
  await button(page, "استماع").click();
  await expect(button(page, "نموذج: ٣، عُد إلى موضع التلاوة")).toBeVisible({ timeout: 10_000 });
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
  await expect(back).toBeVisible({ timeout: 10_000 });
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

/**
 * Holds the code of every feature asked for between `start` and `release`: the player that «استماع» asks for stays
 * pending meanwhile. `held` lists the requests waiting, to show that one was.
 */
async function holdChunks(page: Page) {
  const held: (() => void)[] = [];
  let holding = false;
  await page.route("**/_next/static/chunks/**", async (route) => {
    if (holding) await new Promise<void>((resolve) => held.push(resolve));
    await route.continue();
  });
  return {
    held,
    start: () => {
      holding = true;
    },
    release: () => {
      holding = false;
      for (const go of held.splice(0)) go();
    },
  };
}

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
