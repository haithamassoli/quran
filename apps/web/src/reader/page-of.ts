import { readData } from "./data";
import type { Ayah, Catalog } from "./types";

/** The page of an ayah, by counting the ayahs of the surahs before it and then those of the pages. */
function counted({ surahs }: Catalog, pages: number[], surah: number, ayah: number) {
  if (ayah < 1 || ayah > (surahs[surah - 1]?.count ?? 0)) return undefined;
  let left = ayah;
  for (const { count } of surahs.slice(0, surah - 1)) left += count;
  for (const [i, count] of pages.entries()) {
    left -= count;
    if (left <= 0) return i + 1;
  }
}

/** The stretch of each surah on [page]; nothing with a catalog that does not count the ayahs of its pages. */
export function ayahsOfPage({ surahs, pages }: Catalog, page: number) {
  const count = pages?.[page - 1];
  if (!pages || !count) return undefined;
  // The ayahs of the mushaf before the page, and with it.
  const before = pages.slice(0, page - 1).reduce((sum, ayahs) => sum + ayahs, 0);
  const until = before + count;
  const found: { surah: number; first: number; last: number }[] = [];
  let start = 0;
  for (const info of surahs) {
    const first = Math.max(1, before - start + 1);
    const last = Math.min(info.count, until - start);
    if (first <= last) found.push({ surah: info.surah, first, last });
    start += info.count;
  }
  return found;
}

// For a catalog without the counts of its pages, of a mushaf downloaded before they were added or still in the
// browser's cache: the page of every ayah from the texts of them all, which that download has. Loaded once, when a page
// is first needed that such a catalog does not give, and read at once after that.
let pageIndex: Promise<Map<number, number>> | undefined;
let pageTable: Map<number, number> | undefined;
export function pageOf(
  catalog: Catalog,
  surah: number,
  ayah: number,
): number | Promise<number | undefined> | undefined {
  if (catalog.pages) return counted(catalog, catalog.pages, surah, ayah);
  const info = catalog.surahs[surah - 1];
  // A surah starts on its page, and one that ends there has all its ayahs on it.
  if (info && (ayah === 1 || info.end === info.page)) return info.page;
  if (pageTable) return pageTable.get(surah * 1000 + ayah);
  pageIndex ??= readData<Ayah[]>("texts/ayahs").then(
    (rows) => {
      pageTable = new Map(rows.map((row) => [row.key, row.page]));
      return pageTable;
    },
    (error) => {
      // A failed lookup is asked again at the next ayah.
      pageIndex = undefined;
      throw error;
    },
  );
  return pageIndex.then(
    (pages) => pages.get(surah * 1000 + ayah),
    () => undefined,
  );
}
