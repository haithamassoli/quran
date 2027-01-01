import { afterEach, beforeEach, describe, expect, it, vi } from "vitest";
import { linesAhead, loadLines, loadTurn } from "./lines";
import { loadPage } from "./pages";

const reader = vi.hoisted(() => ({ saves: false, tapped: Promise.resolve() }));
vi.mock("./preload", () => ({ savesData: () => reader.saves }));
vi.mock("./opening", () => ({ askedFirst: () => reader.tapped }));
vi.mock("./chrome-parts", () => ({ askAtOnce: async () => {} }));

/** What was asked for: the data of a page, a font, and the images with their priority. */
let asked: string[];
let answer: (url: string) => Promise<unknown>;
const all = (page: number, priority = "auto") => [
  `/api/mushaf/page/${page}`,
  ...[1, 2].map((line) => `/api/mushaf/lines/${page}/${line}.png ${priority}`),
];
const rest = (ms = 5000) => vi.advanceTimersByTimeAsync(ms);
const never = new Promise<never>(() => {});
const staying = new AbortController().signal;

beforeEach(() => {
  asked = [];
  answer = async () => {};
  Object.assign(reader, { saves: false, tapped: Promise.resolve() });
  vi.useFakeTimers();
  vi.stubGlobal("window", {});
  vi.stubGlobal("fetch", async (url: string) => {
    asked.push(url);
    await answer(url);
    const lines = [1, 2, 3].map((line) => ({ line, empty: Number(line === 3) }));
    return Response.json({ page: Number(url.split("/").at(-1)), lines, words: [] });
  });
  vi.stubGlobal(
    "Image",
    class {
      src = "";
      fetchPriority = "auto";
      decode() {
        asked.push(`${this.src} ${this.fetchPriority}`);
        return answer(this.src);
      }
    },
  );
});
afterEach(() => {
  vi.useRealTimers();
  vi.unstubAllGlobals();
});

it("asks for a page's data and its images, never for its font", async () => {
  expect((await loadTurn(10)).page).toBe(10);
  expect(asked).toEqual(all(10));
  await loadLines(10);
  expect(asked).toEqual(all(10));
});

it.each([
  [20, "fail", () => Promise.reject(new Error("offline"))],
  [21, "never come", () => never],
])("turns to page %i, whose images %s", async (number, _, image) => {
  answer = async (url) => (url.endsWith(".png") ? image() : undefined);
  const turn = loadTurn(number);
  await rest(2500);
  expect((await turn).page).toBe(number);
});

describe("images that stall", () => {
  let come: Record<string, () => void>;
  beforeEach(() => {
    come = {};
    answer = (url) => {
      const line = /(\d)\.png/.exec(url)?.[1];
      if (!line) return Promise.resolve();
      return new Promise<void>((resolve) => {
        come[line] = resolve;
      });
    };
  });

  it("are given up 30 s after the last one that came, and asked for anew the next time", async () => {
    let failed = false;
    const lines = loadLines(31).catch(() => {
      failed = true;
    });
    await rest(29_000);
    come["1"]?.();
    await rest(29_000);
    expect(failed).toBe(false);
    await rest(1500);
    await lines;
    expect(failed).toBe(true);
    const late = come["2"];
    let drawn = false;
    void loadLines(31);
    await rest(0);
    // At an address of their own: a browser would have the same one join the requests that hang.
    const anew = ["/api/mushaf/lines/31/1.png?1 auto", "/api/mushaf/lines/31/2.png?1 auto"];
    expect(asked).toEqual([...all(31), ...anew]);
    // The page is drawn from there, so what comes from the old one does not make it ready.
    late?.();
    await rest(0);
    void loadLines(31).then(() => {
      drawn = true;
    });
    await rest(0);
    expect(drawn).toBe(false);
    come["1"]?.();
    come["2"]?.();
    await rest(0);
    expect(drawn).toBe(true);
  });

  it("draw the page when they come after all", async () => {
    const lines = loadLines(32).catch(() => {});
    await rest(30_000);
    await lines;
    come["1"]?.();
    come["2"]?.();
    await rest(0);
    await loadLines(32);
    expect(asked).toEqual(all(32));
  });
});

it("says that a page did not come", async () => {
  answer = () => Promise.reject(new Error("offline"));
  await expect(loadTurn(30)).rejects.toThrow("offline");
});

it("does not ask for the images of a page the reader has turned past", async () => {
  const passed = new AbortController();
  passed.abort();
  await loadTurn(40, () => false);
  await expect(loadLines(41, passed.signal)).rejects.toThrow();
  expect(asked).toEqual([all(40)[0], all(41)[0]]);
});

it("has the next page here, at a low priority, once the reader rests", async () => {
  void linesAhead(50, staying);
  await rest(400);
  expect(asked).toEqual([]);
  await rest();
  expect(asked).toEqual(all(50, "low"));
  await loadTurn(50);
  expect(asked).toHaveLength(3);
});

it("asks for nothing ahead on a page the reader only passes, nor for one who saves data", async () => {
  const left = new AbortController();
  void linesAhead(60, left.signal);
  await rest(400);
  left.abort();
  await rest();
  reader.saves = true;
  void linesAhead(61, staying);
  await rest();
  expect(asked).toEqual([]);
});

it("keeps what it asks for ahead out of the way of a turn and of a tap", async () => {
  let come = () => {};
  const images = new Promise<void>((resolve) => {
    come = resolve;
  });
  answer = async (url) => (url.endsWith(".png") ? images : undefined);
  const turn = loadTurn(70);
  void linesAhead(71, staying);
  await rest(2000);
  expect(asked).toEqual(all(70));
  answer = async () => {};
  come();
  await turn;
  let tapped = () => {};
  reader.tapped = new Promise((resolve) => {
    tapped = resolve;
  });
  await rest();
  expect(asked).toEqual(all(70));
  tapped();
  await rest();
  expect(asked).toEqual([...all(70), ...all(71, "low")]);
});

it("leaves the first page seen in reading to its font, not to the images memorization has", async () => {
  await loadLines(80);
  let fonts = 0;
  answer = async (url) => {
    if (!url.endsWith(".ttf") && !url.startsWith("/api/tajweed/")) return;
    fonts++;
    await never;
  };
  let ready = false;
  void loadPage(80).then(() => {
    ready = true;
  });
  await rest(2400);
  expect(fonts).toBeGreaterThan(0);
  expect(ready).toBe(false);
  await rest(200);
  expect(ready).toBe(true);
});
