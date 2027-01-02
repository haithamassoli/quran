import { afterEach, beforeEach, describe, expect, it, vi } from "vitest";
import type { Annotation, SyncStep } from "@/reader/annotations/store";
import { stateKey } from "@/reader/aside";
import { sendHifz } from "@/reader/hifz/store";
import { type Saved, type Slot, savedKey, slotsKey } from "@/reader/navigation/library";
import { pageKey, pageTimeKey } from "@/reader/place";
import { wirdKey } from "@/reader/wird/present";
import { sendWird } from "@/reader/wird/store";
import { fakeServer } from "./fake-server";
import { accountKey } from "./present";

// What a tab sends as it is closed. Nobody reads the answer, and it may come late, twice or not at all: whatever becomes
// of it, the account and the browsers have to end as if the next visit had sent it all.

const annotationsKey = vi.hoisted(() => "aywabayan-annotations");
const shared = vi.hoisted(() => ({
  core: undefined as typeof import("@/lib/quran") | undefined,
  browser: undefined as { transact(step: SyncStep): Promise<void>; forget(): void } | undefined,
}));
vi.mock("@/lib/quran", async (original) => {
  // The one core for all the tabs: it keeps nothing, and takes long to load.
  shared.core ??= await original<typeof import("@/lib/quran")>();
  return shared.core;
});
vi.mock("@/reader/annotations/store", () => ({
  annotationsKey,
  annotationStore: () => ({ refresh() {} }),
  syncAnnotations: (step: SyncStep) => shared.browser?.transact(step),
  forgetAnnotations: async (rows?: boolean) => rows && shared.browser?.forget(),
}));
vi.mock("@/reader/backup/undo", () => ({ snapshot: async () => undefined, undoKey: "undo" }));

type User = "reader" | "another";
const minute = 60_000;
/** Until all that was begun has ended: nothing here waits for a clock. */
async function quiet() {
  for (let i = 0; i < 20; i++) await new Promise((done) => setImmediate(done));
}

/** A server for the accounts of both readers, behind the requests the web app makes. */
class Net {
  accounts = { reader: fakeServer(), another: fakeServer() };
  /** Bodies of the exchange as they were sent, and whose token was with them. */
  sent: { user: User; body: string; keepalive: boolean }[] = [];
  offline = false;
  /** What happens to the next exchange that is waited for. */
  next: { lost?: "push" | "answer"; meanwhile?: () => void | Promise<void> } = {};
  /** Where a request goes that a closing tab makes; without it, to the server at once. */
  closing: ((arrive: () => Promise<unknown>) => void) | undefined;
  /** In seconds. */
  tokenLives = 3600;

  fetch = async (url: string, init: RequestInit) => {
    const bearer = new Headers(init.headers).get("Authorization")?.slice("Bearer ".length) ?? "";
    expect(url).not.toContain(bearer || "session");
    if (this.offline) throw new TypeError("offline");
    if (url.endsWith("/convex/token")) {
      const claims = btoa(JSON.stringify({ iat: 0, exp: this.tokenLives }));
      return Response.json({ token: `${bearer.replace("session-", "")}.${claims}.s` });
    }
    if (!url.endsWith("/api/mutation")) return Response.json({});
    const user = bearer.split(".")[0] as User;
    const body = String(init.body);
    this.sent.push({ user, body, keepalive: init.keepalive === true });
    const arrive = async () => {
      const { spaces } = JSON.parse(body).args;
      const answers = await this.accounts[user].answer(
        spaces.map((s: object) => JSON.stringify(s)),
      );
      return Response.json({ status: "success", value: `[${answers.join(",")}]` });
    };
    if (this.closing) {
      this.closing(arrive);
      return new Promise<Response>(() => {});
    }
    const { lost, meanwhile } = this.next;
    this.next = {};
    if (lost === "push") throw new TypeError("lost");
    const answer = await arrive();
    await meanwhile?.();
    if (lost === "answer") throw new TypeError("lost");
    return answer;
  };
}

class Browser {
  local = new Map<string, string>();
  rows = new Map<string, Annotation>();
  state: string | undefined;
  tabs: Tab[] = [];
  constructor(readonly net: Net) {}

  signIn(user: User) {
    const account = { token: `session-${user}`, user: { id: user, name: "", email: "" } };
    this.local.set(accountKey, JSON.stringify(account));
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
  forget() {
    this.rows.clear();
    this.state = undefined;
  }
  async open() {
    const tab = new Tab(this);
    this.tabs.push(tab);
    tab.use();
    vi.resetModules();
    tab.actions = await import("./actions");
    tab.actions.startAccount();
    await quiet();
    return tab;
  }
}

class Tab {
  window = new EventTarget();
  document = Object.assign(new EventTarget(), { hidden: false });
  actions!: typeof import("./actions");
  /** What a page that was left still waits for: it goes on once the page is back, and never in one that was closed. */
  private frozen: (() => void)[] | undefined;
  /** Every lock is free, but it comes a moment later: too late for a page that is gone by then. */
  private locks = {
    request: async (_: string, ...rest: unknown[]) => {
      await new Promise<void>((given) => {
        setImmediate(() => (this.frozen ? this.frozen.push(given) : given()));
      });
      return (rest.at(-1) as (lock: object) => unknown)({});
    },
  };
  constructor(readonly browser: Browser) {}

  /** The code runs in this tab now. */
  use() {
    const { local, net } = this.browser;
    shared.browser = this.browser;
    vi.stubGlobal("window", this.window);
    vi.stubGlobal("document", this.document);
    vi.stubGlobal("navigator", { locks: this.locks });
    vi.stubGlobal("fetch", net.fetch);
    vi.stubGlobal(
      "localStorage",
      new Proxy(
        {
          getItem: (key: string) => local.get(key) ?? null,
          setItem: (key: string, value: string) => void local.set(key, value),
          removeItem: (key: string) => local.delete(key),
        },
        // `Object.keys(localStorage)` gives what is stored.
        {
          ownKeys: () => [...local.keys()],
          getOwnPropertyDescriptor: () => ({ enumerable: true, configurable: true }),
        },
      ),
    );
  }
  /** Writes as the reader's screens do, and tells the tab. */
  write(values: Record<string, string>) {
    this.use();
    for (const [key, value] of Object.entries(values)) this.browser.local.set(key, value);
    for (const key of Object.keys(values)) this.window.dispatchEvent(new Event(key));
  }
  read(pages: number, day = 20_000, minutes = 0) {
    this.use();
    sendWird({ type: "add", day, pages, minutes });
  }
  /** Closed, left for another page, or put into the cache of pages: a browser tells of it the same way. */
  leave() {
    this.use();
    this.window.dispatchEvent(new Event("pagehide"));
    if (!this.document.hidden) {
      this.document.hidden = true;
      this.document.dispatchEvent(new Event("visibilitychange"));
    }
    this.frozen = [];
  }
  close() {
    this.leave();
    this.browser.tabs = this.browser.tabs.filter((tab) => tab !== this);
  }
  async hide() {
    this.use();
    this.document.hidden = true;
    this.document.dispatchEvent(new Event("visibilitychange"));
    await quiet();
  }
  async show() {
    this.use();
    for (const goOn of this.frozen ?? []) goOn();
    this.frozen = undefined;
    this.document.hidden = false;
    this.document.dispatchEvent(new Event("visibilitychange"));
    await quiet();
  }
  async sync() {
    this.use();
    await this.actions.syncNow();
    await quiet();
  }
}

let now = 0;
beforeEach(() => {
  now = 1_700_000_000_000;
  vi.spyOn(Date, "now").mockImplementation(() => now);
  vi.spyOn(performance, "now").mockImplementation(() => now);
  vi.stubEnv("NEXT_PUBLIC_CONVEX_URL", "https://cloud.test");
  vi.stubEnv("NEXT_PUBLIC_CONVEX_SITE_URL", "https://site.test");
  vi.stubGlobal("history", { replaceState() {} });
  vi.stubGlobal("location", { reload() {} });
  // What is planned for later never comes by itself: the tests say when there is a sync.
  vi.stubGlobal("setTimeout", (run: (...args: unknown[]) => void, ms = 0, ...args: unknown[]) =>
    ms <= 250 ? setImmediate(run, ...args) : undefined,
  );
});
afterEach(() => {
  vi.unstubAllGlobals();
  vi.unstubAllEnvs();
  vi.restoreAllMocks();
});

const pagesRead = (net: Net, user: User) =>
  valuesOf(net, user)
    .filter(([key]) => key.startsWith("wird/day/"))
    .reduce((sum, [, value]) => sum + (JSON.parse(value).read.handPages ?? 0), 0);
const valuesOf = (net: Net, user: User) =>
  net.accounts[user]
    .rows()
    .flatMap(({ rows }) => rows)
    .flatMap(([key, { value }]): [string, string][] => (value === null ? [] : [[key, value]]))
    .sort(([a], [b]) => (a < b ? -1 : 1));

describe("a tab that is closed", () => {
  let net: Net;
  let browser: Browser;
  let tab: Tab;
  const pushed = () => net.sent.filter(({ body }) => body.includes('"push"'));

  beforeEach(async () => {
    net = new Net();
    browser = new Browser(net);
    browser.signIn("reader");
    tab = await browser.open();
    await tab.sync();
    net.sent.length = 0;
    now += minute;
  });

  it("sends the last change, and the next visit the same push, which counts once", async () => {
    tab.read(4);
    tab.close();
    await quiet();
    expect(net.sent).toMatchObject([{ user: "reader", keepalive: true }]);
    expect(pagesRead(net, "reader")).toBe(4);
    const again = await browser.open();
    const ids = pushed().map(({ body }) => JSON.parse(body).args.spaces.at(-1).push.id);
    expect(new Set(ids).size).toBe(1);
    expect(ids).toHaveLength(2);
    again.read(3);
    await again.sync();
    expect(pagesRead(net, "reader")).toBe(7);
  });

  it("counts once what arrives after the next visit has gone on", async () => {
    tab.read(4);
    let late = async (): Promise<unknown> => undefined;
    net.closing = (arrive) => {
      late = arrive;
    };
    tab.close();
    net.closing = undefined;
    const next = await browser.open();
    next.read(3);
    net.next = { lost: "answer" };
    await next.sync();
    await late();
    next.read(2);
    await next.sync();
    expect(pagesRead(net, "reader")).toBe(9);
  });

  it("writes nothing but the push that is sent", async () => {
    tab.read(4);
    const before = new Map(browser.local);
    tab.close();
    const changed = [...browser.local].filter(([key, text]) => before.get(key) !== text);
    expect(changed.map(([key]) => key)).toEqual([stateKey("record")]);
    expect([...before.keys()].filter((key) => !browser.local.has(key))).toEqual([]);
  });

  it("sends once when it is hidden right after, and goes on when it comes back", async () => {
    tab.read(4);
    tab.leave();
    await quiet();
    expect(net.sent).toHaveLength(1);
    // From the cache of pages: the answer was never read, so the push is asked about, once.
    now += minute;
    await tab.show();
    expect(net.sent).toHaveLength(2);
    expect(pagesRead(net, "reader")).toBe(4);
    // Hidden first and closed then, it is the sync that sends, as ever.
    tab.read(2);
    await tab.hide();
    expect(net.sent).toHaveLength(3);
    expect(net.sent[2]?.body).not.toContain("/last");
    tab.leave();
    await quiet();
    expect(net.sent).toHaveLength(3);
    expect(pagesRead(net, "reader")).toBe(6);
  });

  it("does not send the same again when it is back for a moment and left once more", async () => {
    await tab.sync();
    net.sent.length = 0;
    tab.read(4);
    tab.leave();
    await tab.show();
    tab.leave();
    await quiet();
    expect(net.sent).toHaveLength(1);
  });

  it("sends what is only written as the page closes", async () => {
    // As the count of the time read does it, whose listener may have come later (reader/wird/count.ts).
    tab.read(1);
    tab.window.addEventListener("pagehide", () => tab.read(3));
    tab.close();
    await quiet();
    expect(net.sent).toHaveLength(1);
    expect(pagesRead(net, "reader")).toBe(4);
  });

  it("leaves it to the next visit in a hidden tab, which may not know yet that another one syncs", async () => {
    await tab.hide();
    net.sent.length = 0;
    await staysAsItIs();
  });

  it("leaves it to the next visit when it took so long that another tab may be syncing", async () => {
    vi.spyOn(performance, "now").mockImplementation(() => {
      now += 200;
      return now;
    });
    await staysAsItIs();
  });

  it("leaves it to the next visit, whole, when the browser has no more room", async () => {
    vi.spyOn(console, "error").mockImplementation(() => {});
    tab.read(4);
    const { local } = browser;
    const before = new Map(local);
    const set = vi.spyOn(local, "set").mockImplementation(() => {
      throw new DOMException("full", "QuotaExceededError");
    });
    tab.close();
    await quiet();
    set.mockRestore();
    expect(net.sent).toEqual([]);
    expect(local).toEqual(before);
    const next = await browser.open();
    next.read(3);
    await next.sync();
    expect(pagesRead(net, "reader")).toBe(7);
  });

  it("asks for nothing when there is nothing to send", async () => {
    tab.leave();
    tab.write({ [savedKey]: "[]" });
    tab.window.dispatchEvent(new Event(wirdKey));
    tab.leave();
    await quiet();
    expect(net.sent).toEqual([]);
  });

  /** Closes [tab] after a change that must stay for the next visit, with nothing written. */
  async function staysAsItIs(change = () => tab.read(4)) {
    change();
    const before = new Map(browser.local);
    tab.close();
    await quiet();
    expect(net.sent).toEqual([]);
    expect(browser.local).toEqual(before);
  }

  it("leaves it to the next visit when another tab synced since", async () => {
    // Two tabs that write the state at once would each send a push of their own.
    await browser.open();
    net.sent.length = 0;
    await staysAsItIs();
  });

  it("leaves it to the next visit without a token that still holds", async () => {
    now += 60 * minute;
    await staysAsItIs();
  });

  it("leaves it to the next visit when it is more than goes along", async () => {
    await staysAsItIs(() => {
      const saved: Saved = { key: 2255, page: 42, at: 1, note: "ن".repeat(20_000) };
      tab.write({ [savedKey]: JSON.stringify([saved]) });
    });
  });

  it("leaves it to the next visit in a large account, which takes long to read", async () => {
    const saved = Array.from({ length: 200 }, (_, i): Saved => {
      return { key: 2001 + i, page: 2, at: 1, note: "ن".repeat(1200) };
    });
    tab.write({ [savedKey]: JSON.stringify(saved) });
    await tab.sync();
    net.sent.length = 0;
    await staysAsItIs();
  });

  it("leaves it to the next visit while a push waits for its answer", async () => {
    tab.read(1);
    tab.close();
    tab = await browser.open();
    net.next = { lost: "answer" };
    tab.read(1);
    await tab.sync();
    net.sent.length = 0;
    await staysAsItIs();
  });

  it("leaves it to the next visit when a store has to be put right first", async () => {
    // Taken for empty, it would delete the star from the account.
    tab.write({ [savedKey]: JSON.stringify([{ key: 2255, page: 42, at: 1 }]) });
    await tab.sync();
    net.sent.length = 0;
    await staysAsItIs(() => tab.write({ [savedKey]: "[broken" }));
  });

  it("leaves it to the next visit when the account has to be met anew", async () => {
    // As aside.ts leaves it, after a record that could not be read.
    await staysAsItIs(() => {
      browser.local.set(stateKey("record"), JSON.stringify({ account: "reader" }));
      tab.read(4);
    });
  });

  it("leaves it to the next visit after a sync that failed", async () => {
    net.accounts.reader.full.add("record");
    tab.read(1);
    await tab.sync();
    net.sent.length = 0;
    await staysAsItIs();
  });

  it("leaves it to the sync that is under way", async () => {
    net.next = {
      meanwhile: () => {
        tab.read(4);
        tab.leave();
      },
    };
    // It never ends in a page that is gone.
    void tab.sync();
    await quiet();
    expect(net.sent).toHaveLength(1);
  });

  it("sends nothing for a reader who signed out, nor while an import runs", async () => {
    tab.read(4);
    const { watchImports } = await import("@/reader/backup/tabs");
    const stop = watchImports();
    browser.local.set("aywabayan.revision", "pending:other");
    await staysAsItIs();
    stop?.();
    browser.local.delete("aywabayan.revision");
    browser.local.set(accountKey, JSON.stringify({ user: { id: "reader" } }));
    tab.document.hidden = false;
    tab.leave();
    await quiet();
    expect(net.sent).toEqual([]);
  });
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
type Roll = ReturnType<typeof dice>;

const passage = (id: string, at: number): Annotation => ({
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
  note: `فائدة ${at}`,
  createdAt: 1,
  updatedAt: at,
});

/** What a reader did, counted by hand: what every device has to come to. */
class Told {
  pages = 0;
  stars = new Set<number>();
  notes = new Map<number, string>();
  passages = new Map<string, string>();
}

/**
 * Two browsers, the first with two tabs, over the accounts of two readers. Where it does not [send] as a tab closes, it
 * is the app without that: the same is done in both, and both have to end the same.
 */
class World {
  net = new Net();
  browsers = [new Browser(this.net), new Browser(this.net)] as const;
  told = { reader: new Told(), another: new Told() };
  /** What was sent by a tab that closed and is still on its way, by its browser. */
  late: [Browser, () => Promise<unknown>][] = [];
  arrived = 0;
  /** A place in the mushaf for each mark, so that no two devices write the same one. */
  marks = 0;
  /** The browser a mark was made in: only there it is changed again, so that how it ends does not hang on who was first. */
  writer = new Map<number, Browser>();
  constructor(readonly sends: boolean) {}

  async begin() {
    for (const browser of this.browsers) {
      browser.signIn("reader");
      await (await browser.open()).sync();
    }
    await this.browsers[0].open();
  }
  /** Whose data is in [browser], also after signing out of the account. */
  whose = (browser: Browser): User =>
    JSON.parse(browser.local.get(stateKey("record")) ?? "{}").account ??
    JSON.parse(browser.local.get(accountKey) ?? "{}").user?.id ??
    "reader";

  edit(tab: Tab, roll: Roll) {
    const { browser } = tab;
    const told = this.told[this.whose(browser)];
    const [kind, n] = [roll(9), 1 + roll(5)];
    const rows: Saved[] = JSON.parse(browser.local.get(savedKey) ?? "[]");
    const mark = 2001 + this.marks++;
    tab.use();
    if (kind < 3) {
      // The minutes tell the browsers apart: two that added the same to one day have equal rows, which pass for one.
      tab.read(n, 20_000 + (n % 2), +(browser === this.browsers[1]));
      told.pages += n;
    } else if (kind === 3) {
      tab.write({ [savedKey]: JSON.stringify([{ key: mark, page: 2, at: now }, ...rows]) });
      this.writer.set(mark, browser);
      told.stars.add(mark);
    } else if (kind === 4) {
      // Written once and changed once more, before or after it was sent.
      const mine = [...told.notes.keys()].filter((key) => this.writer.get(key) === browser);
      const key = mine[n - 1] ?? mark;
      const row = { key, page: 2, at: now, note: `نص ${now}` };
      const others = rows.filter((row) => row.key !== key || row.note === undefined);
      tab.write({ [savedKey]: JSON.stringify([row, ...others]) });
      this.writer.set(key, browser);
      told.notes.set(key, row.note);
    } else if (kind === 5) {
      const gone = [...told.stars].find((key) => this.writer.get(key) === browser);
      if (gone) {
        const others = rows.filter((row) => row.key !== gone || row.note !== undefined);
        tab.write({ [savedKey]: JSON.stringify(others) });
        told.stars.delete(gone);
      }
    } else if (kind === 6) {
      const slots: Slot[] = JSON.parse(browser.local.get(slotsKey) ?? "[]");
      const [first, ...rest] = slots;
      if (first) {
        const placed = { key: 2000 + n, page: 2, at: now };
        tab.write({ [slotsKey]: JSON.stringify([{ ...first, placed }, ...rest]) });
      }
    } else if (kind === 7) {
      tab.write({ [pageKey]: String(n * 100), [pageTimeKey]: String(now) });
      sendHifz({ type: "know", known: [{ unit: n, strength: "strong" }] });
    } else {
      const id = `p${mark}`;
      browser.rows.set(id, passage(id, now));
      tab.window.dispatchEvent(new Event(annotationsKey));
      told.passages.set(id, `فائدة ${now}`);
    }
  }

  /** Closes [tab], or leaves it for another page; [fate] is what becomes of what it sends. [busy] goes on beside it. */
  async leave(tab: Tab, fate: number, closed: boolean, busy?: Tab) {
    const { browser } = tab;
    // A browser gives such a request up within a minute: none is on its way for longer than a whole visit.
    await this.deliver(browser);
    if (this.sends) {
      this.net.closing = (arrive) => {
        this.arrived += +(fate > 0);
        if (fate === 1 || fate === 2) void arrive();
        if (fate === 2 || fate === 3) this.late.push([browser, arrive]);
      };
      tab.leave();
      this.net.closing = undefined;
    }
    tab.document.hidden = true;
    if (closed) browser.tabs = browser.tabs.filter((other) => other !== tab);
    busy?.use();
    await quiet();
  }
  async deliver(from?: Browser) {
    const due = this.late.filter(([browser]) => !from || browser === from);
    this.late = this.late.filter((late) => !due.includes(late));
    for (const [, arrive] of due) await arrive();
  }

  async step(roll: Roll) {
    const browser = this.browsers[roll(3) ? 0 : 1];
    const [kind, at, fate, more] = [roll(12), roll(2), roll(4), roll(3)];
    const tab = browser.tabs[at % Math.max(1, browser.tabs.length)];
    if (!tab) return void (await browser.open());
    const edits = dice(roll(1 << 30));
    if (tab.document.hidden) return tab.show();
    if (kind < 3) return this.edit(tab, edits);
    if (kind < 6) {
      this.edit(tab, edits);
      return this.leave(tab, fate, more > 0);
    }
    if (kind === 6) return void (await (browser.tabs.length < 2 && browser.open()));
    if (kind === 7) return this.deliver();
    if (kind === 8 && more === 0) return this.changeReader(browser, tab, fate > 1);
    const other = browser.tabs.find((other) => other !== tab && !other.document.hidden);
    const meanwhile = async () => {
      this.edit(tab, edits);
      // Another tab is closed while this one waits for its answer.
      if (other && more) await this.leave(other, fate, true);
      tab.use();
    };
    if (kind === 10 && other) {
      // Closed just before this tab is named, while it waits, or once it went on.
      this.edit(other, edits);
      tab.use();
      const synced = tab.sync();
      for (let i = 0; i < more + fate; i++) await new Promise((done) => setImmediate(done));
      await this.leave(other, fate, true, tab);
      return synced;
    }
    this.net.next = {
      ...(fate === 0 && { lost: "push" }),
      ...(fate === 1 && { lost: "answer" }),
      ...(kind === 11 && { meanwhile }),
    };
    if (kind === 9) await tab.hide();
    else await tab.sync();
    this.net.next = {};
  }

  /** Signs out right after a tab was closed, and someone signs in: on a browser that was emptied, or on the same data. */
  async changeReader(browser: Browser, tab: Tab, erase: boolean) {
    tab.use();
    const user = this.whose(browser);
    const other = user === "reader" ? "another" : "reader";
    if (erase) {
      expect(await tab.actions.signOut("sent")).toBe(true);
      expect(browser.local.has(stateKey("record"))).toBe(false);
    } else await tab.actions.signOut();
    browser.tabs = [];
    if (!erase) {
      // The data waits for its own reader: with another one signed in nothing of it goes.
      browser.signIn(other);
      const theirs = JSON.stringify(valuesOf(this.net, other));
      const guest = await browser.open();
      this.edit(guest, dice(1));
      await this.leave(guest, 1, true);
      expect(JSON.stringify(valuesOf(this.net, other))).toBe(theirs);
    }
    browser.signIn(erase ? other : user);
    await (await browser.open()).sync();
  }

  async end() {
    await this.deliver();
    for (const browser of this.browsers) browser.tabs = [];
    // Each reader once more on each browser that has their data, until nobody has anything new.
    for (let i = 0; i < 4; i++)
      for (const browser of this.browsers) {
        const tab = browser.tabs[0] ?? (await browser.open());
        await tab.sync();
      }
  }
  contents = () => ({
    accounts: [valuesOf(this.net, "reader"), valuesOf(this.net, "another")],
    browsers: this.browsers.map(({ local, rows }) => [
      ...[savedKey, slotsKey, wirdKey, pageKey, pageTimeKey].map((key) => sorted(local.get(key))),
      [...rows].sort(([a], [b]) => (a < b ? -1 : 1)),
    ]),
  });
}
function sorted(text = "null"): unknown {
  const value = JSON.parse(text);
  return Array.isArray(value) ? value.map((row) => JSON.stringify(row)).sort() : value;
}

it.each(Array.from({ length: 12 }, (_, i) => i))(
  "ends as without sending, whatever becomes of what was sent (%i)",
  async (run) => {
    vi.spyOn(console, "error").mockImplementation(() => {});
    const worlds = [new World(false), new World(true)] as const;
    for (const world of worlds) {
      now = 1_700_000_000_000;
      await world.begin();
      for (let i = 0; i < 90; i++) {
        now += minute;
        await world.step(dice(run * 1000 + i));
      }
      now += minute;
      await world.end();
      for (const user of ["reader", "another"] as const) {
        const { pages, stars, notes, passages } = world.told[user];
        const values = valuesOf(world.net, user);
        const at = (prefix: string) => values.filter(([key]) => key.startsWith(prefix));
        expect(pagesRead(world.net, user), `${user}, sends: ${world.sends}`).toBe(pages);
        expect(
          at("star/")
            .map(([key]) => key)
            .sort(),
        ).toEqual([...stars].map((key) => `star/2:${key - 2000}`).sort());
        expect(
          at("note/")
            .map(([, value]) => JSON.parse(value).note)
            .sort(),
        ).toEqual([...notes.values()].sort());
        expect(
          at("passage/")
            .map(([, value]) => JSON.parse(value).note)
            .sort(),
        ).toEqual([...passages.values()].sort());
      }
    }
    expect(worlds[1].contents()).toEqual(worlds[0].contents());
    expect(worlds[1].arrived).toBeGreaterThan(0);
  },
);
