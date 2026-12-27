import { afterEach, beforeEach, expect, it, vi } from "vitest";
import { GET } from "@/app/api/similar/[part]/route";
import { listSurahs } from "@/lib/quran";

/** The server's own answer, from the reviewed table. */
const answer = (url: string) =>
  GET(new Request(`https://quran.test${url}`), {
    params: Promise.resolve({ part: url.split("/").at(-1) ?? "" }),
  });

// What was read is kept by the modules: each test starts without it.
beforeEach(() => vi.resetModules());
afterEach(() => vi.unstubAllGlobals());

it("says of every ayah what the table does", async () => {
  vi.stubGlobal("fetch", answer);
  const { loadPlaces } = await import("./table");
  const { has } = await loadPlaces();
  // The table, which would answer for a list that does not come, is out of reach from here on.
  vi.resetModules();
  vi.stubGlobal("fetch", async (url: string) => {
    if (url !== "/api/similar/cards") throw new Error(`Asked for ${url}`);
    return answer(url);
  });
  const { hasCards } = await import("./cards");
  const keys = listSurahs().flatMap(({ number, ayahCount }) =>
    Array.from({ length: ayahCount }, (_, i) => number * 1000 + i + 1),
  );
  const wrong: number[] = [];
  for (const key of keys) if ((await hasCards(key)) !== has(key)) wrong.push(key);
  expect(wrong).toEqual([]);
  expect([await hasCards(2058), await hasCards(108001)]).toEqual([true, false]);
});

it("asks the table offline in a mushaf downloaded before there was a list", async () => {
  vi.stubGlobal("fetch", async () => {
    throw new TypeError("Failed to fetch");
  });
  vi.stubGlobal("caches", {
    open: async () => ({ put: async () => {} }),
    match: async (url: string) => (url === "/api/similar/places" ? answer(url) : undefined),
  });
  const { hasCards } = await import("./cards");
  expect([await hasCards(2058), await hasCards(108001)]).toEqual([true, false]);
});
