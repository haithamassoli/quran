import { afterEach, beforeEach, describe, expect, it, vi } from "vitest";
import type { Annotation, SyncStep } from "@/reader/annotations/store";
import { stateKey } from "@/reader/aside";
import { hifzKey } from "@/reader/hifz/present";
import { sendHifz } from "@/reader/hifz/store";
import { favoriteKeys } from "@/reader/listening/favorites";
import { savedKey, slotsKey } from "@/reader/navigation/library";
import { pageKey, pageTimeKey } from "@/reader/place";
import { practiceKey } from "@/reader/practice/present";
import { wirdKey } from "@/reader/wird/present";
import { sendWird } from "@/reader/wird/store";
import { saysNothing } from "./agreed";
import { fakeServer } from "./fake-server";
import { accountKey } from "./present";
import type { Send } from "./sync";

// A space that is as this tab last found it, with nothing to send, is not read again (agreed.ts). What would hurt a
// reader is the opposite: a change taken for none, which then never leaves this browser.

const counted = vi.hoisted(() => ({
  /** The spaces that were read, each time one was. */
  reads: [] as string[],
  core: undefined as typeof import("@/lib/quran") | undefined,
}));
vi.mock("@/lib/quran", async (original) => {
  // The one core for all the tabs: it keeps nothing, and takes long to load.
  counted.core ??= await original<typeof import("@/lib/quran")>();
  const { core, reads } = counted;
  const noting =
    <A extends unknown[], R>(name: string, held: (...args: A) => R) =>
    (...args: A) => {
      reads.push(name);
      return held(...args);
    };
  return {
    ...core,
    heldLibrary: noting("library", core.heldLibrary),
    heldPassages: noting("passages", core.heldPassages),
    heldRecord: noting("record", core.heldRecord),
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

type Rows = Map<string, Annotation>;
/** A browser: its localStorage, and the database of its annotations. */
class Browser {
  local = new Map([[accountKey, signedIn("reader")]]);
  rows: Rows = new Map();
  state: string | undefined;
  asked = new Set<string>();

  use() {
    vi.stubGlobal("localStorage", {
      getItem: (key: string) => {
        this.asked.add(key);
        return this.local.get(key) ?? null;
      },
      setItem: (key: string, value: string) => void this.local.set(key, value),
      removeItem: (key: string) => this.local.delete(key),
    });
  }

  /** As IndexedDB does it: copies, in the order of their ids. */
  transact = async (step: SyncStep) => {
    const rows = [...this.rows.values()].sort((a, b) => (a.id < b.id ? -1 : 1));
    const next = step(structuredClone(rows), this.state);
    if (!next) return;
    for (const row of next.put ?? []) this.rows.set(row.id, row);
    for (const id of next.remove ?? []) this.rows.delete(id);
    this.state = next.state;
  };

  /** A page opened anew, or a second tab. With [forgets] it never knows a space again: the sync without agreed.ts. */
  async open(forgets = false) {
    vi.resetModules();
    if (forgets)
      vi.doMock("./agreed", async (original) => ({
        ...(await original<typeof import("./agreed")>()),
        stillAgreed: () => undefined,
      }));
    else vi.doUnmock("./agreed");
    const [{ spaces, passagesSpace }, { exchange }] = await Promise.all([
      import("./spaces"),
      import("./sync"),
    ]);
    const own = spaces.map((space) =>
      space.name === "passages" ? passagesSpace(this.transact, () => {}) : space,
    );
    return {
      spaces: own,
      /** Syncs, and gives back which spaces were read for it, and how often. */
      sync: async (send: Send, user = "reader", onlyWaiting = false) => {
        this.use();
        counted.reads.length = 0;
        const asked = await exchange(own, user, send, onlyWaiting);
        return { asked, reads: [...counted.reads].sort() };
      },
    };
  }
}
type Tab = Awaited<ReturnType<Browser["open"]>>;
const all = ["library", "passages", "record"];

beforeEach(() => {
  vi.stubGlobal("window", new EventTarget());
  vi.stubGlobal("navigator", {});
});
afterEach(() => {
  vi.unstubAllGlobals();
  vi.doUnmock("./agreed");
});

describe("a tab that has synced", () => {
  let browser: Browser;
  let account: ReturnType<typeof fakeServer>;
  let tab: Tab;
  const reads = async (send: Send = account.answer, user?: string) =>
    (await tab.sync(send, user)).reads;
  /** A text in the place of [key]'s that no space may take for the same: a digit more, or for JSON a space. */
  const other = (key: string) =>
    key === pageKey ? "51" : key === pageTimeKey ? "2000" : `${browser.local.get(key) ?? "[]"} `;

  beforeEach(async () => {
    browser = new Browser();
    browser.local
      .set(savedKey, JSON.stringify([star(1001), { ...star(2255), note: "تدبّر" }]))
      .set(pageKey, "50")
      .set(pageTimeKey, "1000");
    for (const id of ["a", "b"]) browser.rows.set(id, passage(id));
    account = fakeServer();
    tab = await browser.open();
    await reads();
    await reads();
  });

  it("reads nothing again while nothing changed, and another visit all of it once", async () => {
    const before = new Map(browser.local);
    expect(await reads()).toEqual([]);
    tab = await browser.open();
    expect(await reads()).toEqual(all);
    expect(await reads()).toEqual([]);
    expect(browser.local).toEqual(before);
  });

  it("reads a space again when any store it reads has another text", async () => {
    // What a new visit asks for is what the spaces are made of, and the state of each.
    browser.asked.clear();
    await (await browser.open()).sync(account.answer);
    const stores = [...browser.asked].filter(
      (key) => key !== accountKey && key !== "aywabayan.revision",
    );
    expect(stores).toEqual(
      expect.arrayContaining([
        ...[slotsKey, savedKey, stateKey("library")],
        ...[hifzKey, wirdKey, practiceKey, pageKey, pageTimeKey, stateKey("record")],
        ...[favoriteKeys.reciters, favoriteKeys.excerpts],
      ]),
    );
    for (const key of stores) {
      browser.local.set(key, other(key));
      expect(await reads(), key).not.toEqual([]);
      await reads();
      expect(await reads(), key).toEqual([]);
    }
  });

  it("reads all of it for another account", async () => {
    browser.local.set(accountKey, signedIn("another"));
    const others = fakeServer();
    expect(new Set(await reads(others.answer, "another"))).toEqual(new Set(all));
    expect(others.live("library")).toContain("star/1:1");
  });

  it("still has to send what it kept back while it only listened", async () => {
    browser.local.set(savedKey, "[]").set(pageKey, "51");
    browser.rows.delete("a");
    for (const space of tab.spaces) {
      await space.prepare("reader", true);
      expect(await space.prepare("reader"), space.name).toMatchObject({ pending: true });
    }
  });
});

it("ends the first meeting with an account that has nothing either", async () => {
  // Until it has ended, a day read on two devices counts once and not twice.
  const browser = new Browser();
  await (await browser.open()).sync(fakeServer().answer);
  expect(JSON.parse(JSON.parse(browser.state ?? "").state)).toMatchObject({ met: true });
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

/** The same numbers for the same [seed] (mulberry32). */
function dice(seed: number) {
  let a = seed;
  return (sides: number) => {
    a = (a + 0x6d2b79f5) | 0;
    let t = Math.imul(a ^ (a >>> 15), 1 | a);
    t = (t + Math.imul(t ^ (t >>> 7), 61 | t)) ^ t;
    return ((t ^ (t >>> 14)) >>> 0) % sides;
  };
}

/** Two browsers of one reader, the first with two tabs, over the accounts of two readers. */
class World {
  browsers = [new Browser(), new Browser()] as const;
  accounts = { reader: fakeServer(), another: fakeServer() };
  tabs: Tab[] = [];
  kept: Pick<Browser, "local" | "rows" | "state"> | undefined;
  constructor(readonly forgets: boolean) {}

  /** The tabs 0 and 1 are of the first browser, 2 of the second. */
  async open(tab: number) {
    this.tabs[tab] = await this.of(tab).open(this.forgets);
  }
  of = (tab: number) => this.browsers[tab < 2 ? 0 : 1];

  /** All that is stored anywhere. The ids of pushes are random, and say nothing. */
  contents() {
    const text = JSON.stringify([
      this.browsers.map(({ local, rows, state }) => [[...local].sort(), [...rows].sort(), state]),
      Object.values(this.accounts).map(({ rows }) => rows()),
    ]);
    return text.replaceAll(/[0-9a-f]{8}(-[0-9a-f]{4}){3}-[0-9a-f]{12}/g, "id");
  }
}

const broken = "[broken";
/** Something a reader, another tab, an import or a browser does to what is stored. */
function edit(world: World, tab: number, roll: (sides: number) => number) {
  const browser = world.of(tab);
  const { local, rows } = browser;
  browser.use();
  const [kind, n] = [roll(16), roll(6)];
  const id = `p${n}`;
  const list = (key: string): object[] => {
    const text = local.get(key) ?? "[]";
    return text === broken ? [] : JSON.parse(text);
  };
  const [saved, slots] = [list(savedKey), list(slotsKey)];
  const key = 1001 + n;
  const at = 1 + roll(1000);
  if (kind === 0) local.set(savedKey, JSON.stringify([{ ...star(key), at }, ...saved.slice(n)]));
  if (kind === 1)
    local.set(
      savedKey,
      JSON.stringify([{ ...star(key), at, note: `نص ${at}` }, ...saved.slice(1)]),
    );
  if (kind === 2) local.set(savedKey, JSON.stringify(saved.slice(1)));
  if (kind === 3 && slots[0])
    local.set(
      slotsKey,
      JSON.stringify(slots.with(0, { ...slots[0], placed: { ...star(key), at } })),
    );
  if (kind === 4) local.set(pageKey, String(1 + roll(604))).set(pageTimeKey, String(at));
  if (kind === 5) sendHifz({ type: "know", known: [{ unit: 1 + n, strength: "strong" }] });
  if (kind === 6) sendWird({ type: "add", day: 20_000 + (n % 2), pages: 1 + n });
  if (kind === 7)
    local.set(favoriteKeys.reciters, JSON.stringify(["husary", "alafasy"].slice(n % 3)));
  if (kind === 8 || kind === 9) rows.set(id, { ...passage(id, `نص ${at}`), updatedAt: at });
  if (kind === 10) rows.delete(id);
  // A whole browser kept as it was and put back later, or half of it: its two stores out of step.
  if (kind === 11) world.kept = { ...structuredClone({ local, rows }), state: browser.state };
  if (kind === 12 && world.kept) {
    const { local, rows, state } = structuredClone(world.kept);
    if (n !== 0) browser.local = local;
    if (n !== 1) [browser.rows, browser.state] = [rows, state];
  }
  // Cleared, in part or all of it.
  if (kind === 13) {
    const keys = [...local.keys()].filter((key) => key !== accountKey).sort();
    for (const key of n ? keys.slice(at % keys.length).slice(0, 1) : keys) local.delete(key);
    if (n === 1) [browser.rows, browser.state] = [new Map(), undefined];
  }
  if (kind === 14) local.set([savedKey, hifzKey, wirdKey, slotsKey][n % 4] ?? "", broken);
  if (kind === 15) local.set(accountKey, signedIn(n < 2 ? "another" : "reader"));
}

/** One step in [world], the same for the same [seed]; whether a sync asked, or what it threw, comes back. */
async function step(world: World, seed: number) {
  const roll = dice(seed);
  const [kind, tab] = [roll(10), roll(3)];
  if (kind < 4) return edit(world, tab, roll);
  if (kind === 4 && roll(3) === 0) return world.open(tab);
  if (kind === 5 && roll(6) === 0) return world.accounts.reader.wipe();
  const browser = world.of(tab);
  const user = JSON.parse(browser.local.get(accountKey) ?? "").user.id as "reader" | "another";
  const account = world.accounts[user];
  if (roll(12) === 0) account.full.add("library");
  else account.full.clear();
  const [meanwhile, lost, onlyWaiting] = [roll(3), roll(8), roll(3) === 0];
  let round = 0;
  try {
    const send: Send = async (parts) => {
      if (round++ > 0) return account.answer(parts);
      if (lost === 0) throw new Error("offline");
      if (meanwhile === 0) edit(world, tab, roll);
      const answers = await account.answer(parts);
      if (lost === 1) throw new Error("no answer");
      if (meanwhile === 1) edit(world, tab, roll);
      return answers;
    };
    return (await world.tabs[tab]?.sync(send, user, onlyWaiting))?.asked;
  } catch (error) {
    return String(error);
  }
}

it.each(Array.from({ length: 12 }, (_, i) => i))(
  "stores and sends what a sync that always reads does (%i)",
  async (run) => {
    // What is set aside is named by the time.
    vi.spyOn(Date, "now").mockReturnValue(1);
    const worlds = [new World(false), new World(true)] as const;
    let spared = 0;
    for (const world of worlds) for (const tab of [0, 1, 2]) await world.open(tab);
    for (let i = 0; i < 80; i++) {
      const outcomes = [];
      const reads = [];
      for (const world of worlds) {
        counted.reads.length = 0;
        outcomes.push(await step(world, run * 1000 + i));
        reads.push(counted.reads.length);
      }
      spared += (reads[1] ?? 0) - (reads[0] ?? 0);
      expect(outcomes[0], `step ${i}`).toEqual(outcomes[1]);
      expect(worlds[0].contents(), `step ${i}`).toBe(worlds[1].contents());
    }
    expect(spared).toBeGreaterThan(0);
  },
);
