import { beforeEach, expect, it, vi } from "vitest";

const { rests } = vi.hoisted(() => ({ rests: { wait: async (_left: AbortSignal) => true } }));
vi.mock("./rested", () => ({ rested: (left: AbortSignal) => rests.wait(left) }));

const chunk = (name: string) => `/_next/static/chunks/${name}`;

/** One tab of the reader, whose page runs [files], and the site. */
let asked: string[];
let sent: unknown[];
let worker: EventTarget & { ready?: Promise<unknown> };
let answer: (path: string) => Promise<Response>;
beforeEach(() => {
  vi.resetModules();
  rests.wait = async () => true;
  asked = [];
  sent = [];
  answer = async () => new Response("code");
  worker = new EventTarget();
  worker.ready = Promise.resolve({ active: { postMessage: (data: unknown) => sent.push(data) } });
  vi.stubGlobal("window", new EventTarget());
  vi.stubGlobal("document", {
    readyState: "complete",
    querySelectorAll: () =>
      [chunk("same.css"), chunk("old.js")].map((file) => ({
        getAttribute: (name: string) =>
          name === (file.endsWith(".js") ? "src" : "href") ? file : null,
      })),
  });
  // Locks of the whole browser, as its tabs share them.
  let last: Promise<unknown> = Promise.resolve();
  vi.stubGlobal("navigator", {
    serviceWorker: worker,
    locks: {
      request: (_name: string, work: () => Promise<unknown>) => {
        last = last.then(work);
        return last;
      },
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
async function open() {
  const { prepareNextVisit } = await import("./next-deployment");
  return prepareNextVisit();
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
