import { afterEach, beforeEach, expect, it, vi } from "vitest";

/** All the row of the settings was told, in order. */
const states = vi.hoisted(() => [] as unknown[]);
vi.mock("./store", async (original) => {
  const { createStore } = await original<typeof import("./store")>();
  return {
    createStore<T>(initial: T) {
      const store = createStore(initial);
      const update = (next: T) => {
        states.push(next);
        store.update(next);
      };
      return { ...store, update };
    },
  };
});

const cacheName = "aywabayan-reader-v1";
const pageKey = (n: number) => `/api/mushaf/page/${n}`;
/** The browser's caches: one that is deleted stays with whoever holds it, and nobody else finds it. */
let stored: Map<string, Map<string, Response>>;
/** The page whose copy no longer fits on the device. */
let full: string | undefined;
/** The site's answer to an address: nothing special as long as it says nothing. */
let answer: (url: string, signal: AbortSignal) => Response | Promise<Response> | undefined;
let asked: string[];
/** What the browser says when the last step has the worker of the site registered. */
let register: () => Promise<unknown>;
let underWay: number;
let most: number;

const pageOf = (url: string) => Number(/\/print\/(\d+)$/.exec(url)?.[1] ?? 0);
const askedFor = (n: number) => asked.filter((url) => pageOf(url) === n).length;
const keptPages = () =>
  [...(stored.get(cacheName)?.keys() ?? [])].filter((key) =>
    key.startsWith(pageKey(0).slice(0, -1)),
  ).length;
const percents = () =>
  states.flatMap((state) =>
    typeof state === "object" ? [(state as { percent: number }).percent] : [],
  );
const lost = () => (states.at(-1) as { lost?: boolean }).lost;

function openCache(name: string) {
  const files = stored.get(name) ?? new Map<string, Response>();
  stored.set(name, files);
  const cache = {
    keys: async () => [...files.keys()].map((key) => ({ url: `https://quran.test${key}` })),
    match: async (key: string) => files.get(key)?.clone(),
    put: async (key: string, response: Response) => {
      if (key === full) throw new DOMException("No room", "QuotaExceededError");
      files.set(key, response);
    },
    addAll: async (requests: Request[]) => {
      for (const { url } of requests) files.set(new URL(url).pathname, new Response());
    },
    delete: async (key: string) => files.delete(key),
  };
  return cache;
}

beforeEach(() => {
  vi.resetModules();
  vi.useFakeTimers();
  vi.stubEnv("NODE_ENV", "production");
  states.length = 0;
  stored = new Map();
  full = undefined;
  answer = () => undefined;
  asked = [];
  underWay = 0;
  most = 0;
  vi.stubGlobal("window", new EventTarget());
  // As in Safari before 17.4.
  Object.defineProperty(AbortSignal, "any", { value: undefined, configurable: true });
  vi.stubGlobal("document", { documentElement: { outerHTML: "" } });
  vi.stubGlobal(
    "Request",
    class {
      url: string;
      constructor(url: string) {
        this.url = new URL(url, "https://quran.test").href;
      }
    },
  );
  vi.stubGlobal("caches", {
    open: async (name: string) => openCache(name),
    match: async (key: string) => stored.get(cacheName)?.get(key)?.clone(),
    delete: async (name: string) => stored.delete(name),
  });
  vi.stubGlobal("fetch", async (url: string, { signal }: { signal: AbortSignal }) => {
    asked.push(url);
    if (pageOf(url)) most = Math.max(most, ++underWay);
    try {
      signal.throwIfAborted();
      await new Promise((resolve) => setTimeout(resolve, 10));
      signal.throwIfAborted();
      return (await answer(url, signal)) ?? new Response(`${url}'s`);
    } finally {
      if (pageOf(url)) underWay--;
    }
  });
  const worker = Object.assign(new EventTarget(), { state: "activated" });
  register = async () => ({ active: worker, update: async () => {} });
  // By name: how many hold it, and whether it is shared.
  const held = new Map<string, { count: number; shared: boolean }>();
  vi.stubGlobal("navigator", {
    onLine: true,
    serviceWorker: { register: () => register() },
    locks: {
      request: async (
        name: string,
        { mode }: LockOptions,
        work: (lock: unknown) => Promise<unknown>,
      ) => {
        const shared = mode === "shared";
        const now = held.get(name);
        if (now?.count && !(shared && now.shared)) return work(null);
        const mine = now?.count ? now : { count: 0, shared };
        held.set(name, mine);
        mine.count++;
        try {
          return await work({});
        } finally {
          mine.count--;
        }
      },
    },
  });
});
const { any } = AbortSignal;
afterEach(() => {
  Object.defineProperty(AbortSignal, "any", { value: any, configurable: true });
  vi.useRealTimers();
  vi.unstubAllEnvs();
  vi.unstubAllGlobals();
});

/** Starts the download as a saved recitation does, in a tab of its own. */
async function tab() {
  vi.resetModules();
  const { ensureOfflineReader } = await import("./offline");
  const recitation = new AbortController();
  const end = vi.fn();
  ensureOfflineReader(recitation.signal).then(
    () => end("installed"),
    (error) => end(error.name === "AbortError" ? "cancelled" : "failed"),
  );
  return { end, cancel: () => recitation.abort() };
}
const seconds = (count: number) => vi.advanceTimersByTimeAsync(count * 1000);
const cut = () => Promise.reject(new TypeError("Failed to fetch"));

it("keeps every page, a few at a time, and counts only forwards", async () => {
  const { end } = await tab();
  await seconds(10);
  expect(end).toHaveBeenCalledWith("installed");
  expect(keptPages()).toBe(604);
  expect(most).toBe(4);
  // Each page under its own address, whichever came first.
  expect(await stored.get(cacheName)?.get(pageKey(257))?.text()).toBe("/api/mushaf/print/257's");
  expect(percents()).toEqual(percents().toSorted((a, b) => a - b));
  expect(states.at(-1)).toBe("installed");
});

it("goes on by itself after a cut, and asks again only for what was lost", async () => {
  let gone = false;
  answer = () => (gone ? cut() : undefined);
  const { end } = await tab();
  await seconds(0.5);
  gone = true;
  await seconds(3);
  expect(lost()).toBe(true);
  gone = false;
  await seconds(20);
  expect(end).toHaveBeenCalledWith("installed");
  expect(keptPages()).toBe(604);
  expect(asked.filter(pageOf).length).toBeLessThan(604 + 4 * 4);
  expect(percents()).toEqual(percents().toSorted((a, b) => a - b));
});

it("asks at once when the browser says the connection is back", async () => {
  let gone = true;
  answer = () => (gone ? cut() : undefined);
  const { end } = await tab();
  // In the middle of a wait of fifteen seconds.
  await seconds(17);
  gone = false;
  window.dispatchEvent(new Event("online"));
  await seconds(5);
  expect(end).toHaveBeenCalledWith("installed");
});

it("gives up after some minutes without a connection, and goes on from there when asked", async () => {
  let gone = false;
  answer = () => (gone ? cut() : undefined);
  const first = await tab();
  await seconds(0.5);
  gone = true;
  await seconds(240);
  expect(first.end).not.toHaveBeenCalled();
  await seconds(240);
  expect(first.end).toHaveBeenCalledWith("failed");
  expect(states.at(-1)).toBe("failed");
  const before = keptPages();
  expect(before).toBeGreaterThan(0);
  gone = false;
  asked = [];
  await tab();
  await seconds(10);
  expect(asked.filter(pageOf)).toHaveLength(604 - before);
  expect(keptPages()).toBe(604);
});

it("notices a connection that fell silent without an error", async () => {
  let silent = true;
  answer = (url, signal) =>
    silent && pageOf(url) === 9
      ? new Promise((_resolve, reject) =>
          signal.addEventListener("abort", () => reject(signal.reason)),
        )
      : undefined;
  const { end } = await tab();
  await seconds(25);
  expect(end).not.toHaveBeenCalled();
  silent = false;
  await seconds(20);
  expect(end).toHaveBeenCalledWith("installed");
});

it("tries a page again alone when the server refuses it", async () => {
  answer = (url) =>
    pageOf(url) === 5 && askedFor(5) < 3 ? new Response(null, { status: 503 }) : undefined;
  const { end } = await tab();
  await seconds(10);
  expect(end).toHaveBeenCalledWith("installed");
  expect(askedFor(5)).toBe(3);
  expect(asked.filter(pageOf)).toHaveLength(604 + 2);
  // The connection was there all the time.
  expect(states).not.toContainEqual(expect.objectContaining({ lost: true }));
});

it("is not complete without a page that never comes", async () => {
  answer = (url) => (pageOf(url) === 600 ? new Response(null, { status: 503 }) : undefined);
  const { end } = await tab();
  await seconds(60);
  expect(end).toHaveBeenCalledWith("failed");
  expect(askedFor(600)).toBe(5);
  expect(stored.get(cacheName)?.has("/")).toBe(false);
});

it("stops when the device is full, and keeps what it has", async () => {
  full = pageKey(100);
  const { end } = await tab();
  await seconds(10);
  expect(end).toHaveBeenCalledWith("failed");
  expect(askedFor(100)).toBe(1);
  expect(asked.filter(pageOf).length).toBeLessThan(110);
  expect(keptPages()).toBeGreaterThan(90);
  expect(stored.get(cacheName)?.has("/")).toBe(false);
});

it("leaves nothing on its way and nothing behind when it is cancelled", async () => {
  const { end, cancel } = await tab();
  await seconds(0.5);
  expect(underWay).toBe(4);
  cancel();
  await seconds(0.1);
  expect(end).toHaveBeenCalledWith("cancelled");
  expect(underWay).toBe(0);
  const before = asked.length;
  await seconds(60);
  expect(asked).toHaveLength(before);
  expect(stored.has(cacheName)).toBe(false);
  expect(states.at(-1)).toBe("idle");
});

it("can be cancelled while it waits for the connection", async () => {
  answer = cut;
  const { end, cancel } = await tab();
  await seconds(20);
  cancel();
  await seconds(0.1);
  expect(end).toHaveBeenCalledWith("cancelled");
  const before = asked.length;
  await seconds(600);
  expect(asked).toHaveLength(before);
});

it("goes on with what the released version kept, one page after another", async () => {
  const older = openCache(cacheName);
  for (let n = 1; n <= 300; n++) await older.put(pageKey(n), new Response("older"));
  const { end } = await tab();
  await seconds(10);
  expect(end).toHaveBeenCalledWith("installed");
  expect(asked.filter(pageOf)).toHaveLength(304);
  expect(await stored.get(cacheName)?.get(pageKey(300))?.text()).toBe("older");
  expect(percents()[1]).toBe(49);
});

it("completes in both of two tabs that download at the same time", async () => {
  const first = await tab();
  await seconds(0.2);
  const second = await tab();
  await seconds(20);
  expect(first.end).toHaveBeenCalledWith("installed");
  expect(second.end).toHaveBeenCalledWith("installed");
  expect(keptPages()).toBe(604);
  // Neither asks for what the other has kept before it.
  expect(asked.filter(pageOf).length).toBeLessThan(2 * 604);
});

it("leaves the download of another tab alone when this one is cancelled", async () => {
  const first = await tab();
  await seconds(0.1);
  const second = await tab();
  await seconds(0.2);
  second.cancel();
  await seconds(10);
  expect(second.end).toHaveBeenCalledWith("cancelled");
  expect(first.end).toHaveBeenCalledWith("installed");
  expect(keptPages()).toBe(604);
});

it("does not call it complete when the pages were removed meanwhile", async () => {
  answer = (url) => {
    // Another tab removes the mushaf.
    if (pageOf(url) === 300) stored.delete(cacheName);
    return undefined;
  };
  const { end } = await tab();
  await seconds(10);
  expect(end).toHaveBeenCalledWith("failed");
  expect(stored.get(cacheName)?.has("/")).toBeFalsy();
});

it("keeps the shell it started with when the site changes on the way", async () => {
  let site = "old";
  answer = (url) => {
    if (pageOf(url) === 200) site = "new";
    return url === "/" ? new Response(site) : undefined;
  };
  const { end } = await tab();
  await seconds(10);
  expect(end).toHaveBeenCalledWith("installed");
  // Its code was kept with it, before the pages.
  expect(await stored.get(cacheName)?.get("/")?.text()).toBe("old");
  expect(asked.filter((url) => url === "/")).toHaveLength(1);
});

it.each(["the first", "the second"])(
  "leaves the pages to the other tab when %s of two that work side by side is cancelled",
  async (which) => {
    let gone = false;
    answer = () => (gone ? cut() : undefined);
    const first = await tab();
    await seconds(0.5);
    gone = true;
    const second = await tab();
    // The first waits for the connection, and the second does not see it get on.
    await seconds(60);
    const [cancelled, other] = which === "the first" ? [first, second] : [second, first];
    cancelled.cancel();
    await seconds(1);
    expect(cancelled.end).toHaveBeenCalledWith("cancelled");
    expect(keptPages()).toBeGreaterThan(0);
    gone = false;
    await seconds(30);
    expect(other.end).toHaveBeenCalledWith("installed");
    expect(keptPages()).toBe(604);
  },
);

it("goes on when the connection is lost again and again at the last step", async () => {
  const works = register;
  let cuts = 3;
  register = () => (cuts-- > 0 ? cut() : works());
  const { end } = await tab();
  await seconds(10);
  expect(end).toHaveBeenCalledWith("installed");
});

it("gives up the last step when the worker cannot be installed", async () => {
  register = cut;
  const { end } = await tab();
  await seconds(30);
  expect(end).toHaveBeenCalledWith("failed");
  expect(stored.get(cacheName)?.has("/")).toBe(false);
});

it("gives up the last step when the browser never answers", async () => {
  register = () => new Promise(() => {});
  const { end } = await tab();
  await seconds(150);
  expect(end).toHaveBeenCalledWith("failed");
});

it("says at once that the device is full, though another page waits for the connection", async () => {
  full = pageKey(100);
  answer = (url) => (pageOf(url) === 99 ? cut() : undefined);
  const { end } = await tab();
  await seconds(5);
  expect(end).toHaveBeenCalledWith("failed");
  expect(states.at(-1)).toBe("failed");
  const before = asked.length;
  await seconds(60);
  expect(asked).toHaveLength(before);
});

it("deletes nothing that another tab has finished", async () => {
  let gone = false;
  answer = () => (gone ? cut() : undefined);
  const { end, cancel } = await tab();
  await seconds(0.5);
  gone = true;
  await seconds(5);
  stored.get(cacheName)?.set("/", new Response("", { headers: { "X-Aywabayan-Shell": "16" } }));
  cancel();
  await seconds(1);
  expect(end).toHaveBeenCalledWith("cancelled");
  expect(stored.get(cacheName)?.has("/")).toBe(true);
  expect(states.at(-1)).toBe("installed");
});

it("goes on one at a time with a server that refuses now and then", async () => {
  answer = (url) =>
    pageOf(url) % 10 === 0 && pageOf(url) && askedFor(pageOf(url)) < 2
      ? new Response(null, { status: 503 })
      : undefined;
  const { end } = await tab();
  await seconds(5);
  most = 0;
  await seconds(120);
  expect(most).toBe(1);
  expect(end).toHaveBeenCalledWith("installed");
});
