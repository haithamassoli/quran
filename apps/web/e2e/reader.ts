import { type BrowserContext, expect, type Locator, type Page } from "@playwright/test";

// Synthetic geometry and labels exercise the reader in CI without a data pack.

/** A mushaf of one surah of [count] ayahs. */
export const catalog = (count = 1) => ({
  surahs: [{ surah: 1, page: 1, end: 604, name: "نموذج", count, title: 0, place: 0 }],
  juz: [{ juz: 1, page: 1, name: "جزء", surah: 1, ayah: 1 }],
  quarters: [],
  books: [{ book: 1, name: "كتاب", author: "مؤلف" }],
});

/** The 15 lines of a page, empty but for those of [written]. */
export const lines = (...written: number[]) =>
  Array.from({ length: 15 }, (_, i) => ({
    line: i + 1,
    type: 3,
    empty: Number(!written.includes(i + 1)),
  }));

/** Page [id]: one ayah and its one word on line 8, but for what [changes] says instead. */
export const pageOf = (id: string, changes: object = {}) => ({
  page: Number(id),
  surahs: [1],
  juz: 1,
  ayahs: [{ surah: 1, ayah: 1, key: 1001, page: Number(id), text: "نص تجريبي", section: 1 }],
  lines: lines(8),
  words: [
    { key: 1001001, surah: 1, ayah: 1, word: 1, line: 8, text: "نموذج", left: 0.4, right: 0.6 },
  ],
  rects: [],
  markers: [{ key: 1001, line: 8, x: 0.3, y: 0.5 }],
  headers: [],
  ...changes,
});

/** What is written about that ayah and its word. */
export const texts = {
  tafsir: () => ({ 1001: "تفسير تجريبي" }),
  study: () => ({ word: { meaning: "معنى تجريبي" } }),
};

/** What the pack answers to the address after the name in it. Nothing is a 404. */
type Answer = (id: string, key: string, query: URLSearchParams) => unknown;

/**
 * Stands in for the pack: its catalog, pages and pictures, and by name what [answers] adds or says instead.
 *
 * It fails the test when a message is missing, a feature drawn without the messages it needs (src/i18n/full.tsx) for
 * one: the reader sees a key in place of the text, and next-intl says so on the console alone.
 *
 * A test that lets the service worker run gives the [context] of the page: only its routes see the worker's requests.
 */
export async function mushaf(
  page: Page,
  answers: Record<string, Answer> = {},
  context: Page | BrowserContext = page,
) {
  page.on("console", (message) =>
    expect.soft(message.text()).not.toMatch(/MISSING_MESSAGE|FORMATTING_ERROR/),
  );
  const pack: Record<string, Answer> = {
    catalog: () => catalog(),
    page: (id) => pageOf(id),
    ...answers,
  };
  await context.route("**/api/mushaf/**", (route) => {
    const { pathname, searchParams } = new URL(route.request().url());
    const [, , , name = "", id = "", key = ""] = pathname.split("/");
    if (name === "lines" || name === "ornaments" || name === "frames")
      return route.fulfill({
        contentType: "image/svg+xml",
        body: '<svg xmlns="http://www.w3.org/2000/svg" width="20" height="20"><circle cx="10" cy="10" r="2"/></svg>',
      });
    if (name === "fonts") return route.abort();
    const json = pack[name]?.(id, key, searchParams);
    return route.fulfill(json ? { json } : { status: 404 });
  });
}

/** The scholars' [table] of similar passages, and which ayahs of surah 1 have a card in it: a digit for each. */
export async function similar(page: Page, table: string, cards: string) {
  await page.route("**/api/similar/*", (route) =>
    route.fulfill({
      contentType: "text/plain",
      body: route.request().url().endsWith("/cards") ? `${cards}\n${"0\n".repeat(113)}` : table,
    }),
  );
}

/** The whole of it, answered in the [context] that [mushaf] speaks of. */
export async function reader(page: Page, context: Page | BrowserContext = page) {
  // Without any of the synthetic page's ayahs.
  await similar(page, "1\t2:58:1-5/2.3,7:161:1-6/2.3.4\tضابط\n", "0");
  await mushaf(page, texts, context);
}

/**
 * A reader who saves data, for whom nothing is loaded ahead (src/reader/preload.ts): the code that a test holds back is
 * then still to come when it opens something.
 */
export const savesData = (page: Page) =>
  page.addInitScript(() =>
    Object.defineProperty(navigator, "connection", { value: { saveData: true } }),
  );

/** What tells the reader, in the page or in an open sheet, that what they asked for is on its way. */
export const coming = (within: Page | Locator) =>
  within.getByRole("status").filter({ hasText: "جارٍ التحميل" });

/** Holds every answer for page [number] after the first [answered], until told to let them go. */
export async function hold(page: Page, number: number, answered = 0) {
  let release = () => {};
  const held = new Promise<void>((resolve) => {
    release = resolve;
  });
  let asked = 0;
  await page.route(`**/api/mushaf/page/${number}`, async (route) => {
    if (++asked > answered) await held;
    await route.fallback();
  });
  return { release, asked: () => asked };
}

/**
 * Leaves the session the page opened with, until [left] holds. The reader takes keys some milliseconds after its
 * buttons are there, too few for a person and enough for a test to press in between: it presses again. In plain reading
 * Escape only shows the bars.
 */
export const leaveSession = (page: Page, left: () => Promise<void>) =>
  expect(async () => {
    await page.keyboard.press("Escape");
    await left();
  }).toPass({ timeout: 10_000 });
