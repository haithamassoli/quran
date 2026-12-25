import type { Page } from "@playwright/test";

// Synthetic geometry and labels exercise the reader in CI without a data pack.
export async function reader(page: Page) {
  // The table of similar passages, without any of the synthetic page's ayahs.
  await page.route("**/api/similar/*", (route) =>
    route.fulfill({ contentType: "text/plain", body: "1\t2:58:1-5/2.3,7:161:1-6/2.3.4\tضابط\n" }),
  );
  await page.route("**/api/mushaf/**", async (route) => {
    const url = new URL(route.request().url());
    const [, , , name, id] = url.pathname.split("/");
    if (name === "catalog")
      return route.fulfill({
        json: {
          surahs: [{ surah: 1, page: 1, end: 604, name: "نموذج", count: 1, title: 0, place: 0 }],
          juz: [{ juz: 1, page: 1, name: "جزء", surah: 1, ayah: 1 }],
          quarters: [],
          books: [{ book: 1, name: "كتاب", author: "مؤلف" }],
        },
      });
    if (name === "page") {
      const number = Number(id);
      return route.fulfill({
        json: {
          page: number,
          surahs: [1],
          juz: 1,
          ayahs: [{ surah: 1, ayah: 1, key: 1001, page: number, text: "نص تجريبي", section: 1 }],
          lines: Array.from({ length: 15 }, (_, i) => ({
            line: i + 1,
            type: 3,
            empty: Number(i !== 7),
          })),
          words: [
            {
              key: 1001001,
              surah: 1,
              ayah: 1,
              word: 1,
              line: 8,
              text: "نموذج",
              left: 0.4,
              right: 0.6,
            },
          ],
          rects: [],
          markers: [{ key: 1001, line: 8, x: 0.3, y: 0.5 }],
          headers: [],
        },
      });
    }
    if (name === "lines" || name === "ornaments" || name === "frames")
      return route.fulfill({
        contentType: "image/svg+xml",
        body: '<svg xmlns="http://www.w3.org/2000/svg" width="20" height="20"><circle cx="10" cy="10" r="2"/></svg>',
      });
    if (name === "fonts") return route.abort();
    if (name === "tafsir") return route.fulfill({ json: { 1001: "تفسير تجريبي" } });
    if (name === "study") return route.fulfill({ json: { word: { meaning: "معنى تجريبي" } } });
    return route.fulfill({ status: 404 });
  });
}
