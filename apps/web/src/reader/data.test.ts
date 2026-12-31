import { afterEach, beforeEach, expect, it, vi } from "vitest";

const rows = [{ key: 1001, text: "نص" }];
let readData: typeof import("./data").readData;
beforeEach(async () => {
  // What was read is kept by the module: each test starts without it, and without an installed mushaf.
  vi.resetModules();
  vi.stubGlobal("window", {});
  ({ readData } = await import("./data"));
});
afterEach(() => vi.unstubAllGlobals());

it("asks for the texts of all ayahs once, even when who asked first does not wait for them", async () => {
  const fetch = vi.fn(async (_url: string, { signal }: RequestInit) => {
    await Promise.resolve();
    signal?.throwIfAborted();
    return Response.json(rows);
  });
  vi.stubGlobal("fetch", fetch);
  const left = new AbortController();
  const answers = [readData("texts/ayahs", left.signal), readData("texts/ayahs")];
  left.abort();
  expect(await Promise.all(answers)).toEqual([rows, rows]);
  expect(await readData("texts/ayahs")).toBe(await answers[1]);
  expect(fetch).toHaveBeenCalledTimes(1);
});

it("takes the texts of the quarters from the installed mushaf, without the network", async () => {
  const caches = {
    match: async (url: string, { cacheName }: MultiCacheQueryOptions) =>
      url === "/api/mushaf/texts/quarters" && cacheName === "aywabayan-reader-v1"
        ? Response.json(["بداية"])
        : undefined,
  };
  vi.stubGlobal("window", { caches });
  vi.stubGlobal("caches", caches);
  vi.stubGlobal("fetch", async () => {
    throw new TypeError("Failed to fetch");
  });
  expect(await readData("texts/quarters")).toEqual(["بداية"]);
});

it("asks for the texts of all ayahs again after it failed", async () => {
  vi.stubGlobal("fetch", async () => new Response(null, { status: 503 }));
  await expect(readData("texts/ayahs")).rejects.toThrow("503");
  vi.stubGlobal("fetch", async () => Response.json(rows));
  expect(await readData("texts/ayahs")).toEqual(rows);
});

it("asks for the similar passages of a page once, and again after it failed", async () => {
  const fetch = vi.fn(async () => new Response(null, { status: 404 }));
  vi.stubGlobal("fetch", fetch);
  await expect(readData("similar/50")).rejects.toThrow("404");
  fetch.mockImplementation(async () => Response.json({ table: "" }));
  await Promise.all([readData("similar/50"), readData("similar/50")]);
  await readData("similar/50");
  expect(fetch).toHaveBeenCalledTimes(2);
});
