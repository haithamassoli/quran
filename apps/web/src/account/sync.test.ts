import { afterEach, beforeEach, expect, it, vi } from "vitest";
import type { Annotation, SyncStep } from "@/reader/annotations/store";
import { stateKey } from "@/reader/aside";
import type { HifzRecord } from "@/reader/hifz/model";
import { hifzKey } from "@/reader/hifz/present";
import { hifzRecord, sendHifz } from "@/reader/hifz/store";
import { favoriteKeys, readFavorites } from "@/reader/listening/favorites";
import { type Saved, type Slot, savedKey, slotsKey } from "@/reader/navigation/library";
import { pageKey, pageTimeKey } from "@/reader/place";
import type { WirdRecord } from "@/reader/wird/model";
import { sendWird, wirdBook } from "@/reader/wird/store";
import { fakeServer } from "./fake-server";
import { accountKey } from "./present";
import { AccountError } from "./session";
import { Overtaken, passagesSpace, spaces } from "./spaces";
import { exchange, type Send } from "./sync";

// Two browsers of one reader over one server. The merges themselves are tested in shared/core; here it is that no store
// loses anything on the way.

class Quota extends Error {}

/** A browser of its own: its localStorage, and its annotations as the transaction of their database gives them. */
function browser(user = "reader") {
  const local = new Map<string, string>();
  let annotations: Annotation[] = [];
  let state: string | undefined;
  const device = {
    local,
    /** The most characters of one value; a longer one is refused, as a full localStorage does. */
    room: Number.POSITIVE_INFINITY,
    /** The code of the reader now runs in this browser. */
    use() {
      vi.stubGlobal("localStorage", {
        getItem: (key: string) => local.get(key) ?? null,
        setItem(key: string, value: string) {
          if (value.length > device.room) throw new Quota();
          local.set(key, value);
        },
        removeItem: (key: string) => local.delete(key),
      });
    },
    async sync(send: Send) {
      device.use();
      const [library, , record] = spaces;
      if (!library || !record) throw new Error("No spaces");
      await exchange([library, passagesSpace(transact, () => {}), record], user, send);
    },
    slots: (change?: (rows: Slot[]) => Slot[]) => rows(slotsKey, change),
    saved: (change?: (rows: Saved[]) => Saved[]) => rows(savedKey, change),
    annotations: (change: (rows: Annotation[]) => Annotation[] = (rows) => rows) => {
      annotations = change(annotations);
      return annotations;
    },
    hifz: () => {
      device.use();
      return hifzRecord().units.map(({ id }: HifzRecord["units"][number]) => id);
    },
    pagesRead: () => {
      device.use();
      const { days } = JSON.parse(wirdBook().record()) as WirdRecord;
      return days.reduce((sum, { handPages }) => sum + (handPages ?? 0), 0);
    },
  };
  function rows<T>(key: string, change?: (rows: T[]) => T[]): T[] {
    const now: T[] = JSON.parse(local.get(key) ?? "[]");
    if (change) local.set(key, JSON.stringify(change(now)));
    return change ? JSON.parse(local.get(key) ?? "[]") : now;
  }
  // As IndexedDB does it: copies, in the order of their ids.
  async function transact(step: SyncStep) {
    const next = step(structuredClone(annotations), state);
    if (!next) return;
    const gone = new Set([...(next.remove ?? []), ...(next.put ?? []).map(({ id }) => id)]);
    annotations = [...annotations.filter(({ id }) => !gone.has(id)), ...(next.put ?? [])];
    annotations.sort((a, b) => (a.id < b.id ? -1 : 1));
    state = next.state;
  }
  device.use();
  signIn(local, user);
  return device;
}
const signIn = (local: Map<string, string>, id: string) =>
  local.set(accountKey, JSON.stringify({ token: "session", user: { id, name: "", email: "" } }));

const star = (key: number, at = 1): Saved => ({ key, page: 1, at });
const note = (key: number, text: string, at = 1): Saved => ({ key, page: 1, at, note: text });
const highlight: Annotation = {
  id: "0a5cf4a1-8e2b-4a53-9b6c-0d3f1c2b7a90",
  key: 2255,
  page: 42,
  book: 1,
  segment: 0,
  count: 1,
  quote: "نص",
  quoteKey: "نص",
  beforeKey: "",
  afterKey: "",
  color: "benefit",
  note: "فائدة",
  createdAt: 1,
  updatedAt: 1,
};
const know = (unit: number) =>
  sendHifz({ type: "know", known: [{ unit, strength: "strong" as const }] });
const read = (pages: number) => sendWird({ type: "add", day: 20_000, pages });

beforeEach(() => {
  vi.stubGlobal("window", new EventTarget());
  vi.stubGlobal("navigator", {});
});
afterEach(() => vi.unstubAllGlobals());

it("gives a second browser what the first one has, and takes away what either deletes", async () => {
  const account = fakeServer();
  const [first, second] = [browser(), browser()];
  first.use();
  know(3);
  read(4);
  first.local.set(pageKey, "50").set(pageTimeKey, "1000");
  first.saved(() => [note(2255, "تدبّر", 2), star(1001)]);
  first.annotations(() => [highlight]);
  await first.sync(account.answer);
  first.slots(([red, ...rest]) => [{ ...(red as Slot), placed: star(18010, 5) }, ...rest]);
  await first.sync(account.answer);

  await second.sync(account.answer);
  expect(second.saved()).toEqual(first.saved());
  expect(second.slots().map(({ color, placed }) => [color, placed?.key])).toEqual([
    ["red", 18010],
    ["yellow", undefined],
    ["green", undefined],
    ["blue", undefined],
  ]);
  expect(second.annotations()).toEqual([highlight]);
  expect(second.hifz()).toEqual([3]);
  expect(second.pagesRead()).toBe(4);
  expect([second.local.get(pageKey), second.local.get(pageTimeKey)]).toEqual(["50", "1000"]);

  second.saved((rows) => rows.filter(({ note }) => note === undefined));
  second.annotations(() => []);
  await second.sync(account.answer);
  await first.sync(account.answer);
  expect(first.saved()).toEqual([star(1001)]);
  expect(first.annotations()).toEqual([]);
});

it("counts nothing twice when the answer to a push is lost", async () => {
  const account = fakeServer();
  const [first, second] = [browser(), browser()];
  await first.sync(account.answer);
  await second.sync(account.answer);
  first.use();
  read(4);
  first.saved(() => [star(1001)]);
  await expect(
    first.sync(async (parts) => {
      await account.answer(parts);
      throw new Error("offline");
    }),
  ).rejects.toThrow("offline");
  const lost = account.pushes.slice(-2);
  // Read on before the connection is back.
  first.use();
  read(1);
  await first.sync(account.answer);
  expect(account.pushes.filter((id) => lost.includes(id))).toHaveLength(4);
  await second.sync(account.answer);
  expect([first.pagesRead(), second.pagesRead()]).toEqual([5, 5]);
  expect(second.saved()).toEqual([star(1001)]);
});

it("keeps both texts of a note written in two browsers, and the sum of what each read", async () => {
  const account = fakeServer();
  const [first, second] = [browser(), browser()];
  first.saved(() => [note(2255, "الأصل")]);
  await first.sync(account.answer);
  await second.sync(account.answer);
  first.saved(() => [note(2255, "من الأول", 10)]);
  second.saved(() => [note(2255, "من الثاني", 20)]);
  first.use();
  read(2);
  second.use();
  read(3);
  await first.sync(account.answer);
  await second.sync(account.answer);
  await first.sync(account.answer);
  const [joined] = first.saved();
  expect(joined?.note).toContain("من الأول");
  expect(joined?.note).toContain("من الثاني");
  expect(second.saved()).toEqual([joined]);
  expect([first.pagesRead(), second.pagesRead()]).toEqual([5, 5]);
});

it("goes on with a first sync that broke off from the last answer it got", async () => {
  const account = fakeServer();
  const first = browser();
  first.saved(() => [star(1001), star(1002)]);
  await first.sync(account.answer);

  const second = browser();
  const inParts = async (parts: string[]) =>
    (await account.answer(parts)).map((text) => {
      const answer = JSON.parse(text);
      const rows = answer.rows.slice(0, -1);
      if (!rows.length) return text;
      return JSON.stringify({ ...answer, rows, cursor: rows.at(-1).rev, more: true });
    });
  let asked = 0;
  const cut = second.sync(async (parts) => {
    if (asked++) throw new AccountError("offline");
    return inParts(parts);
  });
  await expect(cut).rejects.toThrow(AccountError);
  const got = second.local.get(savedKey);
  let from: number | undefined;
  await second.sync(async (parts) => {
    from ??= JSON.parse(parts[0] ?? "").cursor;
    return inParts(parts);
  });
  expect(JSON.parse(got ?? "[]")).toHaveLength(1);
  expect(from).toBeGreaterThan(0);
  expect(second.saved().map(({ key }) => key)).toEqual(expect.arrayContaining([1001, 1002]));
});

it("sends what was written while the server was answering, by this tab or another", async () => {
  const account = fakeServer();
  const device = browser();
  let asked = 0;
  await device.sync(async (parts) => {
    if (asked++ === 0) {
      device.saved(() => [star(1001)]);
      read(2);
      device.annotations(() => [highlight]);
    }
    return account.answer(parts);
  });
  expect(asked).toBeGreaterThan(1);
  expect(device.saved()).toEqual([star(1001)]);
  expect(device.pagesRead()).toBe(2);
  expect(account.live("library")).toContain("star/1:1");
  expect(account.live("passages")).toHaveLength(1);

  // Another tab ran to its end between the request of this one and its answer.
  const other = browser();
  other.saved(() => [star(2255)]);
  let interrupted = false;
  await other.sync(async (parts) => {
    const answers = await account.answer(parts);
    if (!interrupted) {
      interrupted = true;
      await other.sync(account.answer);
    }
    return answers;
  });
  expect(other.saved().map(({ key }) => key)).toEqual(expect.arrayContaining([1001, 2255]));
  expect(other.pagesRead()).toBe(2);
});

it("sets a record it cannot read aside and gets it back from the account, which keeps it", async () => {
  const account = fakeServer();
  const device = browser();
  know(3);
  device.saved(() => [star(1001), note(2255, "تدبّر")]);
  await device.sync(account.answer);
  device.local.set(hifzKey, '{"units": broken');
  device.local.set(savedKey, JSON.stringify([star(1001), { key: "?" }]));
  await device.sync(account.answer);
  expect(device.hifz()).toEqual([3]);
  expect(device.saved()).toEqual(expect.arrayContaining([star(1001), note(2255, "تدبّر")]));
  expect(device.local.get(`${hifzKey}.unreadable`)).toBe('{"units": broken');
  expect(device.local.get(`${savedKey}.unreadable`)).toContain("?");
  const fresh = browser();
  await fresh.sync(account.answer);
  expect(fresh.hifz()).toEqual([3]);
  expect(fresh.saved()).toHaveLength(2);
});

it("deletes nothing from the account when a record it could not read is written over", async () => {
  const account = fakeServer();
  const [device, other] = [browser(), browser()];
  device.use();
  know(3);
  await device.sync(account.answer);
  await other.sync(account.answer);
  // Signed out, or the sync did not come to it yet: the first change keeps the text and begins a new record.
  device.local.set(hifzKey, '{"units": broken');
  device.use();
  know(5);
  await device.sync(account.answer);
  await other.sync(account.answer);
  expect(device.hifz()).toEqual([3, 5]);
  expect(other.hifz()).toEqual([3, 5]);
});

it("goes on with the other spaces when the account has no more room for one", async () => {
  const account = fakeServer();
  const [device, other] = [browser(), browser()];
  other.saved(() => [star(1001)]);
  await other.sync(account.answer);
  device.use();
  know(3);
  device.saved(() => [star(2255)]);
  account.full.add("library");
  await expect(device.sync(account.answer)).rejects.toMatchObject({ trouble: "full" });
  expect(account.live("record")).toContain("hifz/unit/3");
  expect(device.saved()).toHaveLength(2);
  account.full.clear();
  await device.sync(account.answer);
  expect(account.live("library")).toContain("star/2:255");
});

it("meets the account anew when its data was deleted meanwhile", async () => {
  const account = fakeServer();
  const [device, other] = [browser(), browser()];
  device.use();
  read(4);
  device.saved(() => [star(1001)]);
  await device.sync(account.answer);
  await other.sync(account.answer);
  account.wipe();
  await other.sync(account.answer);
  await device.sync(account.answer);
  expect([device.pagesRead(), other.pagesRead()]).toEqual([4, 4]);
  expect(device.saved()).toEqual([star(1001)]);
  expect(account.live("library")).toContain("star/1:1");
});

it("writes neither the data nor its state when the browser has no room, and all of it once it has", async () => {
  const account = fakeServer();
  const [first, second] = [browser(), browser()];
  await second.sync(account.answer);
  first.saved(() => [note(2255, "تدبّر".repeat(2000))]);
  await first.sync(account.answer);
  second.saved(() => [star(1001)]);
  const before = second.local.get(stateKey("library"));
  second.room = 5000;
  await expect(second.sync(account.answer)).rejects.toThrow(Quota);
  expect(second.saved()).toEqual([star(1001)]);
  // The state that went with the push is the one it had, with the push in it: nothing of the answer is in either.
  expect(JSON.parse(second.local.get(stateKey("library")) ?? "").account).toBe("reader");
  expect(second.local.get(stateKey("library"))).not.toBe(before);
  second.room = Number.POSITIVE_INFINITY;
  await second.sync(account.answer);
  expect(second.saved()).toHaveLength(2);
  expect(account.live("library")).toEqual(expect.arrayContaining(["star/1:1"]));
});

it("puts nothing of one account into another that signed in while the server was answering", async () => {
  const [account, others] = [fakeServer(), fakeServer()];
  const device = browser();
  device.saved(() => [star(1001)]);
  await expect(
    device.sync(async (parts) => {
      const answers = await account.answer(parts);
      signIn(device.local, "another");
      return answers;
    }),
  ).rejects.toThrow(Overtaken);
  await expect(device.sync(others.answer)).rejects.toThrow(Overtaken);
  expect(others.pushes).toEqual([]);
});

it("leaves what it cannot show in the account", async () => {
  const account = fakeServer();
  const [phone, device] = [browser(), browser()];
  phone.annotations(() => [highlight]);
  await phone.sync(account.answer);
  // A book only a newer app knows.
  const strange: typeof account.answer = async (parts) =>
    (await account.answer(parts)).map((text) =>
      text.replaceAll(/\\"source\\":\\"[^"]*\\"/g, '\\"source\\":\\"new-book\\"'),
    );
  await device.sync(strange);
  expect(device.annotations()).toEqual([]);
  await device.sync(strange);
  expect(account.live("passages")).toHaveLength(1);
});

it("keeps the stars of the voices given in two browsers, and brings back those it cannot read", async () => {
  const account = fakeServer();
  const [first, second] = [browser(), browser()];
  const { reciters, excerpts } = favoriteKeys;
  const stars = ({ local }: typeof first) =>
    [reciters, excerpts].map((key) => readFavorites(local.get(key) ?? null).toSorted());
  first.local.set(reciters, '["husary","of-a-newer-version"]').set(excerpts, '["tvquran-707"]');
  second.local.set(reciters, '["alafasy"]');
  await first.sync(account.answer);
  await second.sync(account.answer);
  await first.sync(account.answer);
  const all = [["alafasy", "husary", "of-a-newer-version"], ["tvquran-707"]];
  expect([stars(first), stars(second)]).toEqual([all, all]);

  second.local.set(reciters, '["alafasy","of-a-newer-version"]').set(excerpts, "[");
  await second.sync(account.answer);
  await first.sync(account.answer);
  expect(stars(second)).toEqual(all);
  expect(stars(first)).toEqual(all);

  second.local.set(reciters, '["alafasy"]');
  await second.sync(account.answer);
  await first.sync(account.answer);
  expect(stars(first)).toEqual([["alafasy"], ["tvquran-707"]]);
});

it("asks nothing when nothing waits", async () => {
  const account = fakeServer();
  const device = browser();
  await device.sync(account.answer);
  const send = vi.fn(account.answer);
  device.use();
  const local = spaces.filter(({ name }) => name !== "passages");
  expect(await exchange(local, "reader", send, true)).toBe(false);
  expect(send).not.toHaveBeenCalled();
  device.saved(() => [star(1001)]);
  expect(await exchange(local, "reader", send, true)).toBe(true);
  expect(send).toHaveBeenCalled();
});
