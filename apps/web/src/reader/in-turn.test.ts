import { beforeEach, expect, it, vi } from "vitest";
import type { ReaderPage } from "./types";

const { asked, fontless, fonts, hostless, settle } = vi.hoisted(() => ({
  asked: [] as string[],
  fonts: new Map<number, () => Promise<unknown>>(),
  hostless: new Set<number>(),
  fontless: new Set<number>(),
  settle: new Map<number, { come: () => void; fail: () => void }>(),
}));
vi.mock("./qcf", () => ({
  cachedPlainPage: () => ({}),
  loadPlainPage: (page: number, priority: string) => {
    asked.push(`${page} ${priority}`);
    return hostless.has(page) ? new Promise(() => {}) : Promise.resolve({});
  },
  plainFontKept: () => Promise.resolve(true),
}));
vi.mock("./data", () => ({
  readData: (path: string) => Promise.resolve({ page: Number(path.split("/")[1]), lines: [] }),
  takeEarly: () => undefined,
}));
vi.mock("./prepare", async (original) => ({
  ...(await original<typeof import("./prepare")>()),
  preparedLines: (page: ReaderPage) => (fontless.has(page.page) ? undefined : []),
  preparePage: (page: ReaderPage, { font }: { font: () => Promise<unknown> }) =>
    new Promise((come, fail) => {
      fonts.set(page.page, font);
      settle.set(page.page, { come: () => come(page), fail: () => fail(new Error("No page")) });
    }),
}));

/** Lets everything that waits for nothing else run. */
const idle = () => new Promise((resolve) => setTimeout(resolve));
const finish = async (page: number, how: "come" | "fail" = "come") => {
  await idle();
  settle.get(page)?.[how]();
  await idle();
};

let pages: typeof import("./pages");
beforeEach(async () => {
  asked.length = 0;
  fontless.clear();
  settle.clear();
  fonts.clear();
  hostless.clear();
  vi.resetModules();
  pages = await import("./pages");
});

it("asks for a group of pages once the one before it is here or has failed", async () => {
  const reached: number[] = [];
  void pages.loadInTurn(
    [[10, 11], [12], [9], [14]],
    (group) => reached.push(group),
    new AbortController().signal,
  );
  await finish(10);
  expect(asked).toEqual(["10 auto", "11 auto"]);
  await finish(11);
  expect(asked.slice(2)).toEqual(["12 auto"]);
  await finish(12, "fail");
  expect(asked.slice(3)).toEqual(["9 auto"]);
  await finish(9);
  expect(asked.slice(4)).toEqual(["14 low"]);
  expect(reached).toEqual([0, 1, 2, 3]);
});

it("asks for nothing more once the reader has left", async () => {
  const left = new AbortController();
  void pages.loadInTurn([[10], [11]], () => {}, left.signal);
  await idle();
  left.abort();
  await finish(10);
  expect(asked).toEqual(["10 auto"]);
  expect(pages.pagesComing()).toBe(false);
});

it("has a reader who waits for a page turn to it before the next group is asked for", async () => {
  const left = new AbortController();
  void pages.loadInTurn([[10], [11], [9]], () => {}, left.signal);
  await finish(10);
  void pages.loadAwaited(11);
  await finish(11);
  // Drawn some time after the page is here.
  left.abort();
  await idle();
  expect(asked).toEqual(["10 auto", "11 auto"]);
});

it("goes on to the next group when the turn that waited is not drawn after all", async () => {
  vi.useFakeTimers({ toFake: ["setTimeout"] });
  try {
    void pages.loadInTurn([[10], [11], [9]], () => {}, new AbortController().signal);
    void pages.loadAwaited(11);
    for (const page of [10, 11]) {
      await vi.advanceTimersByTimeAsync(0);
      settle.get(page)?.come();
    }
    await vi.advanceTimersByTimeAsync(400);
    expect(asked).toHaveLength(2);
    await vi.advanceTimersByTimeAsync(200);
    expect(asked[2]).toBe("9 auto");
  } finally {
    vi.useRealTimers();
  }
});

it("does not hold back the one page that a turn asks for, whatever else is on its way", async () => {
  for (const page of [10, 9]) {
    void pages.loadPage(page);
    await finish(page);
  }
  void pages.loadPage(11);
  void pages.loadInTurn([[10], [11], [9], [12]], () => {}, new AbortController().signal);
  await idle();
  expect(asked).toEqual(["10 auto", "9 auto", "11 auto", "12 low"]);
});

it("does not pause for a page that the reader has turned to already", async () => {
  void pages.loadAwaited(11);
  await finish(11);
  const signal = new AbortController().signal;
  void pages.loadInTurn([[11], [12], [10], [13]], () => {}, signal);
  for (const page of [12, 10, 13]) await finish(page);
  // They scroll on, with page 11 behind them, past a page that is not there yet.
  vi.useFakeTimers({ toFake: ["setTimeout"] });
  try {
    void pages.loadInTurn([[12], [14], [11], [15]], () => {}, signal);
    await vi.advanceTimersByTimeAsync(0);
    settle.get(14)?.come();
    await vi.advanceTimersByTimeAsync(0);
    expect(asked.at(-1)).toBe("15 low");
  } finally {
    vi.useRealTimers();
  }
});

it("counts the pages that wait for their turn as coming, for what is loaded after the pages", async () => {
  void pages.loadInTurn([[10], [11]], () => {}, new AbortController().signal);
  let settled = false;
  await idle();
  void pages.pagesSettled().then(() => {
    settled = true;
  });
  await finish(10);
  expect([settled, pages.pagesComing()]).toEqual([false, true]);
  await finish(11);
  expect([settled, pages.pagesComing()]).toEqual([true, false]);
});

it("no longer waits for one page after another where a font did not come", async () => {
  fontless.add(10);
  void pages.loadInTurn([[10], [11], [9], [12]], () => {}, new AbortController().signal);
  await finish(10);
  // The two beside it in the order of the pages, as if they had never waited.
  expect(asked).toEqual(["10 auto", "9 auto", "11 auto", "12 low"]);
  for (const page of [11, 9]) await finish(page);
  expect(pages.pagesComing()).toBe(true);
  await finish(12);
  expect(pages.pagesComing()).toBe(false);
});

it("forgets a page that never comes once the reader has left and newer pages took its place", async () => {
  const left = new AbortController();
  void pages.loadInTurn([[10], [11]], () => {}, left.signal);
  await idle();
  left.abort();
  // As many as the reader keeps.
  for (let page = 20; page < 32; page++) {
    void pages.loadPage(page);
    await finish(page);
  }
  expect(pages.pagesComing()).toBe(false);
});

it("draws a page without a font that does not come, but gives up one that the reader has left behind", async () => {
  for (const page of [20, 30, 50]) hostless.add(page);
  // The first page that is prepared, which the reader opens on, waits for its font in another way.
  void pages.loadPage(1);
  await finish(1);
  const leaves = new AbortController();
  void pages.loadInTurn([[20], [21]], () => {}, leaves.signal);
  await idle();
  leaves.abort();
  void pages.loadInTurn([[30], [31]], () => {}, new AbortController().signal);
  // For a list, say, that shows it far from the page read.
  void pages.loadPage(50);
  await idle();
  vi.useFakeTimers({ toFake: ["setTimeout"] });
  try {
    const { LeftBehind } = await import("./prepare");
    const without: number[] = [];
    const left: number[] = [];
    for (const page of [20, 30, 50])
      fonts
        .get(page)?.()
        .catch((error) => (error instanceof LeftBehind ? left : without).push(page));
    await vi.advanceTimersByTimeAsync(3000);
    expect(without).toEqual([30, 50]);
    expect(left).toEqual([20]);
    settle.get(20)?.fail();
    // Nothing waits for it any more, as what is read ahead would.
    for (const page of [30, 50]) settle.get(page)?.come();
    await vi.advanceTimersByTimeAsync(0);
    settle.get(31)?.come();
    await vi.advanceTimersByTimeAsync(0);
    expect(pages.pagesComing()).toBe(false);
    // They come back to it.
    void pages.loadInTurn([[20]], () => {}, new AbortController().signal);
    await vi.advanceTimersByTimeAsync(0);
    expect(asked.filter((page) => page === "20 auto")).toHaveLength(2);
  } finally {
    vi.useRealTimers();
  }
});
