import { beforeEach, expect, it, vi } from "vitest";

const { rests, stored, notices } = vi.hoisted(() => ({
  rests: { wait: async (_left: AbortSignal) => true },
  stored: { works: true, values: new Map<string, string>() },
  notices: [] as { text: string; label?: string }[],
}));
vi.mock("./rested", () => ({ rested: (left: AbortSignal) => rests.wait(left) }));
vi.mock("./settings", () => ({
  recall: (key: string) => stored.values.get(key) ?? null,
  remember: (key: string, value: string) => stored.works && stored.values.set(key, value),
}));
vi.mock("./notice", () => ({
  notify: (text: string, action?: { label: string }) =>
    notices.push({ text, label: action?.label }),
}));

const chunk = (name: string) => `/_next/static/chunks/${name}`;

/** One tab of the reader, whose page runs [files], and the site. */
let asked: string[];
let sent: unknown[];
let worker: EventTarget & { ready?: Promise<unknown> };
let answer: (path: string) => Promise<Response>;
/** The locks that any tab holds. */
let held: { name: string }[];
beforeEach(() => {
  vi.resetModules();
  vi.useRealTimers();
  rests.wait = async () => true;
  stored.works = true;
  stored.values.clear();
  notices.length = 0;
  held = [];
  asked = [];
  sent = [];
  answer = async () => new Response("code");
  worker = new EventTarget();
  worker.ready = Promise.resolve({ active: { postMessage: (data: unknown) => sent.push(data) } });
  vi.stubGlobal("window", new EventTarget());
  const page = Object.assign(new EventTarget(), {
    readyState: "complete",
    hidden: false,
    activeElement: null,
    querySelector: () => null,
    querySelectorAll: () =>
      [chunk("same.css"), chunk("old.js")].map((file) => ({
        getAttribute: (name: string) =>
          name === (file.endsWith(".js") ? "src" : "href") ? file : null,
      })),
  });
  vi.stubGlobal("document", page);
  // Locks of the whole browser, as its tabs share them.
  let last: Promise<unknown> = Promise.resolve();
  vi.stubGlobal("navigator", {
    serviceWorker: worker,
    locks: {
      request: (_name: string, work: () => Promise<unknown>) => {
        last = last.then(work);
        return last;
      },
      query: async () => ({ held }),
    },
  });
  vi.stubGlobal("fetch", (path: string) => {
    asked.push(path);
    return answer(path);
  });
});

const idle = () => new Promise((resolve) => setTimeout(resolve, 5));
const newer = [chunk("same.css"), chunk("a.js"), chunk("b.js"), chunk("c.js")];
const tell = (data: unknown = { newer }) =>
  worker.dispatchEvent(Object.assign(new Event("message"), { data }));
async function open(ready = () => {}) {
  const { prepareNextVisit } = await import("./next-deployment");
  return prepareNextVisit(ready);
}

it("says what the page runs once it has loaded", async () => {
  Object.assign(document, { readyState: "interactive" });
  await open();
  await idle();
  expect(sent).toEqual([]);
  window.dispatchEvent(new Event("load"));
  await idle();
  expect(sent).toEqual([{ runs: [chunk("same.css"), chunk("old.js")] }]);
});

it("brings the changed files of a newer deployment one after another, each once the reader rests", async () => {
  let rest = () => {};
  rests.wait = () =>
    new Promise((resolve) => {
      rest = () => resolve(true);
    });
  let come = () => {};
  answer = () =>
    new Promise((resolve) => {
      come = () => resolve(new Response("code"));
    });
  await open();
  tell();
  for (const [i, file] of [chunk("a.js"), chunk("b.js"), chunk("c.js")].entries()) {
    await idle();
    expect(asked, "while the reader is busy").toHaveLength(i);
    rest();
    await idle();
    expect(asked.at(-1)).toBe(file);
    come();
  }
  await idle();
  expect(asked).toHaveLength(3);
});

it("stops in silence at a file that is gone or does not come, and for a reader who left or saves data", async () => {
  for (const fails of [
    async () => new Response("", { status: 404 }),
    async () => Promise.reject(new TypeError("Failed to fetch")),
  ]) {
    asked = [];
    answer = fails;
    const leave = await open();
    tell();
    await idle();
    expect(asked).toEqual([chunk("a.js")]);
    leave();
  }
  asked = [];
  answer = async () => new Response("code");
  rests.wait = async () => false;
  const leave = await open();
  tell();
  await idle();
  expect(asked).toEqual([]);
  // The reader is gone: nothing listens any more, and what waited is given up.
  let given: AbortSignal | undefined;
  rests.wait = async (left) => {
    given = left;
    return new Promise(() => {});
  };
  tell();
  await idle();
  leave();
  expect(given?.aborted).toBe(true);
});

it("has one tab at a time at it", async () => {
  let come = () => {};
  answer = () =>
    new Promise((resolve) => {
      come = () => resolve(new Response("code"));
    });
  await open();
  await open();
  tell({ newer: [chunk("a.js")] });
  await idle();
  expect(asked).toEqual([chunk("a.js")]);
  come();
  await idle();
  expect(asked).toEqual([chunk("a.js"), chunk("a.js")]);
});

it("hears only of files", async () => {
  await open();
  for (const data of [null, "loaded", { door: "wird" }]) tell(data);
  await idle();
  expect(asked).toEqual([]);
});

it("says that the files are here only when there are any and all have come", async () => {
  let ready = 0;
  await open(() => ready++);
  // The page has the code of this deployment, though the worker took it for another one.
  tell({ newer: [chunk("old.js")] });
  await idle();
  expect(ready).toBe(0);
  answer = async (path) => new Response("", { status: path.endsWith("c.js") ? 404 : 200 });
  tell();
  await idle();
  expect([asked.length, ready]).toEqual([3, 0]);
  answer = async () => new Response("code");
  tell();
  await idle();
  expect(ready).toBe(1);
});

const hour = 60 * 60_000;
/** The reader goes away for [ms] and comes back to the page. */
async function away(ms: number) {
  Object.assign(document, { hidden: true });
  document.dispatchEvent(new Event("visibilitychange"));
  await vi.advanceTimersByTimeAsync(ms);
  Object.assign(document, { hidden: false });
  document.dispatchEvent(new Event("visibilitychange"));
  await vi.advanceTimersByTimeAsync(1000);
}

it("asks again on the way back to the page, once an hour and while the message may still come", async () => {
  vi.useFakeTimers();
  await open();
  await vi.advanceTimersByTimeAsync(0);
  expect(sent).toHaveLength(1);
  await away(hour / 2);
  expect(sent).toHaveLength(1);
  await away(hour);
  expect(sent).toHaveLength(2);
  // Nothing by itself, however long the page stays open.
  await vi.advanceTimersByTimeAsync(10 * hour);
  expect(sent).toHaveLength(2);
  // Nor as it goes out of sight.
  Object.assign(document, { hidden: true });
  document.dispatchEvent(new Event("visibilitychange"));
  expect(sent).toHaveLength(2);
  // Another tab has shown it.
  stored.values.set("reader-update-offered", String(Date.now()));
  await away(2 * hour);
  expect(sent).toHaveLength(2);
  await away(24 * hour);
  expect(sent).toHaveLength(3);
});

/** One page that has the files of a newer deployment, its reader at nothing. Answers how often it has said so. */
async function offers() {
  const { offerNextVisit } = await import("./next-deployment");
  const before = notices.length;
  const stop = offerNextVisit("new", "load");
  await vi.advanceTimersByTimeAsync(1000);
  return { said: () => notices.length - before, stop };
}

it("offers the new site once a day in this browser, and once in a page", async () => {
  vi.useFakeTimers();
  expect((await offers()).said()).toBe(1);
  expect(notices).toEqual([{ text: "new", label: "load" }]);
  // The same page, days later.
  await vi.advanceTimersByTimeAsync(72 * hour);
  expect((await offers()).said()).toBe(0);
  // Other pages.
  vi.resetModules();
  expect((await offers()).said()).toBe(1);
  vi.resetModules();
  await vi.advanceTimersByTimeAsync(23 * hour);
  expect((await offers()).said()).toBe(0);
  await vi.advanceTimersByTimeAsync(hour);
  expect((await offers()).said()).toBe(1);
});

it("offers nothing where the browser does not keep that it did", async () => {
  vi.useFakeTimers();
  stored.works = false;
  expect((await offers()).said()).toBe(0);
});

it("waits while the page is hidden or in use, and for a download", async () => {
  vi.useFakeTimers();
  for (const [what, page, locks] of [
    ["hidden", { hidden: true }, []],
    ["a sheet or another message", { querySelector: () => ({}) }, []],
    ["a field", { activeElement: { matches: () => true } }, []],
    ["the mushaf", {}, ["aywabayan-reader"]],
    ["a recitation", {}, ["aywabayan-recitation"]],
    ["a surah", {}, ["aywabayan-surah-file:https://host.test/1.mp3"]],
    ["a tafsir", {}, ["tafsir-7"]],
  ] as const) {
    const free = { hidden: false, querySelector: () => null, activeElement: null };
    Object.assign(document, free, page);
    held = locks.map((name) => ({ name }));
    vi.resetModules();
    stored.values.clear();
    const { said, stop } = await offers();
    expect(said(), what).toBe(0);
    // It is not counted, and comes with the way back to the page.
    expect(stored.values.size, what).toBe(0);
    Object.assign(document, free);
    held = [{ name: "aywabayan-next-deployment" }];
    await away(hour);
    expect(said(), what).toBe(1);
    stop();
  }
});

it("offers nothing to a reader who has begun something meanwhile", async () => {
  vi.useFakeTimers();
  const { offerNextVisit } = await import("./next-deployment");
  const stop = offerNextVisit("new", "load");
  await vi.advanceTimersByTimeAsync(100);
  stop();
  await vi.advanceTimersByTimeAsync(5000);
  expect(notices).toEqual([]);
  await away(hour);
  expect(notices).toEqual([]);
});
