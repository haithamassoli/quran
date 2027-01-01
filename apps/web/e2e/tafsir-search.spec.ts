import { expect, type Page, test } from "@playwright/test";
import { catalog, hold, lines, mushaf, pageOf } from "./reader";

// Long enough that the passage found is far below the top of the study sheet that opens on it.
const sentences = Array.from({ length: 40 }, (_, i) => `هذه الجملة رقم ${i + 1} من التفسير.`);
const found = "هذه الجملة رقم ٣٥ من التفسير.";
const books = [
  { book: 1, name: "كتاب أول", author: "مؤلف" },
  { book: 2, name: "كتاب ثان", author: "مؤلف" },
];

/** The answer of the server: one ayah, found in the 35th sentence of the first of [books]. */
const answer = (books: number[]) => ({
  topics: [{ id: 1, name: "موضوع تجريبي", parent: null, ayahs: [1001, 1] }],
  ranking: [1001, 5],
  hits: [
    {
      key: 1001,
      page: 1,
      book: books[0],
      others: books.slice(1),
      snippet: {
        text: found,
        highlights: [4, 10],
        cutStart: true,
        cutEnd: true,
        // The letters of the sentence (segmentKey of shared/core): no spaces, ASCII digits.
        segment: "هذهالجملةرقم35منالتفسير.",
      },
    },
  ],
  expansions: [],
  suggestion: null,
});

/** The reader without a data pack, as in the other specs. [asked] collects what the server is asked to search. */
async function reader(page: Page, asked: URLSearchParams[] = []) {
  await mushaf(page, {
    catalog: () => ({ ...catalog(), books }),
    page: (id) => pageOf(id, { words: [] }),
    tafsir: () => ({ 1001: sentences.join(" ") }),
    search: () => ({ ayahs: [], total: 0 }),
    "tafsir-search": (id, _key, query) => {
      if (id) return;
      asked.push(query);
      return answer(query.get("books")?.split(",").map(Number) ?? [1, 2]);
    },
  });
}

async function search(page: Page, text: string) {
  await page.getByRole("button", { name: "البحث", exact: true }).click();
  const sheet = page.getByRole("dialog", { name: "البحث" });
  await sheet.getByRole("textbox").fill(text);
  return sheet;
}

/** From a question to the passage that speaks of it, in the book the reader chose. */
test("a result in the tafsirs opens its book at the passage", async ({ page }) => {
  const asked: URLSearchParams[] = [];
  await reader(page, asked);
  await page.goto("/surah/1");
  const sheet = await search(page, "الجملة");
  await expect(sheet.getByRole("button", { name: /موضوع تجريبي/ })).toBeVisible();
  const row = sheet.getByRole("button", { name: /هذه الجملة رقم ٣٥/ });
  await expect(row).toContainText("كتاب أول");

  await sheet.getByRole("button", { name: "في التفاسير (١)", exact: true }).click();
  await sheet.getByRole("button", { name: "الكتب: كل الكتب" }).click();
  await page.getByRole("menuitemcheckbox", { name: "كتاب ثان" }).click();
  await page.keyboard.press("Escape");
  await expect(row).toContainText("كتاب ثان");
  expect(asked.at(-1)?.get("books")).toBe("2");

  await row.click();
  const study = page.getByRole("dialog", { name: /^تفسير/ });
  await expect(study.getByRole("button", { name: "كتاب ثان", pressed: true })).toBeVisible();
  await expect(study.locator("[data-segment]").filter({ hasText: "رقم ٣٥ من" })).toBeInViewport();
});

/** The request that wakes the server (navigation/search.tsx) says nothing of the reader, and the search does without it. */
test("the server is asked to get ready once each time the search opens", async ({ page }) => {
  await reader(page);
  const asked: string[] = [];
  await page.route("**/api/mushaf/tafsir-search/ready**", (route) => {
    asked.push(route.request().url());
    return route.abort("internetdisconnected");
  });
  await page.goto("/surah/1");
  await expect(page.getByRole("button", { name: "البحث", exact: true })).toBeVisible();
  expect(asked).toEqual([]);
  const sheet = await search(page, "الجمل");
  await sheet.getByRole("textbox").pressSequentially("ة");
  await expect(sheet.getByRole("button", { name: /هذه الجملة رقم ٣٥/ })).toBeVisible();
  expect(asked).toEqual([new URL("/api/mushaf/tafsir-search/ready", page.url()).href]);
  await page.keyboard.press("Escape");
  await expect(sheet).toHaveCount(0);
  await search(page, "الجملة");
  await expect.poll(() => asked.length).toBe(2);
});

test("a result whose page is on its way does not take the place of a note opened meanwhile", async ({
  page,
}) => {
  await reader(page);
  const { hits, ...rest } = answer([1, 2]);
  await page.route("**/api/mushaf/tafsir-search?*", (route) =>
    route.fulfill({ json: { ...rest, hits: hits.map((hit) => ({ ...hit, page: 50 })) } }),
  );
  const far = await hold(page, 50);
  await page.goto("/surah/1");
  const button = (name: string) => page.getByRole("button", { name, exact: true });
  const ayah = page.locator("[data-page='1'] [data-ayah]");
  // The sheet that would take the note's place is here already: it would do so together with the page.
  await ayah.click();
  await page.getByRole("button", { name: /^تفسير الآية/ }).click();
  await expect(page.getByRole("dialog", { name: /^تفسير/ })).toBeVisible();
  await button("إغلاق").click();
  const sheet = await search(page, "الجملة");
  await sheet.getByRole("button", { name: /هذه الجملة رقم ٣٥/ }).click();
  await expect(sheet).toHaveCount(0);
  await ayah.click();
  await button("إضافة ملاحظة").click();
  await page.locator("textarea").fill("ملاحظة للاختبار");
  far.release();
  // The page turns under the note.
  await expect(page.locator("[data-page='50']")).toHaveCount(1);
  await button("حفظ").click();
  await expect(button("تعديل الملاحظة")).toBeVisible();
});

/** «تفسير الجلالين» as a download leaves it, with one sentence for every ayah, and the reader opened again on it. */
async function withDownloadedBook(page: Page) {
  await page.goto("/surah/1");
  await expect(page.getByRole("button", { name: "البحث", exact: true })).toBeVisible();
  await page.evaluate(
    (text) =>
      new Promise<void>((resolve, reject) => {
        const request = indexedDB.open("aywabayan-tafsir", 1);
        request.onupgradeneeded = () => {
          request.result.createObjectStore("chapters");
          request.result.createObjectStore("complete");
        };
        request.onerror = () => reject(request.error);
        request.onsuccess = () => {
          const tx = request.result.transaction(["chapters", "complete"], "readwrite");
          for (let surah = 1; surah <= 114; surah++)
            tx.objectStore("chapters").put({ passages: [text], verses: { 1: 0 } }, [81, surah]);
          tx.objectStore("complete").put(true, 81);
          tx.oncomplete = () => {
            request.result.close();
            resolve();
          };
          tx.onabort = () => reject(tx.error);
        };
      }),
    "الشفاعة بإذن الله.",
  );
  await page.reload();
}

/**
 * A book downloaded before this search existed has no index: the worker builds it at the first search, and the book is
 * then found without a connection.
 */
test("a downloaded tafsir is searched in the browser, without a connection", async ({ page }) => {
  await reader(page);
  await withDownloadedBook(page);
  await page.route("**/api/mushaf/tafsir-search?*", (route) => route.abort("internetdisconnected"));
  const sheet = await search(page, "الشفاعة");
  await expect(sheet.getByRole("button", { name: /الشفاعة بإذن الله/ }).first()).toContainText(
    "تفسير الجلالين",
  );
  await expect(sheet.getByText("هذه نتائج الكتب التي نزّلتها.")).toBeVisible();
});

test.describe("with the service worker", () => {
  test.use({ serviceWorkers: "allow" });

  /** The whole download, of a mushaf of synthetic pages: what the reader and the search need is then in this browser. */
  test("the downloaded reader opens and searches the downloaded tafsirs without a connection", async ({
    page,
    context,
  }) => {
    // A downloaded page has the pictures of its lines in it.
    const image =
      "data:image/svg+xml,<svg xmlns='http://www.w3.org/2000/svg' width='20' height='20'/>";
    const print = (id: string) =>
      pageOf(id, { lines: lines(8).map((line) => (line.empty ? line : { ...line, image })) });
    await mushaf(page, { print, lookup: () => [], texts: () => ({}) }, context);
    await context.route("**/api/mushaf/fonts/**", (route) => route.fulfill({ body: "" }));
    await withDownloadedBook(page);
    // Used before the download, the search has its worker in the list of what the page loaded.
    await search(page, "الشفاعة");
    const found = page.getByRole("button", { name: /الشفاعة بإذن الله/ }).first();
    await expect(found).toBeVisible();
    await page.keyboard.press("Escape");
    await page.getByRole("button", { name: "الإعدادات", exact: true }).click();
    await page.getByRole("button", { name: "القراءة والصفحات", exact: true }).click();
    await page.getByRole("button", { name: "تنزيل المصحف للقراءة دون اتصال" }).click();
    await expect(page.getByText("المصحف متاح دون اتصال")).toBeVisible({ timeout: 25_000 });
    // What no page has asked for yet: the frames of the other themes, and the texts of the quarters in the index.
    const kept = await page.evaluate(async () => {
      const cache = await caches.open("aywabayan-reader-v1");
      return (await cache.keys()).map((request) => new URL(request.url).pathname);
    });
    for (const style of ["green", "blue", "lapis", "purple", "pink", "red", "onyx", "turquoise"])
      for (const frame of ["surah", "ayah", "page"])
        for (const light of ["", "_night"])
          expect(kept).toContain(`/api/mushaf/frames/${style}/${frame}${light}.webp`);
    expect(kept).toContain("/api/mushaf/texts/quarters");

    await context.unrouteAll();
    await context.setOffline(true);
    await page.goto("/page/3");
    await expect(page.locator("[data-page='3'] [data-word]")).toBeVisible();
    await search(page, "الشفاعة");
    await expect(found).toBeVisible();
  });
});

test("a book deleted while its results show leaves the filter", async ({ page }) => {
  const asked: URLSearchParams[] = [];
  await reader(page, asked);
  await withDownloadedBook(page);
  const sheet = await search(page, "الشفاعة");
  await sheet.getByRole("button", { name: /^في التفاسير/ }).click();
  await sheet.getByRole("button", { name: "الكتب: كل الكتب" }).click();
  await page.getByRole("menuitemcheckbox", { name: "تفسير الجلالين" }).click();
  await page.keyboard.press("Escape");
  await expect(sheet.getByRole("button", { name: "الكتب: تفسير الجلالين" })).toBeVisible();

  // What a deletion that waited behind a download does once its turn comes (study/manager.tsx).
  await page.evaluate(
    () =>
      new Promise<void>((resolve, reject) => {
        const request = indexedDB.open("aywabayan-tafsir", 1);
        request.onerror = () => reject(request.error);
        request.onsuccess = () => {
          const tx = request.result.transaction("complete", "readwrite");
          tx.objectStore("complete").delete(81);
          tx.oncomplete = () => {
            request.result.close();
            window.dispatchEvent(new Event("tafsir-change"));
            resolve();
          };
          tx.onabort = () => reject(tx.error);
        };
      }),
  );
  await expect(sheet.getByRole("button", { name: "الكتب: كل الكتب" })).toBeVisible();
  await expect(sheet.getByRole("button", { name: /هذه الجملة رقم ٣٥/ })).toBeVisible();
});
