import { expect, type Page, test } from "@playwright/test";

// Long enough that the passage found is far below the top of the study sheet that opens on it.
const sentences = Array.from({ length: 40 }, (_, i) => `هذه الجملة رقم ${i + 1} من التفسير.`);
const found = "هذه الجملة رقم ٣٥ من التفسير.";
const catalog = {
  surahs: [{ surah: 1, page: 1, end: 604, name: "نموذج", count: 1, title: 0, place: 0 }],
  juz: [{ juz: 1, page: 1, name: "جزء", surah: 1, ayah: 1 }],
  quarters: [],
  books: [
    { book: 1, name: "كتاب أول", author: "مؤلف" },
    { book: 2, name: "كتاب ثان", author: "مؤلف" },
  ],
};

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
  await page.route("**/api/mushaf/**", async (route) => {
    const url = new URL(route.request().url());
    const [, , , name, id] = url.pathname.split("/");
    if (name === "catalog") return route.fulfill({ json: catalog });
    if (name === "page")
      return route.fulfill({
        json: {
          page: Number(id),
          surahs: [1],
          juz: 1,
          ayahs: [
            { surah: 1, ayah: 1, key: 1001, page: Number(id), text: "نص تجريبي", section: 1 },
          ],
          lines: Array.from({ length: 15 }, (_, i) => ({
            line: i + 1,
            type: 3,
            empty: Number(i !== 7),
          })),
          words: [],
          rects: [],
          markers: [{ key: 1001, line: 8, x: 0.3, y: 0.5 }],
          headers: [],
        },
      });
    if (name === "lines" || name === "ornaments")
      return route.fulfill({
        contentType: "image/svg+xml",
        body: '<svg xmlns="http://www.w3.org/2000/svg" width="20" height="20"><circle cx="10" cy="10" r="2"/></svg>',
      });
    if (name === "tafsir") return route.fulfill({ json: { 1001: sentences.join(" ") } });
    if (name === "search") return route.fulfill({ json: { ayahs: [], total: 0 } });
    if (name === "tafsir-search" && !id) {
      asked.push(url.searchParams);
      const books = url.searchParams.get("books")?.split(",").map(Number) ?? [1, 2];
      return route.fulfill({ json: answer(books) });
    }
    if (name === "fonts") return route.abort();
    return route.fulfill({ status: 404 });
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

/**
 * A book downloaded before this search existed has no index: the worker builds it at the first search, and the book is
 * then found without a connection.
 */
test("a downloaded tafsir is searched in the browser, without a connection", async ({ page }) => {
  await reader(page);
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
  await page.route("**/api/mushaf/tafsir-search?*", (route) => route.abort("internetdisconnected"));
  const sheet = await search(page, "الشفاعة");
  await expect(sheet.getByRole("button", { name: /الشفاعة بإذن الله/ }).first()).toContainText(
    "تفسير الجلالين",
  );
  await expect(sheet.getByText("هذه نتائج الكتب التي نزّلتها.")).toBeVisible();
});
