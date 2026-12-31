import { afterEach, beforeEach, expect, it, vi } from "vitest";
import { readAhead, turnPaths } from "./ahead";
import { loadBook } from "./books";
import { loadText } from "./page-text";

const reader = vi.hoisted(() => ({ saves: false, drawing: false, tapped: Promise.resolve() }));
vi.mock("../preload", () => ({ savesData: () => reader.saves }));
vi.mock("../opening", () => ({ askedFirst: () => reader.tapped }));
vi.mock("../pages", () => ({
  whenOpened: async () => {},
  pagesComing: () => reader.drawing,
  loadedPage: () => undefined,
}));

const asked: string[] = [];
let answer: () => Promise<Response>;
const rest = () => vi.advanceTimersByTimeAsync(5000);
beforeEach(() => {
  asked.length = 0;
  answer = async () => Response.json({});
  Object.assign(reader, { saves: false, drawing: false, tapped: Promise.resolve() });
  vi.useFakeTimers();
  vi.stubGlobal("fetch", (url: string) => {
    asked.push(url);
    return answer();
  });
});
afterEach(() => {
  vi.useRealTimers();
  vi.unstubAllGlobals();
});
const staying = new AbortController().signal;

it("asks for just what the turn will ask for, and leaves a downloaded book to this device", async () => {
  readAhead(turnPaths(51, [6, 20001, 1, -1]), staying);
  await rest();
  const ahead = asked.splice(0);
  await loadText(51);
  for (const book of [6, 1, -1]) await loadBook(book, { page: 51, ayahs: [] });
  expect(ahead).toEqual(asked);
  expect(turnPaths(605, [1])).toEqual([]);
});

it("asks for nothing on a page the reader only passes", async () => {
  const left = new AbortController();
  readAhead(turnPaths(52, [1]), left.signal);
  await vi.advanceTimersByTimeAsync(200);
  left.abort();
  await rest();
  expect(asked).toEqual([]);
});

it("keeps out of the way of a turn that is on its way", async () => {
  let come = (_: Response) => {};
  answer = () =>
    new Promise((resolve) => {
      come = resolve;
    });
  const turn = loadText(60);
  readAhead(turnPaths(53, [1]), staying);
  await rest();
  expect(asked).toEqual(["/api/mushaf/page/60"]);
  reader.drawing = true;
  come(Response.json({}));
  await turn;
  await rest();
  expect(asked).toHaveLength(1);
  reader.drawing = false;
  await rest();
  expect(asked).toHaveLength(3);
});

it("lets what the reader taps while they rest come first", async () => {
  let come = () => {};
  readAhead(turnPaths(56, [1]), staying);
  await vi.advanceTimersByTimeAsync(200);
  reader.tapped = new Promise((resolve) => {
    come = resolve;
  });
  await rest();
  expect(asked).toEqual([]);
  come();
  await rest();
  expect(asked).toHaveLength(2);
});

it("says nothing of a failure, after which the turn asks again", async () => {
  answer = async () => Response.error();
  readAhead(turnPaths(54, [1]), staying);
  await rest();
  answer = async () => Response.json({ page: 54 });
  expect(await loadText(54)).toEqual({ page: 54 });
});

it("asks for nothing where the reader saves data", async () => {
  reader.saves = true;
  readAhead(turnPaths(55, [1]), staying);
  await rest();
  expect(asked).toEqual([]);
});
