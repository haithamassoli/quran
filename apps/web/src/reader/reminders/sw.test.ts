import { readFileSync } from "node:fs";
import { runInNewContext } from "node:vm";
import { expect, it } from "vitest";

const minute = 60_000;
const noon = 1_800_000_000_000;

/** The site's worker with a plan of reminders at [times], and what each push it gets shows. */
function worker(times: number[], { stored = "", behind = 0 } = {}) {
  const plan = {
    events: times.map((at, i) => ({ at, title: `${i}`, body: "", kind: "adhan" })),
    stale: "افتح الموقع",
  };
  const kept = new Map([
    ["/reminders/plan", stored || JSON.stringify(plan)],
    ["/reminders/clock", `${behind}`],
  ]);
  const listeners = new Map<string, (event: object) => void>();
  let now = noon;
  // As in the tray, a notification takes the place of one with its tag.
  let shown = new Map<string, string>();
  runInNewContext(readFileSync("public/sw.js", "utf8"), {
    Response,
    URL,
    Date: { now: () => now },
    caches: {
      open: async () => ({
        match: async (path: string) => (kept.has(path) ? new Response(kept.get(path)) : undefined),
        put: async (path: string, response: Response) => kept.set(path, await response.text()),
      }),
    },
    self: {
      addEventListener: (type: string, listener: (event: object) => void) =>
        listeners.set(type, listener),
      registration: {
        showNotification: async (title: string, { silent, tag }: NotificationOptions) =>
          shown.set(tag ?? title, title + (silent ? " silently" : "")),
      },
    },
  });
  return async (at: number) => {
    now = at - behind;
    shown = new Map();
    let work: Promise<void> | undefined;
    listeners.get("push")?.({
      waitUntil: (promise: Promise<void>) => {
        work = promise;
      },
    });
    await work;
    return [...shown.values()];
  };
}

it("shows what is due, every reminder of the time, and each once with a sound", async () => {
  const push = worker([noon, noon, noon + 5 * minute]);
  expect(await push(noon + 2000)).toEqual(["0", "1"]);
  // The push service delivered it twice.
  expect(await push(noon + 3000)).toEqual(["0 silently", "1 silently"]);
  expect(await push(noon + 5 * minute)).toEqual(["2"]);

  // One minute before the adhan, twice, and the adhan.
  const close = worker([noon, noon + minute]);
  expect(await close(noon + 1000)).toEqual(["0"]);
  expect(await close(noon + 5000)).toEqual(["0 silently"]);
  expect(await close(noon + minute)).toEqual(["1"]);
});

it("goes by the clock of the server when that of the device is wrong", async () => {
  // Before the adhan, the adhan and the iqama of Maghrib.
  const times = [noon, noon + 5 * minute, noon + 10 * minute];
  for (const behind of [5 * minute, 3 * minute, -20 * minute]) {
    const push = worker(times, { behind });
    for (const [i, time] of times.entries()) expect(await push(time)).toEqual([`${i}`]);
  }
  // It was a minute wrong only after the plan was made.
  const push = worker(times);
  for (const [i, time] of times.entries()) expect(await push(time - minute)).toEqual([`${i}`]);
});

it("reminds of the newest alone after a time without a connection, and of nothing old", async () => {
  expect(await worker([noon - 40 * minute, noon - 10 * minute])(noon)).toEqual(["1"]);
  expect(await worker([noon - 90 * minute])(noon)).toEqual(["آي وبيان silently"]);
});

it("shows something for every push, whatever is in the cache", async () => {
  expect(await worker([])(noon)).toEqual(["آي وبيان silently"]);
  expect(await worker([], { stored: "{broken" })(noon)).toEqual(["آي وبيان silently"]);
});
