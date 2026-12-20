import { readData } from "./data";
import type { Ayah, Catalog } from "./types";

// The page of every ayah, from the index the search and the listening screen share; loaded once, when a
// recitation first needs a page that the catalog alone does not give, and read at once after that.
let pageIndex: Promise<Map<number, number>> | undefined;
let pageTable: Map<number, number> | undefined;
export function pageOf(
  catalog: Catalog,
  surah: number,
  ayah: number,
): number | Promise<number | undefined> | undefined {
  const info = catalog.surahs[surah - 1];
  // A surah starts on its page, and one that ends there has all its ayahs on it.
  if (info && (ayah === 1 || info.end === info.page)) return info.page;
  if (pageTable) return pageTable.get(surah * 1000 + ayah);
  pageIndex ??= readData<Ayah[]>("lookup").then(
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
