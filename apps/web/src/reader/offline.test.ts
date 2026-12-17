import { afterEach, beforeEach, describe, expect, it, vi } from "vitest";

vi.mock("./features", () => ({ allFeatures: [] }));

/** The reader's cache: only the shell matters here. */
let shell: Response | undefined;
/** The signal of the shell's download, which never answers until it is aborted. */
let download: AbortSignal | undefined;

beforeEach(() => {
  vi.resetModules();
  vi.stubEnv("NODE_ENV", "production");
  shell = undefined;
  download = undefined;
  vi.stubGlobal("caches", {
    match: async (url: string) => (url === "/" ? shell?.clone() : undefined),
    open: async () => ({
      match: async () => undefined,
      put: async () => {},
      addAll: async () => {},
    }),
    delete: async () => true,
  });
  vi.stubGlobal(
    "fetch",
    (_url: string, init: RequestInit) =>
      new Promise((_resolve, reject) => {
        download = init.signal ?? undefined;
        download?.addEventListener("abort", () => reject(download?.reason));
      }),
  );
  vi.stubGlobal("navigator", { serviceWorker: { getRegistration: async () => undefined } });
});
afterEach(() => {
  vi.unstubAllEnvs();
  vi.unstubAllGlobals();
});

const settle = () => new Promise((resolve) => setTimeout(resolve, 0));

describe("the offline reader", () => {
  it("counts only a shell of this version as ready", async () => {
    const { hasOfflineReader } = await import("./offline");
    expect(await hasOfflineReader()).toBe(false);
    // A shell kept before the version mark existed, which knows fewer voices.
    shell = new Response("<html></html>");
    expect(await hasOfflineReader()).toBe(false);
    shell = new Response("<html></html>", { headers: { "X-Aywabayan-Shell": "2" } });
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
});
