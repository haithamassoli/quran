import { expect, it, vi } from "vitest";
import { fakeBrowser } from "./fake-browser";

const key = "aywabayan.test";
const aside = `${key}.unreadable`;
const broken = '{"units": broken';

const stored = fakeBrowser();

/** The store of a tab of its own, over a record that is the list of its commands, and what it had to read. */
async function tab() {
  vi.resetModules();
  const { recordStore } = await import("./record");
  const read = vi.fn((text: string) => (text.startsWith("[") ? book(JSON.parse(text)) : null));
  const store = recordStore(key, read, () => book([]));
  return { ...store, read, add: (n: number) => store.send({ n }), has: () => store.latest().list };
}
interface List {
  list: number[];
  after(command: string): List;
  stored(): string;
}
const book = (list: number[]): List => ({
  list,
  after: (command) => book([...list, JSON.parse(command).n]),
  stored: () => JSON.stringify(list),
});

it("reads a record once, however often it is then written", async () => {
  stored.set(key, "[1]");
  const { add, has, read } = await tab();
  for (const n of [2, 3, 4]) add(n);
  expect(has()).toEqual([1, 2, 3, 4]);
  expect(read).toHaveBeenCalledTimes(1);
});

it("reads what another tab or the account wrote since, and adds to it", async () => {
  const { add, has, read } = await tab();
  add(1);
  stored.set(key, "[1,7]");
  add(2);
  expect(has()).toEqual([1, 7, 2]);
  expect(read).toHaveBeenCalledTimes(1);
  expect(stored.has(aside)).toBe(false);
});

it("copies aside what became unreadable after it was read and written here", async () => {
  const { add, has } = await tab();
  add(1);
  add(2);
  stored.set(key, broken);
  add(3);
  expect(stored.get(aside)).toBe(broken);
  expect(has()).toEqual([3]);
});

it("copies aside what became unreadable while a change was being made", async () => {
  const { add } = await tab();
  add(1);
  // Another tab writes between the reading of the record and the writing of it.
  const { getItem } = localStorage;
  let reads = 0;
  localStorage.getItem = (k: string) => {
    if (k === key && ++reads === 2) stored.set(key, broken);
    return getItem(k);
  };
  add(2);
  expect(stored.get(aside)).toBe(broken);
});

it("copies an unreadable record aside before an import, seen by this tab or not", async () => {
  const { add, has, keepUnreadable } = await tab();
  add(1);
  keepUnreadable();
  expect(stored.has(aside)).toBe(false);
  stored.set(key, broken);
  expect(has()).toEqual([]);
  keepUnreadable();
  expect(stored.get(aside)).toBe(broken);
});

it("still copies an unreadable record aside once there is room, when a change could not be stored over it", async () => {
  stored.set(key, broken);
  const { add, has } = await tab();
  const setItem = vi.spyOn(localStorage, "setItem").mockImplementation(() => {
    throw new Error("QuotaExceededError");
  });
  expect(add(1)).toBe(false);
  setItem.mockRestore();
  expect(add(2)).toBe(true);
  expect(stored.get(aside)).toBe(broken);
  expect(has()).toEqual([1, 2]);
});

it("begins again after an erase, and copies nothing of before aside", async () => {
  const { add, has } = await tab();
  add(1);
  stored.delete(key);
  expect(has()).toEqual([]);
  add(2);
  expect(stored.get(key)).toBe("[2]");
  expect(stored.has(aside)).toBe(false);
});
