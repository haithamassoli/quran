import { afterEach, beforeEach, describe, expect, it, vi } from "vitest";
import type { Ayah, Catalog } from "./types";

/** Two surahs on four pages; the second begins on the page the first ends on. */
const surahs = [
  { surah: 1, name: "الأولى", page: 1, end: 2, count: 7, title: 0, place: 0 },
  { surah: 2, name: "الثانية", page: 2, end: 4, count: 5, title: 0, place: 0 },
];
const older: Catalog = { surahs, juz: [], quarters: [], books: [] };
const catalog: Catalog = { ...older, pages: [4, 4, 3, 1] };
const placed = [
  [1, 1, 1],
  [1, 4, 1],
  [1, 5, 2],
  [1, 7, 2],
  [2, 1, 2],
  [2, 2, 3],
  [2, 4, 3],
  [2, 5, 4],
] as const;

let pageOf: typeof import("./page-of").pageOf;
let ayahsOfPage: typeof import("./page-of").ayahsOfPage;
beforeEach(async () => {
  // The index is kept by the module: each test starts without it.
  vi.resetModules();
  // Offline, with whatever the test downloaded before.
  vi.stubGlobal("fetch", async () => {
    throw new TypeError("Failed to fetch");
  });
  ({ pageOf, ayahsOfPage } = await import("./page-of"));
});
afterEach(() => vi.unstubAllGlobals());

it("the ayahs of a page are counted by surah, where one ends on it and another begins", () => {
  expect(ayahsOfPage(catalog, 1)).toEqual([{ surah: 1, first: 1, last: 4 }]);
  expect(ayahsOfPage(catalog, 2)).toEqual([
    { surah: 1, first: 5, last: 7 },
    { surah: 2, first: 1, last: 1 },
  ]);
  expect(ayahsOfPage(catalog, 4)).toEqual([{ surah: 2, first: 5, last: 5 }]);
  expect(ayahsOfPage(older, 1)).toBeUndefined();
});

describe("the page of an ayah", () => {
  it("is counted from the catalog, at once", () => {
    for (const [surah, ayah, page] of placed) expect(pageOf(catalog, surah, ayah)).toBe(page);
    for (const [surah, ayah] of [
      [1, 0],
      [1, 8],
      [2, 6],
      [3, 1],
    ] as const)
      expect(pageOf(catalog, surah, ayah)).toBeUndefined();
  });

  it("comes offline from the index of a mushaf downloaded before the catalog had the counts", async () => {
    const rows = placed.map(
      ([surah, ayah, page]): Partial<Ayah> => ({ key: surah * 1000 + ayah, page }),
    );
    const caches = {
      match: async (url: string, { cacheName }: MultiCacheQueryOptions) =>
        url === "/api/mushaf/lookup" && cacheName === "aywabayan-reader-v1"
          ? Response.json(rows)
          : undefined,
    };
    vi.stubGlobal("window", { caches });
    vi.stubGlobal("caches", caches);
    for (const [surah, ayah, page] of placed) expect(await pageOf(older, surah, ayah)).toBe(page);
    // Read once, it answers at once.
    expect(pageOf(older, 2, 4)).toBe(3);
  });
});
