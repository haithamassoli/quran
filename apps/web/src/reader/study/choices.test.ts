import { afterEach, beforeEach, describe, expect, it, vi } from "vitest";

// A fresh module for each case: the answer is read once per visit.
async function load(saved: unknown) {
  const store = new Map<string, string>();
  if (saved !== undefined) store.set("aywabayan.tafsir", JSON.stringify(saved));
  vi.stubGlobal("localStorage", {
    getItem: (key: string) => store.get(key) ?? null,
    setItem: (key: string, value: string) => store.set(key, value),
  });
  vi.resetModules();
  const { takeQuranOnly } = await import("./choices");
  return { takeQuranOnly, stored: () => JSON.parse(store.get("aywabayan.tafsir") ?? "null") };
}

describe("the Quran text alone, now the text mushaf", () => {
  beforeEach(() => vi.resetModules());
  afterEach(() => vi.unstubAllGlobals());

  it("is taken once from an old selection, which keeps its books", async () => {
    const { takeQuranOnly, stored } = await load({ books: [1, 0], only: true });
    expect(takeQuranOnly()).toBe(true);
    // The reader may ask again while it starts.
    expect(takeQuranOnly()).toBe(true);
    expect(stored()).toEqual({ books: [1, 0] });
  });
  it("is not there for a selection of tafsirs, which stays as it is", async () => {
    const { takeQuranOnly, stored } = await load({ books: [2], only: false });
    expect(takeQuranOnly()).toBe(false);
    expect(stored()).toEqual({ books: [2], only: false });
  });
  it("is not there without a selection", async () => {
    const { takeQuranOnly, stored } = await load(undefined);
    expect(takeQuranOnly()).toBe(false);
    expect(stored()).toBeNull();
  });
});
