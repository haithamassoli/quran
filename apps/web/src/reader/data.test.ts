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

it("asks for the texts of all ayahs again after it failed", async () => {
  vi.stubGlobal("fetch", async () => new Response(null, { status: 503 }));
  await expect(readData("texts/ayahs")).rejects.toThrow("503");
  vi.stubGlobal("fetch", async () => Response.json(rows));
  expect(await readData("texts/ayahs")).toEqual(rows);
});
