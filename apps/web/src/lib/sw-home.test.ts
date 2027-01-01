import { readFileSync } from "node:fs";
import { runInNewContext } from "node:vm";
import { expect, it } from "vitest";

const site = "https://quran.test";
const catalog = "/api/mushaf/catalog";
const day = 24 * 60 * 60_000;

const codeOf = (name: string) => `/_next/static/chunks/${name}.js`;
/** The home page of deployment [name], which names one script of its own. */
const page = (name: string) =>
  `<html>${name}<script src="${codeOf(name)}" async=""></script>` +
  `<script src="/_next/static/chunks/old-browsers.js" noModule=""></script></html>`;
const html = (body: string, init?: ResponseInit) =>
  new Response(body, { ...init, headers: { "Content-Type": "text/html; charset=utf-8" } });
const offline = (): Response => {
  throw new TypeError("Failed to fetch");
};

// When the network answers, in milliseconds. A page takes almost 5 s on the slowest connection that was measured and
// works; by 10 s nobody should still be waiting for one that is silent, on which the browser gives up only after 30 s.
const slow = { after: 1000 };
const slowest = { after: 5000 };
const silent = { after: 10_000 };

/** A visitor's browser, and the site as its worker (public/sw.js) finds it. */
function visitor() {
  const stores = new Map<string, Map<string, Response>>();
  const listeners = new Map<string, (event: object) => void>();
  const state = {
    now: 1_800_000_000_000,
    /** The deployment the server has. */
    deployed: "one",
    /** What the server answers at an address instead of its pages, or throws without a connection. */
    server: undefined as undefined | ((path: string) => Response | Promise<Response>),
    /** What the browser's own cache holds: deployment "one" has run here. */
    browser: new Set([catalog, codeOf("one")]),
    /** What the page of the latest visit runs, and what the worker has told it. */
    runs: [codeOf("one")],
    told: [] as unknown[],
    /** The addresses the worker asked for by itself, with the credentials it sent. */
    asked: [] as string[],
    /** Whether the worker's caches work. */
    storage: true,
    /** Called when a copy begins to be written. */
    writing: () => {},
    /** How the network answers a page that the worker asks for itself. */
    navigation: (_url: string): Promise<Response> => Promise.reject(new TypeError("Asked twice")),
  };
  const store = (name: string) => {
    const kept = stores.get(name) ?? new Map<string, Response>();
    stores.set(name, kept);
    return kept;
  };
  const answer = async (path: string) => {
    const { deployed, now } = state;
    const response = state.server
      ? await state.server(path)
      : html(path === "/" ? page(deployed) : `${deployed} at ${path}`);
    response.headers.set("Date", new Date(now).toUTCString());
    if (!response.url) Object.defineProperty(response, "url", { value: site + path });
    return response;
  };
  /** Not at once, as on a disk. */
  const disk = () => new Promise((resolve) => setTimeout(resolve, 5));
  /** What waits for a time to pass, with the time. */
  let timers: { over: () => void; ms: number }[] = [];
  const pass = (time: number) => {
    for (const { over, ms } of timers) if (ms <= time) over();
    timers = timers.filter(({ ms }) => ms > time);
  };
  runInNewContext(readFileSync("public/sw.js", "utf8"), {
    Response,
    URL,
    Date: { now: () => state.now, parse: Date.parse },
    setTimeout: (over: () => void, ms: number) => timers.push({ over, ms }),
    fetch: async (request: string | { url: string }, init: RequestInit = {}) => {
      // The page itself, from a browser that has not asked for it by now.
      if (typeof request !== "string") return state.navigation(request.url);
      const path = request;
      if (init.cache === "only-if-cached") {
        if (!state.browser.has(path)) throw new TypeError("Failed to fetch");
        return new Response("");
      }
      state.asked.push(`${path} ${init.credentials ?? ""}`.trim());
      const response = await answer(path);
      return response;
    },
    caches: {
      match: async (path: string, { cacheName }: { cacheName?: string } = {}) =>
        [...stores]
          .filter(([name]) => !cacheName || name === cacheName)
          .map(([, kept]) => kept.get(path)?.clone())
          .find(Boolean),
      open: async (name: string) => {
        if (!state.storage) throw new Error("No storage");
        return {
          match: async (path: string) => store(name).get(path)?.clone(),
          put: async (path: string, response: Response) => {
            state.writing();
            // A whole page takes longer than what the others do.
            for (let i = 0; i < 4; i++) await disk();
            store(name).set(path, response);
          },
          delete: async (path: string) => {
            await disk();
            return store(name).delete(path);
          },
          addAll: async () => {},
          keys: async () => [],
        };
      },
    },
    self: {
      location: { origin: site },
      addEventListener: (type: string, listener: (event: object) => void) =>
        listeners.set(type, listener),
      skipWaiting: async () => {},
    },
  });
  const run = async (type: string, event: object) => {
    const work: Promise<unknown>[] = [];
    listeners.get(type)?.({
      ...event,
      waitUntil: (promise: Promise<unknown>) => work.push(promise),
    });
    return () => Promise.all(work);
  };
  /** The reader runs, and says so from [origin] with the code it has. */
  const loaded = async (data: unknown = { runs: state.runs }, origin = site) => {
    const source = { postMessage: (message: unknown) => state.told.push(message) };
    await (await run("message", { data, source, origin }))();
  };
  return {
    state,
    stores,
    loaded,
    install: async () => (await run("install", {}))(),
    /**
     * What the reader sees at [path]. The network takes [after] milliseconds to answer, and is faster than the device's
     * own storage if [quick]. Without [preload] the browser leaves the request to the worker. The page then loads,
     * unless the reader [leaves] before, and the visit is over when the worker has done all its work.
     */
    visit: async (
      path: string,
      { after = 0, quick = false, leaves = false, preload = true, cache = "default" } = {},
    ) => {
      let arrive = () => {};
      const arrival = new Promise<void>((resolve) => {
        arrive = resolve;
      });
      let shown: Promise<Response> | undefined;
      let asked = 0;
      if (!preload)
        state.navigation = async (url) => {
          expect([url, ++asked]).toEqual([site + path, 1]);
          await arrival;
          return answer(path);
        };
      const over = await run("fetch", {
        request: { method: "GET", mode: "navigate", url: site + path, cache },
        preloadResponse: preload ? arrival.then(() => answer(path)) : undefined,
        respondWith: (response: Promise<Response>) => {
          shown = response;
        },
      });
      shown?.catch(() => {});
      // Long enough for the copy to be read, were there one.
      const read = () => new Promise((resolve) => setTimeout(resolve, 20));
      if (after) pass(slow.after);
      if (!quick) await read();
      for (const { after: time } of [slowest, silent]) {
        if (time > after) break;
        pass(time);
        await read();
      }
      arrive();
      const text = await shown?.then((response) => response.text());
      // It runs, with the code it names.
      const [, name] = /^(?:<html>)?(\w+)(?: at |<script)/.exec(text ?? "") ?? [];
      if (name) {
        state.runs = [codeOf(name)];
        state.browser.add(codeOf(name));
      }
      await over();
      if (!leaves) await loaded();
      return text;
    },
  };
}

it("shows the copy of the last visit when the network is slow, at every place of the mushaf", async () => {
  const { visit, loaded, state } = visitor();
  await loaded();
  for (const path of ["/", "/page/53", "/surah/114", "/juz/30", "/hizb/60"])
    expect(await visit(path, slow), path).toBe(page("one"));
  // Nothing in it is the reader's own.
  expect(state.asked).toContain("/ omit");
  expect(state.asked).not.toContain("/");
});

it("shows what the network has when it answers in time", async () => {
  const { visit, loaded } = visitor();
  await loaded();
  expect(await visit("/page/53")).toBe("one at /page/53");
});

it("asks the network for what the copy cannot answer", async () => {
  const { visit, loaded } = visitor();
  await loaded();
  // Queries, ayahs that may not exist, places outside the mushaf and the other pages.
  for (const path of ["/?open=wird", "/page/5?mode=text", "/surah/2/287", "/page/605", "/privacy"])
    expect(await visit(path, slow), path).toBe(`one at ${path}`);
  // The reader reloads.
  await loaded();
  for (const cache of ["reload", "no-cache"])
    expect(await visit("/page/53", { ...slow, cache }), cache).toBe("one at /page/53");
});

it("shows an older deployment once at the most, and only one that has run here", async () => {
  const { visit, loaded, state } = visitor();
  await loaded();
  state.deployed = "two";
  expect(await visit("/page/53", slow)).toBe(page("one"));
  // The page hears of the newer one, whose files it brings. They do not make up for a deployment that has not run here:
  // what opens later in it may be missing, and gone from the server by the next visit.
  expect(state.told).toEqual([{ newer: [codeOf("two")] }]);
  state.browser.add(codeOf("two"));
  // Two deployments in a row that a slow visit has only seen from afar.
  state.deployed = "three";
  expect(await visit("/page/53", slow)).toBe("three at /page/53");
  expect(await visit("/page/53", slow)).toBe(page("three"));
  expect(state.told).toHaveLength(1);
});

it("keeps no deployment for a page of another one, though its files are all here", async () => {
  const { visit, loaded, state } = visitor();
  state.deployed = "two";
  // The downloaded reader is of its own deployment, however often it opens.
  state.browser.add(codeOf("two"));
  for (let opened = 0; opened < 2; opened++) await loaded({ runs: [codeOf("one")] });
  expect(await visit("/page/53", { ...slow, leaves: true })).toBe("two at /page/53");
  // Nor for one that runs a part of its files.
  state.browser.add("/_next/static/chunks/two.css");
  const more = `${page("two")}<link rel="stylesheet" href="/_next/static/chunks/two.css"/>`;
  state.server = () => html(more);
  await loaded({ runs: [codeOf("two")] });
  state.server = undefined;
  expect(await visit("/page/53", { ...slow, leaves: true })).toBe("two at /page/53");
  // A page that has opened more than it began with.
  await loaded({ runs: [codeOf("two"), codeOf("later")] });
  expect(await visit("/page/53", slow)).toBe(page("two"));
});

it("keeps nothing for a page that does not say what it runs", async () => {
  const { visit, loaded } = visitor();
  // A tab of before, and a message of something else.
  for (const data of ["loaded", undefined, { runs: codeOf("one") }]) await loaded(data ?? null);
  expect(await visit("/page/53", slow)).toBe("one at /page/53");
});

it("leaves the copy to the next visit of the reader on the pages around it", async () => {
  const { visit, loaded } = visitor();
  await loaded();
  expect(await visit("/privacy", { ...slow, leaves: true })).toBe("one at /privacy");
  expect(await visit("/page/53", slow)).toBe(page("one"));
});

it("shows the copy once when no network renews it", async () => {
  const { visit, loaded, state } = visitor();
  await loaded();
  state.server = offline;
  expect(await visit("/page/53", slow)).toBe(page("one"));
  state.server = undefined;
  state.deployed = "two";
  expect(await visit("/page/53", slow)).toBe("two at /page/53");
});

it("shows the copy only with all its code and the catalog on the device", async () => {
  // The browser made room for something else meanwhile.
  for (const missing of [codeOf("one"), catalog]) {
    const { visit, loaded, state } = visitor();
    await loaded();
    expect(state.browser.delete(missing)).toBe(true);
    expect(await visit("/page/53", slow), missing).toBe("one at /page/53");
  }
});

/** A refresh that asked the network and waits for the answer, that of deployment "one": [end] has it come. */
function refreshOnItsWay({ state, loaded }: ReturnType<typeof visitor>) {
  let come = () => {};
  const coming = new Promise<void>((resolve) => {
    come = resolve;
  });
  state.server = () => coming.then(() => html(page("one")));
  const over = loaded();
  state.server = undefined;
  state.deployed = "two";
  return async () => {
    come();
    await over;
  };
}

it("does not put an older copy over that of a later refresh", async () => {
  const site = visitor();
  const end = refreshOnItsWay(site);
  site.state.browser.add(codeOf("two"));
  await site.loaded({ runs: [codeOf("two")] });
  await end();
  expect(await site.visit("/page/53", slow)).toBe(page("two"));
});

it("does not put a copy back after a visit", async () => {
  // While the refresh waits for the network.
  const site = visitor();
  const end = refreshOnItsWay(site);
  expect(await site.visit("/page/53", { leaves: true })).toBe("two at /page/53");
  await end();
  expect(await site.visit("/page/53", slow)).toBe("two at /page/53");

  // While it writes.
  const { visit, loaded, state } = visitor();
  const visited = new Promise((resolve) => {
    state.writing = () => resolve(visit("/page/53", { ...slow, leaves: true }));
  });
  await Promise.all([loaded(), visited]);
  expect(await visit("/page/53", slow)).toBe("one at /page/53");
});

it("goes on after a storage that failed", async () => {
  const { visit, loaded, state } = visitor();
  state.storage = false;
  expect(await visit("/page/53", slow)).toBe("one at /page/53");
  state.storage = true;
  await loaded();
  expect(await visit("/page/53", slow)).toBe(page("one"));
});

it("hears the site's own pages alone", async () => {
  const { loaded, state } = visitor();
  await loaded(undefined, "https://elsewhere.test");
  expect(state.asked).toEqual([]);
});

it("does not show a copy of days ago", async () => {
  for (const passed of [3 * day, -3 * day]) {
    const { visit, loaded, state } = visitor();
    await loaded();
    state.now += passed;
    expect(await visit("/page/53", slow)).toBe("one at /page/53");
  }
});

it("keeps nothing but the site's own home page", async () => {
  const elsewhere = html(page("one"));
  Object.defineProperty(elsewhere, "url", { value: `${site}/login` });
  const redirected = html(page("one"));
  Object.defineProperty(redirected, "redirected", { value: true });
  for (const [name, answer] of Object.entries({
    "an error": html(page("one"), { status: 500 }),
    "a page that is not there": html(page("one"), { status: 404 }),
    "a redirect": redirected,
    "another page": elsewhere,
    "another file": new Response(page("one"), { headers: { "Content-Type": "text/plain" } }),
  })) {
    const { visit, loaded, state, stores } = visitor();
    await loaded();
    state.server = (path) => (path === "/" ? answer : html(`one at ${path}`));
    await visit("/page/53");
    expect([...(stores.get("aywabayan-home-v1")?.keys() ?? [])], name).toEqual([]);
  }
});

it("keeps one page, however many are read", async () => {
  const { visit, loaded, stores } = visitor();
  await loaded();
  for (let n = 1; n <= 10; n++) {
    await visit(`/page/${n}`, { quick: true });
    // However quick the network is, the next visit finds what it gave.
    expect(await visit("/page/1", slow)).toBe(page("one"));
    expect([...(stores.get("aywabayan-home-v1")?.keys() ?? [])]).toEqual(["/"]);
  }
});

it("gives the copy to one of two tabs that open together", async () => {
  const { visit, loaded } = visitor();
  await loaded();
  const both = await Promise.all([visit("/page/53", slow), visit("/page/53", slow)]);
  expect(both).toContain("one at /page/53");
});

it("falls back offline as before, whatever the copy", async () => {
  const { visit, loaded, install, state, stores } = visitor();
  await install();
  await loaded();
  state.server = offline;
  expect(await visit("/page/53")).toBe("one at /offline");
  stores.set("aywabayan-reader-v1", new Map([["/", html("the downloaded reader")]]));
  expect(await visit("/page/53")).toBe("the downloaded reader");
  expect(await visit("/privacy")).toBe("one at /offline");
});

/** A reader who has downloaded the mushaf, in the shell of then. */
const downloads = ({ stores }: ReturnType<typeof visitor>) =>
  stores.set("aywabayan-reader-v1", new Map([["/", html("the downloaded reader")]]));

it("opens the downloaded mushaf at its places when the connection does not answer", async () => {
  for (const preload of [true, false]) {
    const site = visitor();
    downloads(site);
    // One launch after the other, and an ayah that only the server knows not to be there.
    for (const path of ["/", "/", "/page/295?mode=text", "/surah/2/255", "/surah/2/287"])
      expect(await site.visit(path, { ...silent, preload, leaves: true }), path).toBe(
        "the downloaded reader",
      );
    for (const path of ["/privacy", "/page/605", "/surah/115"])
      expect(await site.visit(path, { ...silent, preload }), path).toBe(`one at ${path}`);
  }
});

it("leaves the downloaded mushaf to a connection that is silent, not slow", async () => {
  const site = visitor();
  downloads(site);
  expect(await site.visit("/page/53?mode=text", slowest)).toBe("one at /page/53?mode=text");
  // Who reloads wants what the server has.
  for (const cache of ["reload", "no-cache"])
    expect(await site.visit("/page/53", { ...silent, cache }), cache).toBe("one at /page/53");
  // What the server says of an address stands.
  site.state.server = () => html("not here", { status: 404 });
  expect(await site.visit("/surah/2/287", slowest)).toBe("not here");
});

it("waits for a silent connection without a whole download", async () => {
  const site = visitor();
  site.stores.set("aywabayan-reader-v1", new Map([["/api/mushaf/page/1", html("a page")]]));
  expect(await site.visit("/surah/2/255", silent)).toBe("one at /surah/2/255");
});

it("shows the kept page before the downloaded mushaf", async () => {
  const site = visitor();
  downloads(site);
  await site.loaded();
  // Two tabs that open together: the page is there for one of them, the mushaf for both.
  const tab = () => site.visit("/page/53", { ...silent, leaves: true });
  expect((await Promise.all([tab(), tab()])).sort()).toEqual([
    page("one"),
    "the downloaded reader",
  ]);
  expect(await tab()).toBe("the downloaded reader");
});
