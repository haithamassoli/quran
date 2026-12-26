import { afterEach, beforeEach, describe, expect, it, vi } from "vitest";

vi.mock("./features", () => ({ allFeatures: [] }));

/** The reader's cache: only the shell matters here. */
let shell: Response | undefined;
/** The signal of the shell's download, which never answers until it is aborted. */
let download: AbortSignal | undefined;
/** What a cancelled download removed: the cache, and never the service worker, which serves the offline page. */
let deleted: string[];
let unregistered: boolean;
/** Replaces the shell lookup when set, given how many lookups came before. */
let lookup: ((count: number) => Promise<Response | undefined>) | undefined;
let lookups: number;

beforeEach(() => {
  vi.resetModules();
  vi.stubEnv("NODE_ENV", "production");
  shell = undefined;
  download = undefined;
  deleted = [];
  unregistered = false;
  lookup = undefined;
  lookups = 0;
  vi.stubGlobal("caches", {
    match: async (url: string) =>
      lookup ? lookup(lookups++) : url === "/" ? shell?.clone() : undefined,
    open: async () => ({
      match: async () => undefined,
      put: async () => {},
      addAll: async () => {},
    }),
    delete: async (name: string) => {
      deleted.push(name);
      return true;
    },
  });
  vi.stubGlobal(
    "fetch",
    (_url: string, init: RequestInit) =>
      new Promise((_resolve, reject) => {
        download = init.signal ?? undefined;
        download?.addEventListener("abort", () => reject(download?.reason));
      }),
  );
  vi.stubGlobal("location", { origin: "https://quran.test" });
  vi.stubGlobal("navigator", {
    serviceWorker: {
      getRegistration: async () => ({
        active: { scriptURL: "https://quran.test/sw.js" },
        unregister: async () => {
          unregistered = true;
          return true;
        },
      }),
    },
  });
});
afterEach(() => {
  vi.unstubAllEnvs();
  vi.unstubAllGlobals();
});

const settle = () => new Promise((resolve) => setTimeout(resolve, 0));
/** The shell as [version] kept it; without one, as it was kept before the version mark existed. */
const shellOf = (version?: string) =>
  new Response("<html></html>", { headers: version ? { "X-Aywabayan-Shell": version } : {} });

describe("the offline reader", () => {
  it("counts only a shell of this version as ready", async () => {
    const { hasOfflineReader } = await import("./offline");
    expect(await hasOfflineReader()).toBe(false);
    for (const older of [
      // Knows fewer voices.
      undefined,
      // Without the purple, pink and red frames.
      "6",
      // Colours only the frames in them.
      "7",
      // Without the lapis frames.
      "8",
      // Without the worker that searches the downloaded tafsirs.
      "9",
      // Without the table of similar passages.
      "10",
      // Opens an address of a page, an ayah, a juz or a hizb where the reader left off.
      "11",
      // Without the black and gold frames and the turquoise ones.
      "13",
    ]) {
      shell = shellOf(older);
      expect(await hasOfflineReader(), older).toBe(false);
    }
    shell = shellOf("14");
    expect(await hasOfflineReader()).toBe(true);
  });

  it("stops preparing the reader when the last recitation waiting for it is cancelled", async () => {
    const { ensureOfflineReader } = await import("./offline");
    const first = new AbortController();
    const second = new AbortController();
    const firstWait = ensureOfflineReader(first.signal);
    const secondWait = ensureOfflineReader(second.signal);
    firstWait.catch(() => {});
    secondWait.catch(() => {});
    await settle();
    expect(download?.aborted).toBe(false);

    first.abort();
    await expect(firstWait).rejects.toHaveProperty("name", "AbortError");
    // The other recitation still wants the reader.
    expect(download?.aborted).toBe(false);

    second.abort();
    await expect(secondWait).rejects.toHaveProperty("name", "AbortError");
    expect(download?.aborted).toBe(true);
  });

  it("removes a cancelled first download but keeps the service worker", async () => {
    const { ensureOfflineReader } = await import("./offline");
    const recitation = new AbortController();
    const wait = ensureOfflineReader(recitation.signal);
    wait.catch(() => {});
    await settle();
    recitation.abort();
    await expect(wait).rejects.toHaveProperty("name", "AbortError");
    await vi.waitFor(() => expect(deleted).toEqual(["aywabayan-reader-v1"]));
    expect(unregistered).toBe(false);
  });

  it("keeps the older reader when its upgrade is cancelled", async () => {
    // The shell of an older version: its 604 pages and its worker open the reader offline.
    shell = shellOf();
    const { ensureOfflineReader, watchOfflineReader } = await import("./offline");
    const settled = vi.fn();
    watchOfflineReader(settled);
    const recitation = new AbortController();
    const wait = ensureOfflineReader(recitation.signal);
    wait.catch(() => {});
    await settle();
    expect(download?.aborted).toBe(false);
    recitation.abort();
    await expect(wait).rejects.toHaveProperty("name", "AbortError");
    await vi.waitFor(() => expect(settled).toHaveBeenCalled());
    expect(deleted).toEqual([]);
    expect(unregistered).toBe(false);
  });

  it("deletes nothing when a cancel follows a shell lookup that failed", async () => {
    // The first lookup says the reader is not ready; the installer's own, still under way at the cancel, fails.
    let fail: () => void = () => {};
    lookup = (count) =>
      count === 0
        ? Promise.resolve(undefined)
        : new Promise((_resolve, reject) => (fail = () => reject(new Error("No cache"))));
    const { ensureOfflineReader } = await import("./offline");
    const recitation = new AbortController();
    const wait = ensureOfflineReader(recitation.signal);
    wait.catch(() => {});
    await settle();
    recitation.abort();
    await expect(wait).rejects.toHaveProperty("name", "AbortError");
    fail();
    await settle();
    await settle();
    expect(deleted).toEqual([]);
    expect(unregistered).toBe(false);
  });
});
