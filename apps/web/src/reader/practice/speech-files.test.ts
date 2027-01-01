import type { ModelStorage, TilawaOptions } from "@tilawa/core";
import { afterEach, beforeEach, expect, it, vi } from "vitest";

const safari =
  "Mozilla/5.0 (iPhone; CPU iPhone OS 16_7 like Mac OS X) AppleWebKit/605.1.15 (KHTML, like Gecko) Version/16.6 Mobile/15E148 Safari/604.1";
const chrome =
  "Mozilla/5.0 (Linux; Android 10; K) AppleWebKit/537.36 (KHTML, like Gecko) Chrome/140.0.0.0 Mobile Safari/537.36";
const firefox = "Mozilla/5.0 (X11; Linux x86_64; rv:140.0) Gecko/20100101 Firefox/140.0";

const assetBase = "https://models.test/v3/";
const model = "https://tilawa.models/model@1/model.onnx";
const wasm = new TextEncoder().encode("the runtime");

/** Cache Storage, whose entries stay from one visit to the next. */
let entries: Map<string, Blob>;
/** What does not fit on the device. */
let full: (url: string) => boolean;
const cache = {
  keys: async () => [...entries.keys()].map((url) => new Request(url)),
  match: async (url: string) => entries.has(url) && new Response(entries.get(url)),
  put: async (url: string, response: Response) => {
    if (full(url)) throw new DOMException("Full", "QuotaExceededError");
    entries.set(url, await response.blob());
  },
  delete: async (url: string) => entries.delete(url),
};
const storage: ModelStorage = {
  get: async (key) => {
    const file = entries.get(`https://tilawa.models/${key}`);
    return file ? new Uint8Array(await file.arrayBuffer()) : null;
  },
  put: (key, bytes) => cache.put(`https://tilawa.models/${key}`, new Response(bytes.slice())),
  delete: async () => {},
  keys: async () => [],
};

/** What the host sends for the runtime, and how often it was asked. */
let sent: Uint8Array<ArrayBuffer> | undefined;
let asked: string[];
const host = async (url: string) => {
  asked.push(url);
  if (!sent) throw new TypeError("Failed to fetch");
  return new Response(sent, { headers: { "Content-Type": "application/wasm" } });
};

beforeEach(() => {
  entries = new Map();
  full = () => false;
  sent = wasm;
  asked = [];
  vi.stubGlobal("caches", { open: async () => cache });
  vi.stubGlobal("fetch", host);
});
afterEach(() => {
  vi.unstubAllGlobals();
  vi.restoreAllMocks();
});

/** Lets everything happen that nobody waits for. */
async function settle() {
  for (let i = 0; i < 200; i++) await new Promise((resolve) => setImmediate(resolve));
}
/** A visit: a page that loads the engine once. Gives what ONNX Runtime started with, as it reads it. */
async function visit(browser = safari, failure?: Error) {
  vi.resetModules();
  vi.stubGlobal("navigator", { userAgent: browser });
  const files = await import("./speech-files");
  const digest = await crypto.subtle.digest("SHA-256", wasm);
  Object.assign(files.runtime, {
    path: "runtime/ort/2/ort.wasm",
    bytes: wasm.length,
    sha256: Buffer.from(digest).toString("hex"),
  });
  const starts: { from?: string; type?: string; text?: string }[] = [];
  const createTilawa = vi.fn(async (options: TilawaOptions) => {
    if (failure) throw failure;
    // As the SDK: the model, from the device or the host, and then the runtime.
    if (!(await options.storage?.get("model@1/model.onnx")))
      await options.storage?.put("model@1/model.onnx", new Uint8Array(8));
    const paths = options.wasmPaths as unknown as { wasm: string } | undefined;
    if (!paths?.wasm.startsWith("blob:")) starts.push({ from: paths?.wasm });
    else {
      const file = await realFetch(paths.wasm);
      starts.push({ type: file.headers.get("content-type") ?? "", text: await file.text() });
    }
    return { dispose: async () => {} };
  });
  const sdk = { createTilawa, cacheStorage: () => storage };
  const load = () => files.loadTilawa(sdk as never, { assetBase, tier: "lite" });
  await load();
  // The copy is kept after that.
  await settle();
  return { starts, load, createTilawa };
}
const realFetch = globalThis.fetch;
const good = { type: "application/wasm", text: "the runtime" };
const runtimeKey = "https://tilawa.models/runtime/ort/2/ort.wasm";

it("downloads the runtime once in Safari, and needs no host for it on a later visit", async () => {
  expect((await visit()).starts).toEqual([good]);
  expect(asked).toEqual([`${assetBase}runtime/ort/2/ort.wasm`]);
  sent = undefined;
  expect((await visit()).starts).toEqual([good]);
  expect(asked).toHaveLength(1);
});

it("does not look at it again in a page where it runs", async () => {
  const { load, createTilawa } = await visit();
  const read = vi.spyOn(cache, "match");
  await load();
  expect(createTilawa.mock.lastCall?.[0]).toEqual({ assetBase, tier: "lite" });
  expect(read).not.toHaveBeenCalled();
});

it.each([
  ["Chrome", chrome],
  ["Firefox", firefox],
])("leaves it to %s, which keeps it by itself", async (_, browser) => {
  const { createTilawa } = await visit(browser);
  expect(createTilawa).toHaveBeenCalledExactlyOnceWith({ assetBase, tier: "lite" });
  expect(asked).toEqual([]);
  expect(entries.has(runtimeKey)).toBe(false);
});

it.each([
  ["of another length", "the run"],
  ["with another byte", "the runtimf"],
])("puts a new copy in the place of one %s", async (_, damaged) => {
  await visit();
  entries.set(runtimeKey, new Blob([damaged]));
  expect((await visit()).starts).toEqual([good]);
  expect(asked).toHaveLength(2);
  expect(await entries.get(runtimeKey)?.text()).toBe(good.text);
});

it("starts it from the host's address when the host sent something else, and keeps nothing", async () => {
  sent = new TextEncoder().encode("no runtime!");
  const from = `${assetBase}runtime/ort/2/ort.wasm`;
  expect((await visit()).starts).toEqual([{ from }]);
  expect(entries.has(runtimeKey)).toBe(false);
});

it("holds no copy in memory for an engine that failed before the kept one was read", async () => {
  await visit();
  let read = () => {};
  const slow = new Promise<void>((resolve) => {
    read = resolve;
  });
  const match = cache.match;
  const lookup = vi.spyOn(cache, "match").mockImplementation(async (url) => {
    await slow;
    return match(url);
  });
  const made = vi.spyOn(URL, "createObjectURL");
  await expect(visit(safari, new Error("No model"))).rejects.toThrow("No model");
  read();
  await settle();
  expect(lookup).toHaveBeenCalledOnce();
  expect(made).not.toHaveBeenCalled();
});

it("recites on a full device, which has room for the model first", async () => {
  full = (url) => url === runtimeKey;
  expect((await visit()).starts).toEqual([good]);
  expect([...entries.keys()]).toEqual([model]);
});

it("recites where the cache cannot be opened for it", async () => {
  vi.stubGlobal("caches", { open: () => Promise.reject(new DOMException("No", "SecurityError")) });
  expect((await visit()).starts).toEqual([good]);
});

it("drops the runtime of the version before, and nothing else", async () => {
  entries.set("https://tilawa.models/runtime/ort/1/ort.wasm", new Blob());
  entries.set("https://tilawa.models/reference/ref.json", new Blob());
  await visit();
  expect([...entries.keys()].sort()).toEqual([
    model,
    "https://tilawa.models/reference/ref.json",
    runtimeKey,
  ]);
});
