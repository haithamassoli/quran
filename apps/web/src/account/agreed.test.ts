import { afterEach, beforeEach, describe, expect, it, vi } from "vitest";
import type { Annotation, SyncStep } from "@/reader/annotations/store";
import { agreedKey, stateKey } from "@/reader/aside";
import { hifzKey } from "@/reader/hifz/present";
import { favoriteKeys } from "@/reader/listening/favorites";
import { savedKey, slotsKey } from "@/reader/navigation/library";
import { pageKey, pageTimeKey } from "@/reader/place";
import { practiceKey } from "@/reader/practice/present";
import { wirdKey } from "@/reader/wird/present";
import { saysNothing } from "./agreed";
import { fakeServer } from "./fake-server";
import { accountKey } from "./present";
import type { Send } from "./sync";

// A space that has not changed since it and the account last agreed is not read again (agreed.ts). What would hurt a
// reader is the opposite: a change taken for none, which then never leaves this browser.

/** The spaces that were read in full, each time one was. */
const work = vi.hoisted(() => [] as string[]);
vi.mock("@/lib/quran", async (original) => {
  const core = await original<typeof import("@/lib/quran")>();
  const counted =
    <A extends unknown[], R>(name: string, held: (...args: A) => R) =>
    (...args: A) => {
      work.push(name);
      return held(...args);
    };
  return {
    ...core,
    heldLibrary: counted("library", core.heldLibrary),
    heldPassages: counted("passages", core.heldPassages),
    heldRecord: counted("record", core.heldRecord),
  };
});

const signedIn = (id: string) =>
  JSON.stringify({ token: "session", user: { id, name: "", email: "" } });
const star = (key: number) => ({ key, page: 1, at: 1 });
const passage = (id: string, note = "فائدة"): Annotation => ({
  id,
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
  note,
  createdAt: 1,
  updatedAt: 1,
});

let local: Map<string, string>;
/** The keys asked for in localStorage. */
let asked: Set<string>;
let rows: Annotation[];
let state: string | undefined;
let account: ReturnType<typeof fakeServer>;

/** The database of the annotations: copies, in the order of their ids. */
async function transact(step: SyncStep) {
  const next = step(structuredClone(rows), state);
  if (!next) return;
  const gone = new Set([...(next.remove ?? []), ...(next.put ?? []).map(({ id }) => id)]);
  rows = [...rows.filter(({ id }) => !gone.has(id)), ...(next.put ?? [])];
  rows.sort((a, b) => (a.id < b.id ? -1 : 1));
  state = next.state;
}

/** A page of the site opened anew, or a second tab: its modules remember nothing, and the storage is the browser's. */
async function open(build = "one") {
  vi.resetModules();
  vi.stubEnv("WEB_BUILD", build);
  const [{ spaces, passagesSpace }, { exchange }] = await Promise.all([
    import("./spaces"),
    import("./sync"),
  ]);
  const own = spaces.map((space) =>
    space.name === "passages" ? passagesSpace(transact, () => {}) : space,
  );
  /** Syncs, and gives back what was read in full for it. */
  return async (send: Send = account.answer, user = "reader") => {
    work.length = 0;
    await exchange(own, user, send);
    return [...new Set(work)].sort();
  };
}
const all = ["library", "passages", "record"] as const;
const noteKeys = all.map(agreedKey);

/** A text in the place of [key]'s that no space may take for the same: a digit more, or for JSON a space. */
const other = (key: string) =>
  key === pageKey ? "51" : key === pageTimeKey ? "2000" : `${local.get(key) ?? "[]"} `;

beforeEach(() => {
  local = new Map([
    [accountKey, signedIn("reader")],
    [savedKey, JSON.stringify([star(1001), { ...star(2255), note: "تدبّر" }])],
    [pageKey, "50"],
    [pageTimeKey, "1000"],
  ]);
  asked = new Set();
  rows = [passage("a"), passage("b")];
  state = undefined;
  account = fakeServer();
  vi.stubGlobal("window", new EventTarget());
  vi.stubGlobal("navigator", {});
  vi.stubGlobal("localStorage", {
    getItem(key: string) {
      asked.add(key);
      return local.get(key) ?? null;
    },
    setItem: (key: string, value: string) => void local.set(key, value),
    removeItem: (key: string) => local.delete(key),
  });
});
afterEach(() => {
  vi.unstubAllGlobals();
  vi.unstubAllEnvs();
});

describe.each([
  ["in the same tab", async (sync: Awaited<ReturnType<typeof open>>) => sync],
  ["at the next visit", () => open()],
])("%s", (_, later) => {
  it("reads nothing again while nothing changed", async () => {
    const sync = await open();
    expect(await sync()).toEqual(all);
    const before = new Map(local);
    const again = await later(sync);
    expect(await again()).toEqual([]);
    expect(await again()).toEqual([]);
    expect(local).toEqual(before);
  });

  it("reads a space again when any store it reads has another text", async () => {
    // What a browser without a note asks for is what the spaces are made of, and the state of each.
    const sync = await open();
    asked.clear();
    await sync();
    const others = [accountKey, "aywabayan.revision", ...noteKeys];
    const stores = [...asked].filter((key) => !others.includes(key));
    expect(stores).toEqual(
      expect.arrayContaining([
        ...[slotsKey, savedKey, stateKey("library")],
        ...[hifzKey, wirdKey, practiceKey, pageKey, pageTimeKey, stateKey("record")],
        ...Object.values(favoriteKeys),
      ]),
    );
    for (const key of stores) {
      const settled = await later(sync);
      await settled();
      expect(await settled(), key).toEqual([]);
      const again = await later(settled);
      local.set(key, other(key));
      expect(await again(), key).toHaveLength(1);
    }
  });

  it("sends what another tab, an import or the reader changed since", async () => {
    const sync = await open();
    await sync();
    let again = await later(sync);
    local.set(savedKey, JSON.stringify([star(1001), star(3001)]));
    expect(await again()).toEqual(["library"]);
    expect(account.live("library")).toContain("star/3:1");
    expect(account.live("library")).not.toContain("note/2:255");

    again = await later(again);
    rows = [passage("a", "غيرها"), passage("c")];
    expect(await again()).toEqual(["passages"]);
    expect(account.live("passages")).toEqual(["passage/a", "passage/c"]);

    again = await later(again);
    local.set(pageKey, "300").set(pageTimeKey, "5000");
    expect(await again()).toEqual(["record"]);
    local.set(pageKey, "50").set(pageTimeKey, "1000");
    local.delete(stateKey("record"));
    await again();
    expect(local.get(pageKey)).toBe("300");
  });

  it("sends what was written between the request and its answer", async () => {
    const sync = await open();
    await sync();
    const again = await later(sync);
    let first = true;
    await again(async (parts) => {
      const answers = await account.answer(parts);
      if (first) {
        local.set(savedKey, JSON.stringify([star(3001)]));
        rows = [passage("c")];
      }
      first = false;
      return answers;
    });
    expect(account.live("library")).toContain("star/3:1");
    expect(account.live("passages")).toEqual(["passage/c"]);
  });

  it("takes in what another device changed, and only then rests again", async () => {
    const sync = await open();
    await sync();
    const mine = { local, rows, state };
    local = new Map([[accountKey, signedIn("reader")]]);
    [rows, state] = [[], undefined];
    const phone = await open();
    await phone();
    local.set(savedKey, JSON.stringify([star(4001)]));
    // Before those here, by its id.
    rows = [passage("0"), ...rows];
    await phone();

    ({ local, rows, state } = mine);
    const again = await later(sync);
    expect(await again()).toEqual(["library", "passages"]);
    expect(local.get(savedKey)).toContain("4001");
    expect(rows.map(({ id }) => id)).toEqual(["0", "a", "b"]);
    expect(await again()).toEqual([]);
  });

  it("sets aside what it cannot read, and gets it back from the account", async () => {
    const sync = await open();
    await sync();
    const again = await later(sync);
    local.set(savedKey, "[broken");
    // As the database gives them after a damaged row: without it, and without the state.
    [rows, state] = [rows.slice(1), undefined];
    await again();
    expect(local.get(`${savedKey}.unreadable`)).toBe("[broken");
    expect(JSON.parse(local.get(savedKey) ?? "")).toHaveLength(2);
    expect(rows).toHaveLength(2);
    expect(account.live("library")).toContain("note/2:255");
  });

  it("meets another account in full", async () => {
    const sync = await open();
    await sync();
    const again = await later(sync);
    local.set(accountKey, signedIn("another"));
    account = fakeServer();
    expect(await again(account.answer, "another")).toEqual(all);
    expect(account.live("library")).toContain("star/1:1");
  });

  it("starts over when the account's data is gone", async () => {
    const sync = await open();
    await sync();
    const again = await later(sync);
    account.wipe();
    expect(await again()).toEqual(all);
    expect(account.live("library")).toContain("star/1:1");
  });
});

it("reads in full after an update of the site, and where the build has no name", async () => {
  await (await open("one"))();
  expect(await (await open("two"))()).toEqual(all);
  expect(await (await open("two"))()).toEqual([]);
  expect(await (await open(""))()).toEqual(all);
  // Nor is a note that lacks the digest one that has the digest this build cannot make.
  const { request } = JSON.parse(local.get(agreedKey("library")) ?? "");
  local.set(agreedKey("library"), JSON.stringify({ keys: [], request }));
  expect(await (await open(""))()).toEqual(all);
});

it("reads in full when a note is not as it was written", async () => {
  const sync = await open();
  await sync();
  const key = agreedKey("library");
  const good = local.get(key) ?? "";
  const { request, ...note } = JSON.parse(good);
  const further = JSON.stringify({ ...JSON.parse(request), cursor: 1000 });
  for (const text of [
    "",
    "null",
    "{}",
    "[broken",
    JSON.stringify({ ...note, request: further }),
    JSON.stringify({ ...note, request, keys: note.keys.slice(1) }),
  ]) {
    local.set(key, text);
    expect(await (await open())(), text).toEqual(["library"]);
  }
  local.set(key, good);
  expect(await (await open())()).toEqual([]);
});

it("syncs all the same without Web Crypto, and without room for a note", async () => {
  const { subtle } = crypto;
  const randomUUID = crypto.randomUUID.bind(crypto);
  vi.stubGlobal("crypto", { randomUUID });
  expect(await (await open())()).toEqual(all);
  expect(await (await open())()).toEqual(all);
  vi.stubGlobal("crypto", { randomUUID, subtle });
  const { setItem, ...storage } = localStorage;
  vi.stubGlobal("localStorage", {
    ...storage,
    setItem(key: string, value: string) {
      if (noteKeys.includes(key)) throw new Error("Full");
      setItem(key, value);
    },
  });
  expect(await (await open())()).toEqual(all);
  expect([...local.keys()].filter((key) => noteKeys.includes(key))).toEqual([]);
});

it("leaves no note behind a reader who left while it was made", async () => {
  const sync = await open();
  const { randomUUID, subtle } = crypto;
  vi.stubGlobal("crypto", {
    randomUUID: randomUUID.bind(crypto),
    subtle: {
      async digest(name: string, data: BufferSource) {
        const digest = await subtle.digest(name, data);
        for (const key of [...local.keys()]) local.delete(key);
        return digest;
      },
    },
  });
  await expect(sync()).rejects.toThrow();
  expect([...local.keys()]).toEqual([]);
});

describe("leaving", () => {
  const kept = () => [...local.keys()].filter((key) => key.startsWith("aywabayan.sync"));

  async function actions() {
    vi.resetModules();
    vi.doMock("@/reader/annotations/store", () => ({
      annotationsKey: "aywabayan-annotations",
      forgetAnnotations: async () => {},
      syncAnnotations: transact,
    }));
    vi.doMock("@/reader/backup/undo", () => ({ undoKey: "", snapshot: async () => {} }));
    vi.stubGlobal("history", { replaceState() {} });
    vi.stubGlobal("location", { reload() {} });
    return import("./actions");
  }
  afterEach(() => {
    vi.doUnmock("@/reader/annotations/store");
    vi.doUnmock("@/reader/backup/undo");
  });

  it("takes the notes along with the data, and with the account they were of", async () => {
    for (const leave of [
      async () => (await actions()).signOut("anyway"),
      async () => (await actions()).adoptData(),
    ]) {
      local.set(accountKey, signedIn("reader"));
      await (await open())();
      expect(kept()).toEqual(expect.arrayContaining(noteKeys));
      await leave();
      expect(kept()).toEqual([]);
    }
  });
});

it("rests on no answer but one that has nothing", () => {
  const request = JSON.stringify({ space: "library", cursor: 7, epoch: "e" });
  const nothing = { space: "library", accepted: {}, rows: [], cursor: 7, more: false, epoch: "e" };
  expect(saysNothing(request, JSON.stringify(nothing))).toBe(true);
  for (const something of [
    { rows: [{ key: "star/1:1", rev: 7, value: null }] },
    { accepted: { "star/1:1": 7 } },
    { cursor: 8 },
    { epoch: "f" },
    { epoch: undefined },
    { more: true },
    { restart: true },
    { limit: "full" },
    { space: "record" },
    { rows: undefined },
    { ofANewerServer: 1 },
  ])
    expect(saysNothing(request, JSON.stringify({ ...nothing, ...something }))).toBe(false);
  const push = JSON.stringify({ ...JSON.parse(request), push: { id: "", device: "", rows: [] } });
  expect(saysNothing(push, JSON.stringify(nothing))).toBe(false);
});
