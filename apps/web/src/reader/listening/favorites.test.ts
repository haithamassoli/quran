import { afterEach, beforeEach, expect, it, vi } from "vitest";

const stored = new Map<string, string>();
let writable = true;
vi.mock("../settings", () => ({
  recall: (key: string) => stored.get(key) ?? null,
  remember: (key: string, value: string) => {
    if (writable) stored.set(key, value);
  },
}));
const key = "listening-favorite-reciters";
const ids = () => JSON.parse(stored.get(key) ?? "[]");

beforeEach(() => {
  stored.clear();
  writable = true;
  vi.resetModules();
  vi.stubGlobal("window", new EventTarget());
});
afterEach(() => vi.unstubAllGlobals());

it("keeps what another tab starred in the meantime, and an id this version does not know", async () => {
  stored.set(key, JSON.stringify(["newer"]));
  const { toggleStar } = await import("./favorites");
  toggleStar("reciters", "husary");
  stored.set(key, JSON.stringify([...ids(), "alafasy"]));
  toggleStar("reciters", "husary");
  expect(ids()).toEqual(["newer", "alafasy"]);
  toggleStar("reciters", "minshawi");
  expect(ids()).toEqual(["newer", "alafasy", "minshawi"]);
});

it("keeps every star of the visit where the browser cannot save them", async () => {
  writable = false;
  const { currentFavorites, toggleStar } = await import("./favorites");
  toggleStar("reciters", "husary");
  toggleStar("reciters", "alafasy");
  toggleStar("excerpts", "abkar-20-37");
  expect(currentFavorites()).toEqual({
    reciters: ["husary", "alafasy"],
    excerpts: ["abkar-20-37"],
    radio: [],
  });
});

it("leaves a damaged list as it is when there is no room for its copy", async () => {
  const damaged = '["husary","alafasy","mins';
  stored.set(key, damaged);
  vi.stubGlobal("localStorage", {
    getItem: (name: string) => stored.get(name) ?? null,
    setItem: () => {
      throw new DOMException("full", "QuotaExceededError");
    },
  });
  const { currentFavorites, toggleStar } = await import("./favorites");
  toggleStar("reciters", "minshawi");
  expect(stored.get(key)).toBe(damaged);
  expect(currentFavorites().reciters).toEqual(["minshawi"]);
});

it("starts empty from what cannot be read", async () => {
  const { readFavorites } = await import("./favorites");
  expect(["{", "null", '{"a":1}', null].map(readFavorites)).toEqual([[], [], [], []]);
  expect(readFavorites('["husary",3,"husary","bad id"]')).toEqual(["husary"]);
});
