/**
 * The files of the speech engine. The SDK keeps the model and the reference on the device, but leaves ONNX Runtime, 5.5
 * MB on the way and 28 MB unpacked, to the browser's own cache. WebKit, so Safari and every browser on an iPhone, keeps
 * nothing of it there (measured on macOS 27.3): each visit downloaded it again, and without the host no recitation
 * started although the models were on the device. So there it lies beside the models.
 *
 * Nothing here needs a page: it does the same in a worker.
 */
import type { ModelStorage } from "@tilawa/core";
import type { WebTilawaOptions } from "@tilawa/core/web";
import { fetchUntilStall } from "@/lib/stall";
import type { Sdk } from "./reciter";

/** What ONNX Runtime loads: tilawa-assets.test.ts holds this against the version that is installed. */
export const runtime = {
  path: "runtime/ort/1.30.0/ort-wasm-simd-threaded.jsep.wasm",
  bytes: 28_312_028,
  sha256: "3ad23231b5bd6d9dda55a7f84606315e0bf35b6750c28ee993c987c54cacab0f",
};

/** The cache of the SDK, and how it names what is in there. */
const cacheName = "tilawa-models";
const keyOf = (path: string) => `https://tilawa.models/${path}`;

/** A worker has no `navigator.vendor`, which would say it in a word. */
const isWebKit = () => /AppleWebKit\/(?!.*Chrom)/.test(navigator.userAgent);

/** ONNX Runtime starts once in a page or a worker, and asks for nothing after that. */
let started = false;

/** `createTilawa` of [sdk], with the runtime from the device where the browser does not keep it. */
export async function loadTilawa(
  sdk: Pick<Sdk, "createTilawa" | "cacheStorage">,
  options: WebTilawaOptions & { assetBase: string },
) {
  if (started || !isWebKit()) return sdk.createTilawa(options);
  const { signal = new AbortController().signal } = options;
  // Whatever goes wrong here leaves the host's address, and ONNX Runtime fetches it as it always did.
  const wasmPaths = { wasm: options.assetBase + runtime.path };
  const finding = findRuntime(wasmPaths.wasm, signal);
  let over = false;
  const settled = finding.then(
    ({ file }) => {
      // After a start that failed or was cancelled meanwhile nobody would let go of these 28 MB.
      if (!over) wasmPaths.wasm = URL.createObjectURL(file);
    },
    () => {},
  );
  try {
    const engine = await sdk.createTilawa({
      ...options,
      storage: waiting(sdk.cacheStorage(), settled),
      // ONNX Runtime also takes an object, and reads it when it starts. The module beside the .wasm is in the app's own
      // code, and is loaded from there when only the .wasm has an address.
      wasmPaths: wasmPaths as unknown as string,
    });
    started = true;
    // Only now that it has worked, and the models have taken the room they need.
    void finding.then(({ file, kept }) => (kept ? undefined : keepRuntime(file))).catch(() => {});
    return engine;
  } finally {
    over = true;
    URL.revokeObjectURL(wasmPaths.wasm);
  }
}

/** [storage], which gives or takes a file only once [settled] is: the engine starts the runtime after its model. */
const waiting = (storage: ModelStorage, settled: Promise<void>): ModelStorage => ({
  ...storage,
  async get(key) {
    const bytes = await storage.get(key);
    // A file that is missing is downloaded meanwhile.
    if (bytes) await settled;
    return bytes;
  },
  async put(key, bytes) {
    await storage.put(key, bytes);
    await settled;
  },
});

async function findRuntime(url: string, signal: AbortSignal) {
  const kept = await keptRuntime().catch(() => undefined);
  if (kept) return { file: kept, kept: true };
  const response = await fetchUntilStall(url, signal);
  const file = await response.blob();
  if (!response.ok || !(await isRuntime(file))) throw new Error("Not the runtime");
  return { file, kept: false };
}

/** A damaged copy counts as none, and the next one takes its place. */
async function keptRuntime() {
  const cache = await caches.open(cacheName);
  const file = await (await cache.match(keyOf(runtime.path)))?.blob();
  return file && (await isRuntime(file)) ? file : undefined;
}

/** Once ONNX Runtime fails to start, it does not try again in the same page: so nothing unchecked gets there. */
async function isRuntime(file: Blob) {
  if (file.size !== runtime.bytes) return false;
  const digest = await crypto.subtle.digest("SHA-256", await file.arrayBuffer());
  const hex = Array.from(new Uint8Array(digest), (byte) => byte.toString(16).padStart(2, "0"));
  return hex.join("") === runtime.sha256;
}

async function keepRuntime(file: Blob) {
  const cache = await caches.open(cacheName);
  const key = keyOf(runtime.path);
  // The versions before this one.
  for (const { url } of await cache.keys())
    if (url.startsWith(keyOf("runtime/")) && url !== key) await cache.delete(url);
  await cache.put(key, new Response(file));
}
