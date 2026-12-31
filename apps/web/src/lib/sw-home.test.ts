import { readFileSync } from "node:fs";
import { runInNewContext } from "node:vm";
import { expect, it } from "vitest";

const site = "https://quran.test";
const catalog = "/api/mushaf/catalog";
const day = 24 * 60 * 60_000;

/** The home page of deployment [name], which names one script of its own. */
const page = (name: string) =>
  `<html>${name}<script>__readerBoot</script><script src="/_next/static/chunks/${name}.js" async=""></script>` +
  `<script src="/_next/static/chunks/old-browsers.js" noModule=""></script></html>`;
const html = (body: string, init?: ResponseInit) =>
  new Response(body, { ...init, headers: { "Content-Type": "text/html; charset=utf-8" } });

/** A visitor's browser, and the site as its worker (public/sw.js) finds it. */
function visitor() {
  const stores = new Map<string, Map<string, Response>>();
  const listeners = new Map<string, (event: object) => void>();
  const state = {
    now: 1_800_000_000_000,
    /** What the server answers at an address, or throws without a connection. */
    server: (path: string): Response | Promise<Response> =>
      html(path === "/" ? page("one") : `the page at ${path}`),
    /** What the browser's own cache holds. */
    browser: new Set([catalog]),
    /** The addresses the worker asked for by itself, with the credentials it sent. */
    asked: [] as string[],
    /** Whether the worker's caches work. */
    storage: true,
    /** Called when a copy begins to be written. */
    writing: () => {},
  };
  const store = (name: string) => {
    const kept = stores.get(name) ?? new Map<string, Response>();
    stores.set(name, kept);
    return kept;
  };
  const answer = async (path: string) => {
    const response = await state.server(path);
    if (!response.url) Object.defineProperty(response, "url", { value: site + path });
    return response;
  };
  /** Not at once, as on a disk. */
  const disk = () => new Promise((resolve) => setTimeout(resolve, 5));
  let headStart = () => {};
  runInNewContext(readFileSync("public/sw.js", "utf8"), {
    Response,
    Headers,
    URL,
    Date: { now: () => state.now },
    setTimeout: (over: () => void) => {
      headStart = over;
    },
    fetch: async (path: string, init: RequestInit = {}) => {
      if (init.cache === "only-if-cached") {
        if (!state.browser.has(path)) throw new TypeError("Failed to fetch");
        return new Response("");
      }
      state.asked.push(`${path} ${init.credentials ?? ""}`.trim());
      const response = await answer(path);
      if (path.startsWith("/_next/") && response.ok) state.browser.add(path);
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
  /** The page at [path] has loaded, and says so from [origin]. */
  const loaded = async (path = "/", origin = site) => {
    const source = { url: origin + path };
    await (await run("message", { data: "loaded", source, origin }))();
  };
  return {
    state,
    stores,
    loaded,
    install: async () => (await run("install", {}))(),
    /**
     * What the reader sees at [path]. The network is slower than its head start if [slow], and faster than the
     * device's own storage if [quick]. The page then loads, unless the reader [leaves] before, and the visit is over
     * when the worker has done all its work.
     */
    visit: async (
      path: string,
      { slow = false, quick = false, leaves = false, cache = "default" } = {},
    ) => {
      let arrive = () => {};
      const arrival = new Promise<void>((resolve) => {
        arrive = resolve;
      });
      let shown: Promise<Response> | undefined;
      const over = await run("fetch", {
        request: { method: "GET", mode: "navigate", url: site + path, cache },
        preloadResponse: arrival.then(() => answer(path)),
        respondWith: (response: Promise<Response>) => {
          shown = response;
        },
      });
      shown?.catch(() => {});
      if (slow) headStart();
      // Long enough for the copy to be read, were there one.
      if (!quick) await new Promise((resolve) => setTimeout(resolve, 20));
      arrive();
      const text = await shown?.then((response) => response.text());
      await over();
      if (!leaves) await loaded(path);
      return text;
    },
  };
}
const slow = { slow: true };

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
  expect(await visit("/page/53")).toBe("the page at /page/53");
});

it("asks the network for what the copy cannot answer", async () => {
  const { visit, loaded } = visitor();
  await loaded();
  // Queries, ayahs that may not exist, places outside the mushaf and the other pages.
  for (const path of ["/?open=wird", "/page/5?mode=text", "/surah/2/287", "/page/605", "/privacy"])
    expect(await visit(path, slow), path).toBe(`the page at ${path}`);
  // The reader reloads.
  await loaded();
  for (const cache of ["reload", "no-cache"])
    expect(await visit("/page/53", { slow: true, cache }), cache).toBe("the page at /page/53");
});

it("shows an older deployment once at the most, and never after a newer one", async () => {
  const { visit, loaded, state } = visitor();
  await loaded();
  /** The site is another now, and has only its own files. */
  const deploy = (name: string, files = true) => {
    state.server = (path) => {
      if (path.startsWith("/_next/"))
        return new Response("", { status: files && path.includes(name) ? 200 : 404 });
      return html(path === "/" ? page(name) : `${name} at ${path}`);
    };
  };
  deploy("two");
  expect(await visit("/page/53", slow)).toBe(page("one"));
  expect(await visit("/page/53", slow)).toBe(page("two"));

  // The code of the newer one does not come: there is no copy of it, and none of the older one either.
  deploy("three", false);
  expect(await visit("/page/53")).toBe("three at /page/53");
  expect(await visit("/page/53", slow)).toBe("three at /page/53");
});

/** A refresh that asked the network and waits for the answer, that of deployment "one": [end] has it come. */
function refreshOnItsWay({ state, loaded }: ReturnType<typeof visitor>) {
  let come = () => {};
  const coming = new Promise<void>((resolve) => {
    come = resolve;
  });
  state.server = () => coming.then(() => html(page("one")));
  const over = loaded();
  state.server = (path) => html(path === "/" ? page("two") : `two at ${path}`);
  return async () => {
    come();
    await over;
  };
}

it("does not put an older copy over that of a later refresh", async () => {
  const site = visitor();
  const end = refreshOnItsWay(site);
  await site.loaded();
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
    state.writing = () => resolve(visit("/page/53", { slow: true, leaves: true }));
  });
  await Promise.all([loaded(), visited]);
  expect(await visit("/page/53", slow)).toBe("the page at /page/53");
});

it("goes on after a storage that failed", async () => {
  const { visit, loaded, state } = visitor();
  state.storage = false;
  expect(await visit("/page/53", slow)).toBe("the page at /page/53");
  state.storage = true;
  await loaded();
  expect(await visit("/page/53", slow)).toBe(page("one"));
});

it("hears the site's own pages alone", async () => {
  const { loaded, state } = visitor();
  await loaded("/", "https://elsewhere.test");
  expect(state.asked).toEqual([]);
});

it("shows the copy once when no network renews it", async () => {
  const { visit, loaded, state } = visitor();
  await loaded();
  state.server = () => {
    throw new TypeError("Failed to fetch");
  };
  expect(await visit("/page/53", slow)).toBe(page("one"));
  state.server = (path) => html(`two at ${path}`);
  expect(await visit("/page/53", slow)).toBe("two at /page/53");
});

it("shows the copy only with all its code and the catalog on the device", async () => {
  // The browser made room for something else meanwhile.
  for (const missing of ["/_next/static/chunks/one.js", catalog]) {
    const { visit, loaded, state } = visitor();
    await loaded();
    expect(state.browser.delete(missing)).toBe(true);
    expect(await visit("/page/53", slow), missing).toBe("the page at /page/53");
  }
  // The reader's download has them too.
  const { visit, loaded, state, stores } = visitor();
  await loaded();
  stores.set("aywabayan-reader-v1", new Map([...state.browser].map((path) => [path, html("")])));
  state.browser.clear();
  expect(await visit("/page/53", slow)).toBe(page("one"));
});

it("loads the code of the copy once, and for readers alone", async () => {
  const { visit, state } = visitor();
  const code = () => state.asked.filter((path) => path.startsWith("/_next/"));
  await visit("/privacy");
  expect(code()).toEqual([]);
  await visit("/page/53");
  await visit("/page/54");
  // Not the script that only older browsers load.
  expect(code()).toEqual(["/_next/static/chunks/one.js"]);
});

it("does not show a copy of days ago", async () => {
  for (const passed of [3 * day, -3 * day]) {
    const { visit, loaded, state } = visitor();
    await loaded();
    state.now += passed;
    expect(await visit("/page/53", slow)).toBe("the page at /page/53");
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
    "a login page under the same address": html("<html>Sign in</html>"),
    "another file": new Response(page("one"), { headers: { "Content-Type": "text/plain" } }),
  })) {
    const { visit, loaded, state, stores } = visitor();
    await loaded();
    state.server = (path) => (path === "/" ? answer : html(`the page at ${path}`));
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
  expect(both).toContain("the page at /page/53");
});

it("falls back offline as before, whatever the copy", async () => {
  const { visit, loaded, install, state, stores } = visitor();
  await install();
  await loaded();
  const offline = () => {
    state.server = () => {
      throw new TypeError("Failed to fetch");
    };
  };
  offline();
  expect(await visit("/page/53")).toBe("the page at /offline");
  stores.set("aywabayan-reader-v1", new Map([["/", html("the downloaded reader")]]));
  expect(await visit("/page/53")).toBe("the downloaded reader");
  expect(await visit("/privacy")).toBe("the page at /offline");
});
