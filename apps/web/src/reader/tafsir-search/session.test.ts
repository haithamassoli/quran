import { beforeEach, expect, test, vi } from "vitest";
import { readData } from "../data";
import { prepareBooks, searchDownloaded } from "./client";
import type { TafsirAnswer, TafsirQuery } from "./query";
import { type Found, searchTafsirs } from "./session";

vi.mock("../data", () => ({ readData: vi.fn() }));
vi.mock("./client", () => ({ prepareBooks: vi.fn(), searchDownloaded: vi.fn() }));

const query = { text: "الصبر", surah: 0, widened: true };
const serverKeys = Array.from({ length: 200 }, (_, i) => 2001 + i);
const deviceKeys = Array.from({ length: 120 }, (_, i) => 3001 + i);

/** A page of [keys], whose scores fall from [best]. */
function answer(keys: number[], book: number, best: number, offset: number): TafsirAnswer {
  const snippet = { text: "ص", highlights: [0, 1], cutStart: false, cutEnd: false, segment: null };
  return {
    topics: [],
    ranking: offset ? [] : keys.flatMap((key, i) => [key, best - i / 100]),
    hits: keys.slice(offset, offset + 20).map((key) => ({ key, book, others: [], snippet })),
    expansions: [],
    suggestion: null,
  };
}

const after = <T>(ms: number, value: () => T) =>
  new Promise<T>((resolve) => setTimeout(() => resolve(value()), ms));

let found: Found | undefined;
const show = (next: Found) => {
  found = next;
};

beforeEach(() => {
  vi.useFakeTimers();
  found = undefined;
  vi.mocked(readData).mockImplementation((path) => {
    const offset = Number(new URLSearchParams(path.split("?")[1]).get("offset") ?? 0);
    return after(100, () => answer(serverKeys, 1, 10, offset));
  });
});

/** Asks for more until the list ends, and returns its keys. */
async function readAll(readMore: () => Promise<void>) {
  for (let i = 0; i < 30 && found?.more !== "none"; i++) {
    void readMore();
    await vi.advanceTimersByTimeAsync(2000);
  }
  return found?.hits.map(({ key }) => key) ?? [];
}

test("more hits asked for while the downloaded books answer late are neither lost nor doubled", async () => {
  vi.mocked(searchDownloaded).mockImplementation(({ offset }: TafsirQuery) =>
    after(offset ? 50 : 1650, () => ({
      answer: answer(deviceKeys, 77, 5, offset),
      searched: [77],
      pending: [],
    })),
  );
  const readMore = searchTafsirs(query, [77], show, new AbortController().signal);
  // The server's answer shows alone after a second and a half; the other comes while more of it is read.
  await vi.advanceTimersByTimeAsync(1600);
  expect(found?.hits).toHaveLength(20);
  void readMore();
  const keys = await readAll(readMore);
  expect(new Set(keys)).toEqual(new Set([...serverKeys, ...deviceKeys]));
  expect(keys).toHaveLength(320);
});

test("a book that becomes ready starts its list again, and the next pages keep to the books of the first", async () => {
  let ready = false;
  vi.mocked(prepareBooks).mockImplementation(() =>
    after(500, () => {
      ready = true;
    }),
  );
  vi.mocked(searchDownloaded).mockImplementation(({ offset }: TafsirQuery, books) =>
    after(10, () => ({
      answer: answer(ready && books.includes(78) ? deviceKeys : [], 78, 9.995, offset),
      searched: ready ? books : [77],
      pending: ready ? [] : [78],
    })),
  );
  const readMore = searchTafsirs(query, [77, 78], show, new AbortController().signal);
  await vi.advanceTimersByTimeAsync(300);
  expect(found?.downloaded.preparing).toBe(1);
  void readMore();
  const keys = await readAll(readMore);
  expect(keys).toHaveLength(320);
  expect(found?.downloaded).toEqual({ asked: true, preparing: 0, failed: false });
});
