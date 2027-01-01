import { readFileSync } from "node:fs";
import { runInNewContext } from "node:vm";
import { expect, it } from "vitest";

const site = "https://quran.test";

/** What the worker (public/sw.js) does with a request of a page: its own requests, and its answer if it gives one. */
async function ask(
  path: string,
  { method = "GET", cache = "default", network = async () => new Response("new") } = {},
) {
  const listeners = new Map<string, (event: object) => void>();
  const request = { method, cache, mode: "cors", url: new URL(path, site).href };
  const asked: unknown[] = [];
  let answer: Promise<Response> | undefined;
  runInNewContext(readFileSync("public/sw.js", "utf8"), {
    Response,
    URL,
    fetch: (...args: unknown[]) => {
      asked.push(...args);
      return network();
    },
    caches: { match: async () => undefined },
    self: {
      location: { origin: site },
      addEventListener: (type: string, listener: (event: object) => void) =>
        listeners.set(type, listener),
    },
  });
  listeners.get("fetch")?.({
    request,
    respondWith: (response: Promise<Response>) => {
      answer = response;
    },
  });
  return { request, asked, answer, passes: !answer };
}

// No test in Chromium sees the difference: there the browser's cache answers a request that passes the worker, too.
it("asks itself for what a reader has seen before, which Safari else takes from the network each time", async () => {
  for (const path of [
    "/api/tajweed/4",
    "/api/tajweed/words",
    "/api/mushaf/lines/50/3.png",
    "/api/mushaf/texts/surahs",
    "/api/mushaf/lookup",
    "/api/mushaf/tafsir/1/50",
    "/api/mushaf/similar/50",
    "/api/similar/table",
  ]) {
    const { request, asked, answer } = await ask(path);
    expect(await (await answer)?.text(), path).toBe("new");
    // The page's request as it is, with its credentials and its priority.
    expect(asked, path).toEqual([request]);
    expect(asked[0], path).toBe(request);
  }
});

it("stays out of the way of sound, searches, downloads and what is not the site's own", async () => {
  for (const path of [
    "/api/recitation/audio/husary/2",
    "/api/recitation/timing/husary/2",
    "/api/mushaf/search?q=x",
    "/api/mushaf/tafsir-search?q=x",
    "/api/mushaf/tafsir-search/dictionary",
    "/api/mushaf/print/50",
    "/api/tafsir/5/2",
    "/api/auth/session",
    "https://elsewhere.test/api/mushaf/lines/50/3.png",
  ])
    expect(await ask(path), path).toMatchObject({ passes: true, asked: [] });
  expect(await ask("/api/mushaf/lines/50/3.png", { method: "HEAD" })).toMatchObject({
    passes: true,
  });
  // The download of the mushaf takes some of the same files.
  for (const cache of ["no-cache", "force-cache", "no-store", "reload"])
    expect(await ask("/api/mushaf/lookup", { cache }), cache).toMatchObject({ passes: true });
});

// Passed on as it is, a request of a page that is loaded again goes past Safari's cache, and nothing in it says so.
it("asks for the site's code by its address", async () => {
  const { request, asked, answer } = await ask("/_next/static/chunks/one.js");
  expect(await (await answer)?.text()).toBe("new");
  expect(asked).toEqual([request.url]);
});

it("leaves a failure to the page", async () => {
  const network = async () => {
    throw new TypeError("Failed to fetch");
  };
  const { answer } = await ask("/api/mushaf/lines/50/3.png", { network });
  await expect(answer).rejects.toThrow("Failed to fetch");
});
